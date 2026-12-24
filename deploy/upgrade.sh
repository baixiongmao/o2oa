#!/usr/bin/env bash
# 在服务器上用 root 升级 O2OA, 失败会自动还原程序
# 用法: bash upgrade.sh o2oa_update_xxx.tar.gz     升级, 也可以用增量包 o2oa_delta_xxx.tar.gz
#       bash upgrade.sh rollback                   程序退回到上一次升级之前
#       bash upgrade.sh service                    手动启动的 O2OA 注册成系统服务 (只需一次)
# O2OA 不在 /data/oa/o2server 时, 在前面加 O2=目录
set -euo pipefail; export PYTHONIOENCODING=utf-8
O2="${O2:-/data/oa/o2server}"; SVC="${SVC:-o2oa}"
say() { echo "==> $*"; }
die() { echo "[失败] $*" >&2; exit 1; }
[ "$(id -u)" = 0 ] || die "请用 root 执行"
[ -n "${1:-}" ] || { sed -n '2,6p' "$0"; exit 1; }
[ -f "$O2/console.jar" ] && [ -d "$O2/store" ] || die "找不到 O2OA: $O2"
O2="$(cd "$O2" && pwd -P)"; BKROOT="$(dirname "$O2")/upgrade_backup"
OWNER="$(stat -c %U:%G "$O2/console.jar")"
has_svc() { systemctl cat "$SVC" >/dev/null 2>&1; }
running() { # 从这个目录启动的 O2OA 进程
  local p; for p in $(pgrep -f 'console\.jar' || true); do
    if [ "$(readlink -f "/proc/$p/cwd" 2>/dev/null || true)" = "$O2" ]; then echo "$p"; return 0; fi
  done; return 1
}

if [ "$1" = service ]; then
  has_svc && die "服务 $SVC 已经存在, 不需要再注册"
  if P="$(running)"; then die "O2OA 正在手动运行 (PID $P), 请先在它的控制台输入 exit"; fi
  PORT="$(sed -n 's#.*jdbc:mysql://[^/:]*:\([0-9]*\)/.*#\1#p' "$O2/config/externalDataSources.json" | head -n 1)"; PORT="${PORT:-3306}"
  cat > /etc/systemd/system/"$SVC".service <<EOU
