#!/bin/bash
# 在自己的电脑上 (仓库里) 编译, 生成升级包 deploy/out/o2oa_update_*.tar.gz
# 用法: bash deploy/build_update.sh server   只编译后端 (改了 o2server)
#       bash deploy/build_update.sh web      只编译前端 (改了 o2web)
#       bash deploy/build_update.sh all      两个都编译
set -euo pipefail
BASE_TAG=10.1.1      # 服务器上当初安装的官方版本
WHAT="${1:-}"
die() { echo "[失败] $*" >&2; exit 1; }
say() { echo "==> $*"; }
case "$WHAT" in server|web|all) ;; *) sed -n '2,5p' "$0"; exit 1 ;; esac
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; cd "$ROOT"
[ -f o2server/pom.xml ] && [ -f gulpfile.js ] || die "请把 deploy 目录放在 O2OA 仓库的根目录下"

if [ "$WHAT" != web ]; then
  # Maven: 先用 MVN 变量, 再用系统的, 最后找 IDEA 自带的
  MVN="${MVN:-$(command -v mvn || true)}"
  if [ -z "$MVN" ]; then
    for f in /Applications/IntelliJ*.app/Contents/plugins/maven*/lib/maven3/bin/mvn \
             "$HOME"/Applications/IntelliJ*.app/Contents/plugins/maven*/lib/maven3/bin/mvn \
             "$HOME"/Library/Application\ Support/JetBrains/Toolbox/apps/*/ch-0/*/IntelliJ*.app/Contents/plugins/maven*/lib/maven3/bin/mvn; do
      if [ -f "$f" ]; then MVN="$f"; break; fi
    done
  fi
  [ -n "$MVN" ] && [ -f "$MVN" ] || die "找不到 Maven。在 IDEA 的 设置 > 构建、执行、部署 > 构建工具 > Maven 里查看 Maven 主路径, 然后用 MVN=主路径/bin/mvn 指定"
  # JDK 11: 当前 JAVA_HOME 不是 11 时, 自动查找 (包括 IDEA 下载的)
  is11() { [ -x "$1/bin/javac" ] && "$1/bin/javac" -version 2>&1 | grep '^javac 11' >/dev/null; }
  if ! is11 "${JAVA_HOME:-/none}"; then
    JH=""
    for d in "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home /Library/Java/JavaVirtualMachines/*/Contents/Home \
             /opt/homebrew/opt/openjdk@11 /usr/local/opt/openjdk@11; do
      if is11 "$d"; then JH="$d"; break; fi
    done
    [ -n "$JH" ] || die "找不到 JDK 11。可以在 IDEA 的 项目结构 > SDK > 下载 JDK 里选版本 11"
    export JAVA_HOME="$JH"
  fi
  say "Maven: $MVN"; say "JDK: $JAVA_HOME"
  F=o2server/x_base_core_project/src/main/java/com/x/base/core/project/config/ExternalDataSources.java
  if grep -A2 'public Boolean enable()' "$F" | grep -q 'return false;$' && ! grep -A3 'public Boolean enable()' "$F" | grep -q isEmpty; then
    die "源码里没有 MySQL 补丁, 升级后会退回 H2。请先执行: git apply deploy/mysql.patch"
  fi
  if git rev-parse -q --verify "refs/tags/$BASE_TAG" >/dev/null; then
    if ! git diff --quiet "$BASE_TAG" -- o2server/pom.xml 'o2server/*/pom.xml' && [ "${ALLOW_POM:-0}" != 1 ]; then
      die "pom.xml 和 $BASE_TAG 不同, 依赖可能变了, 服务器的 commons 目录也要更新, 这个升级包不包含它。确认没有新增或升级依赖时, 用 ALLOW_POM=1 重新执行"
    fi
  else
    echo "[注意] 本地没有 $BASE_TAG 标签, 无法检查依赖是否变化。可先执行: git fetch --tags"
  fi
fi
if [ "$WHAT" != server ]; then
  command -v node >/dev/null || die "没有安装 Node.js (建议 16)"
  V="$(node -p 'process.versions.node.split(".")[0]')"
  [ "$V" -le 16 ] || echo "[注意] 当前 Node 是 $V, 官方建议 16, 17 以上可能报错"
  [ -d node_modules/gulp ] || die "还没有安装前端依赖, 请先执行: npm install"
fi

W="$(mktemp -d "${TMPDIR:-/tmp}/o2build.XXXXXX")"; trap 'rm -rf "$W"' EXIT
mkdir -p "$W/update"; touch "$W/start"; sleep 1

if [ "$WHAT" != web ]; then
  say "编译后端 (第一次要下载依赖, 会比较久)"
  (cd o2server && sh "$MVN" clean install) || die "后端编译失败"
  [ o2server/console.jar -nt "$W/start" ] || die "没有生成新的 console.jar"
  mkdir -p "$W/update/store/jars"
  while IFS= read -r f || [ -n "$f" ]; do
    f="$(printf '%s' "$f" | tr -d '\r')"; [ -n "$f" ] || continue
    [ "o2server/store/$f" -nt "$W/start" ] || die "没有生成新的 $f"
    cp -p "o2server/store/$f" "$W/update/store/"
  done < o2server/store/manifest.cfg
  cp -p o2server/store/manifest.cfg "$W/update/store/"
  [ o2server/store/jars/x_base_core_project.jar -nt "$W/start" ] || die "没有生成新的 x_base_core_project.jar"
  for f in o2server/store/jars/*; do
    if [ "$f" -nt "$W/start" ] || [ "$(basename "$f")" = manifest.cfg ]; then cp -p "$f" "$W/update/store/jars/"; fi
  done
  cp -p o2server/console.jar "$W/update/"
fi

if [ "$WHAT" != server ]; then
  say "编译前端"
  npx gulp clear_build || die "清理旧的前端文件失败"
  npx gulp build_web || die "前端编译失败"
  WEB=target/o2server/servers/webServer
  for f in x_desktop/index.html o2_core/o2.js o2_core/o2.min.js; do [ -f "$WEB/$f" ] || die "前端结果不完整, 缺少 $f"; done
  # 独立模块编译失败时 gulp 不会报错, 这里逐个检查
  for p in o2web/source/*/package.json; do
    m="$(basename "$(dirname "$p")")"
    if node -e 'const s=require(process.argv[1]).scripts||{};process.exit(s["o2-build"]?0:1)' "$ROOT/$p"; then
      [ -d "$WEB/$m" ] || die "前端模块 $m 没有编译成功, 请往上翻看它的报错"
    fi
  done
  mkdir -p "$W/update/servers"
  cp -Rp "$WEB" "$W/update/servers/webServer"
fi

G="$(git describe --tags --always --dirty 2>/dev/null || echo nogit)"
echo "$WHAT $G $(date '+%Y-%m-%d %H:%M:%S')" > "$W/update/BUILD"
mkdir -p deploy/out
OUT="deploy/out/o2oa_update_$(date +%Y%m%d_%H%M%S)_$WHAT.tar.gz"
NOX=--exclude=._none
if tar --no-xattrs -cf /dev/null "$W/update/BUILD" 2>/dev/null; then NOX=--no-xattrs; fi
COPYFILE_DISABLE=1 tar "$NOX" -C "$W" --exclude='.DS_Store' -czf "$OUT" update
ls -lh "$OUT"
echo "[完成] 版本: $G"
