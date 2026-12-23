#!/usr/bin/env bash
# 在服务器上用 root 升级 O2OA, 失败会自动还原程序
# 用法: bash upgrade.sh o2oa_update_xxx.tar.gz     升级
#       bash upgrade.sh rollback                   程序退回到上一次升级之前
# O2OA 不在 /data/oa/o2server 时, 在前面加 O2=目录
set -euo pipefail
O2="${O2:-/data/oa/o2server}"; SVC="${SVC:-o2oa}"
say() { echo "==> $*"; }
die() { echo "[失败] $*" >&2; exit 1; }
[ "$(id -u)" = 0 ] || die "请用 root 执行"
[ -n "${1:-}" ] || { sed -n '2,5p' "$0"; exit 1; }
[ -f "$O2/console.jar" ] && [ -d "$O2/store" ] || die "找不到 O2OA: $O2"
O2="$(cd "$O2" && pwd -P)"; BKROOT="$(dirname "$O2")/upgrade_backup"

start_ok() {
  systemctl start "$SVC" || return 1
  local ok=0
  for _ in $(seq 120); do
    if (exec 3<>/dev/tcp/127.0.0.1/80) 2>/dev/null; then ok=1; break; fi
    systemctl is-active "$SVC" >/dev/null || return 1
    sleep 2
  done
  [ "$ok" = 1 ] || return 1
  if (exec 3<>/dev/tcp/127.0.0.1/20050) 2>/dev/null; then echo "[注意] 启动了 H2 (20050), 没有用上 MySQL" >&2; return 1; fi
}
restore_files() { # $1 = 备份目录
  local b="$1" t; t="$b/replaced_$(date +%H%M%S)"; mkdir -p "$t/servers"
  mv "$O2/console.jar" "$O2/store" "$t/"
  cp -a "$b/console.jar" "$b/store" "$O2/"
  if [ -d "$b/webServer" ]; then mv "$O2/servers/webServer" "$t/servers/"; cp -a "$b/webServer" "$O2/servers/"; fi
}

if [ "$1" = rollback ]; then
  B="$(ls -d "$BKROOT"/20* 2>/dev/null | tail -n 1 || true)"
  [ -n "$B" ] && [ -f "$B/OK" ] || die "没有可用的备份"
  say "退回到 $(basename "$B") 的程序 (数据库不变)"
  systemctl stop "$SVC"; restore_files "$B"
  start_ok || die "还原后没有启动成功, 请查看: journalctl -u $SVC -n 100"
  mv "$B" "$BKROOT/used_$(basename "$B")"
  echo "[完成] 已退回"; exit 0
fi

PKG="$1"; [ -f "$PKG" ] || die "找不到升级包: $PKG"
umask 077
W="$(mktemp -d "$(dirname "$O2")/.upgrade.XXXXXX")"; trap 'rm -rf "$W"' EXIT
tar -C "$W" -xzf "$PKG" || die "升级包解压失败"
U="$W/update"; [ -f "$U/BUILD" ] || die "这不是 build_update.sh 生成的升级包"
[ -f "$U/console.jar" ] || [ -d "$U/servers/webServer" ] || die "升级包是空的"
say "升级包: $(cat "$U/BUILD")"

# 数据库连接信息
PY="$(command -v python3 || command -v python || command -v python2)" || die "缺少 python"
"$PY" - "$O2/config/externalDataSources.json" "$W/db.cnf" "$W/db.name" <<'P' || die "读取数据库配置失败"
import io,json,re,sys
d=[x for x in json.load(io.open(sys.argv[1],encoding='utf-8')) if x.get('enable')][0]
h,p,n=re.match(r'jdbc:mysql://([^:/]+):?(\d*)/([^?]+)',d['url']).groups()
q=lambda s:s.replace('\\','\\\\').replace('"','\\"')
io.open(sys.argv[2],'w',encoding='utf-8').write(u'[client]\nhost=%s\nport=%s\nuser=%s\npassword="%s"\n'%(h,p or '3306',d['username'],q(d['password'])))
io.open(sys.argv[3],'w',encoding='utf-8').write(u'%s'%n)
P
DB="$(cat "$W/db.name")"
NEED=$(( $(du -sm "$O2/store" "$O2/servers/webServer" | awk '{s+=$1}END{print s}') * 2 + 3000 ))
[ "$(df -Pm "$O2" | awk 'NR==2{print $4}')" -ge "$NEED" ] || die "磁盘空间不足, 至少需要 ${NEED}MB"

say "停止 O2OA"
systemctl stop "$SVC"
abort() { systemctl start "$SVC" || true; die "$1, 没有改动程序, 已重新启动原来的版本"; }
B="$BKROOT/$(date +%Y%m%d_%H%M%S)"; mkdir -p "$B"
say "备份到 $B"
{ cp -a "$O2/console.jar" "$O2/store" "$O2/config" "$B/" && cp -a "$O2/servers/webServer" "$B/"; } || abort "备份程序失败"
mysqldump --defaults-extra-file="$W/db.cnf" --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob \
  --default-character-set=utf8mb4 --max-allowed-packet=256M "$DB" | gzip > "$B/db.sql.gz" || abort "备份数据库失败"
zcat "$B/db.sql.gz" | tail -n 1 | grep -q 'Dump completed' || abort "数据库备份不完整"
touch "$B/OK"

say "更新程序"
chown -R root:root "$U"
APPLY=1
if [ -f "$U/console.jar" ]; then { cp -a "$U/console.jar" "$O2/" && cp -a "$U/store/." "$O2/store/"; } || APPLY=0; fi
if [ -d "$U/servers/webServer" ]; then cp -a "$U/servers/webServer/." "$O2/servers/webServer/" || APPLY=0; fi

say "启动 (约需 1-3 分钟)"
if [ "$APPLY" = 1 ] && start_ok; then
  echo "[完成] 升级成功, 请登录检查。备份在 $B"
  echo "       有问题可以退回: bash $0 rollback"
else
  echo "[注意] 新版本没有正常启动, 正在还原旧程序" >&2
  journalctl -u "$SVC" -n 80 --no-pager > "$B/failed.log" 2>/dev/null || true
  systemctl stop "$SVC" || true
  restore_files "$B"
  start_ok || die "还原后也没有启动成功, 请查看: journalctl -u $SVC -n 100"
  mv "$B" "$BKROOT/failed_$(basename "$B")"
  die "升级失败, 已还原成旧版本。失败日志: $BKROOT/failed_$(basename "$B")/failed.log"
fi