[Unit]
Description=O2OA
After=network.target docker.service mysqld.service mysql.service
[Service]
Type=simple
User=${OWNER%%:*}
Group=${OWNER##*:}
ExecStartPre=/bin/bash -c 'for i in {1..90}; do timeout 2 bash -c "exec 3<>/dev/tcp/127.0.0.1/$PORT; head -c 1 <&3" >/dev/null 2>&1 && exit 0; sleep 2; done; exit 1'
ExecStart=/bin/bash $O2/start_linux.sh
ExecStop=/bin/bash $O2/stop_linux.sh
TimeoutStartSec=300
TimeoutStopSec=120
LimitNOFILE=65535
[Install]
WantedBy=multi-user.target
EOU
  systemctl daemon-reload; systemctl enable "$SVC" >/dev/null 2>&1 || true
  echo "[完成] 已注册服务 $SVC, 以 ${OWNER%%:*} 用户运行, 开机自动启动"
  echo "       启动: systemctl start $SVC    日志: journalctl -u $SVC -f"
  exit 0
fi
has_svc || die "没有找到系统服务 $SVC, 没有改动任何东西。请先在 O2OA 控制台输入 exit, 再执行: O2=$O2 bash $0 service"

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
tar --warning=no-unknown-keyword -C "$W" -xzf "$PKG" || die "升级包解压失败"
U="$W/update"; if [ -d "$W/delta" ]; then U="$W/delta"; fi
[ -f "$U/BUILD" ] || die "这不是 build_update.sh 生成的升级包"
[ -f "$U/console.jar" ] || [ -d "$U/store" ] || [ -d "$U/servers/webServer" ] || die "升级包是空的"
say "升级包: $(cat "$U/BUILD")"

PY="$(command -v python3 || command -v python || command -v python2)" || die "缺少 python"
if [ -f "$U/SAME" ]; then
  # 增量包不包含没有变化的文件, 先确认服务器上的这些文件和新版本一致. canon 要和 make_delta.sh 中的相同
  say "核对增量包是否适用于当前版本"
  "$PY" - "$U/SAME" "$O2" <<'P' || die "这个增量包不适用于服务器上的版本, 没有改动任何东西。请改用完整的升级包"
# -*- coding: utf-8 -*-
import hashlib,io,os,sys,zipfile
def canon(name,b):
    if name.endswith((b'.jar',b'.war')):
        z=zipfile.ZipFile(io.BytesIO(b)); r=[]
        for i in z.infolist():
            if i.filename.endswith('/'): continue
            c=str(i.CRC)
            if i.filename=='describe/api.json':
                c=hashlib.md5(b'\n'.join(sorted(l.strip().rstrip(b',') for l in z.read(i).splitlines()))).hexdigest()
            r.append((i.filename+' '+c).encode('utf-8'))
        b=b'\n'.join(sorted(r))
    return hashlib.md5(b).hexdigest().encode('ascii')
root=sys.argv[2].encode('utf-8'); bad=[]; own=0; n=0
for line in io.open(sys.argv[1],'rb').read().splitlines():
    h,name=line.split(b' ',1); n+=1
    # O2OA 每次启动时重新生成
    if name.startswith(b'servers/webServer/x_desktop/res/config/'): continue
    try:
        with io.open(os.path.join(root,name),'rb') as f: same=canon(name,f.read())==h
        if same: continue
        # 图片可能是自己换的 logo, 保留
        if name.lower().endswith((b'.png',b'.gif',b'.jpg',b'.jpeg',b'.ico',b'.svg')): own+=1; continue
    except Exception: pass
    bad.append(name)
if bad:
    print(u'    %d 个文件和新版本不一致, 例如:'%len(bad))
    for name in bad[:10]: print(u'    '+name.decode('utf-8','replace'))
    sys.exit(1)
print(u'    %d 个文件一致'%(n-own)+(u', 另有 %d 张图片是服务器上改过的, 会保留'%own if own else u''))
P
fi
NEED=$(( $(du -sm "$O2/store" "$O2/servers/webServer" | awk '{s+=$1}END{print s}') * 2 + 5000 ))
[ "$(df -Pm "$O2" | awk 'NR==2{print $4}')" -ge "$NEED" ] || die "磁盘空间不足, 至少需要 ${NEED}MB"

B="$BKROOT/$(date +%Y%m%d_%H%M%S)"; mkdir -p "$B"; chmod 755 "$BKROOT"; chown "$OWNER" "$B"

# ---------- 用 O2OA 自带的 ctl -dd 备份数据 ----------
if ! running >/dev/null; then say "O2OA 没有运行, 先启动 (备份数据需要)"; start_ok || die "O2OA 启动失败, 没有改动程序"; sleep 30; fi
# 默认的 lite 模式会漏掉聊天消息、历史版本等, 改成 full; 恢复时也要用 full
"$PY" - "$O2/config/dumpRestoreData.json" <<'P' || die "设置 dumpRestoreData.json 失败, 没有改动程序"
# -*- coding: utf-8 -*-
import io,json,os,sys
p=sys.argv[1]; d=json.load(io.open(p,encoding='utf-8')) if os.path.exists(p) else {}
if d.get('mode')!='full':
    d['mode']='full'; io.open(p,'w',encoding='utf-8').write(u''+json.dumps(d,indent=2,ensure_ascii=False))
P
chown "$OWNER" "$O2/config/dumpRestoreData.json"
say "用 ctl -dd 备份数据到 $B/oa_dump (数据多时要等较久)"
SINCE="$(date '+%Y-%m-%d %H:%M:%S')"
"$PY" - "$O2/command.swap" "ctl -dd $B/oa_dump" <<'P' || die "无法向 O2OA 发送备份命令, 没有改动程序"
# -*- coding: utf-8 -*-
import fcntl,io,sys,time
f=io.open(sys.argv[1],'ab+'); fcntl.lockf(f,fcntl.LOCK_EX)
f.seek(0,2)
if f.tell(): sys.exit('command.swap 里还有未执行的命令')
f.write(sys.argv[2].encode('utf-8')); f.flush(); f.close()
P
chown "$OWNER" "$O2/command.swap"
# 完成的标志: catalog.json 已写好, 并且 zip 完整
zip_ok() { "$PY" -c 'import sys,zipfile; sys.exit(0 if zipfile.is_zipfile(sys.argv[1]) else 1)' "$B/oa_dump.zip" 2>/dev/null; }
N=0; MAX=$(( ${DUMP_MINUTES:-180} * 12 ))
until [ -f "$B/oa_dump/catalog.json" ] && [ -f "$B/oa_dump.zip" ] && zip_ok; do
  N=$((N+1)); sleep "${DUMP_POLL:-5}"
  running >/dev/null || die "备份过程中 O2OA 退出了, 没有改动程序"
  [ "$N" -ne 6 ] || [ -d "$B/oa_dump" ] || die "O2OA 没有响应 ctl -dd, 没有改动程序。日志: journalctl -u $SVC -n 100"
  [ "$N" -lt "$MAX" ] || die "备份超时, 没有改动程序"
  if [ $((N % 12)) -eq 0 ]; then echo "    已导出 $(find "$B/oa_dump" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | wc -l) 类数据"; fi
done
# 单类数据导出失败时 ctl -dd 不会中断, 这里逐个核对
"$PY" - "$B/oa_dump" <<'P' || die "数据备份不完整, 没有改动程序。日志: journalctl -u $SVC"
# -*- coding: utf-8 -*-
import io,json,os,sys
d=sys.argv[1]; c=json.load(io.open(os.path.join(d,'catalog.json'),encoding='utf-8'))
bad=[x for x in os.listdir(d) if os.path.isdir(os.path.join(d,x)) and x not in c]
if bad: sys.exit('导出失败的数据: '+', '.join(bad))
n=c.get('com.x.organization.core.entity.Person',0)
print(u'    共 %d 类, %d 条数据, 其中人员 %d 个'%(len(c),sum(c.values()),n))
if len(c)<50: sys.exit('数据种类太少')
P
if journalctl -u "$SVC" --since "$SINCE" --no-pager 2>/dev/null | grep -E 'dump:[A-Za-z0-9_.]+ error' >/dev/null; then die "部分数据导出失败, 没有改动程序。日志: journalctl -u $SVC --since '$SINCE'"; fi

say "停止 O2OA"
systemctl stop "$SVC"
if P="$(running)"; then die "还有一个手动启动的 O2OA 在运行 (PID $P), 请先在它的控制台输入 exit。没有改动程序"; fi
abort() { systemctl start "$SVC" || true; die "$1, 没有改动程序, 已重新启动原来的版本"; }
say "备份程序"
{ cp -a "$O2/console.jar" "$O2/store" "$O2/config" "$B/" && cp -a "$O2/servers/webServer" "$B/"; } || abort "备份程序失败"
touch "$B/OK"

say "更新程序"
chown -R "$OWNER" "$U"; chmod -R u+rwX,go+rX "$U"
APPLY=1
if [ -f "$U/console.jar" ]; then cp -a "$U/console.jar" "$O2/" || APPLY=0; fi
if [ -d "$U/store" ]; then cp -a "$U/store/." "$O2/store/" || APPLY=0; fi
if [ -d "$U/servers/webServer" ]; then cp -a "$U/servers/webServer/." "$O2/servers/webServer/" || APPLY=0; fi

say "启动 (约需 1-3 分钟)"
if [ "$APPLY" = 1 ] && start_ok; then
  echo "[完成] 升级成功, 请登录检查。备份在 $B (oa_dump.zip 是数据)"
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
