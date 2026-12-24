#!/bin/bash
# 在自己的电脑上生成增量升级包 deploy/out/o2oa_delta_*.tar.gz, 只包含变化的文件, 上传到服务器后同样用 upgrade.sh 升级
# 用法: bash deploy/make_delta.sh              用 deploy/out 中最早和最新的完整包 (*_all.tar.gz) 比较
#       bash deploy/make_delta.sh 旧包 [新包]   指定旧包, 旧包是服务器上正在使用的版本或更早的版本
# 服务器上的版本介于旧包和新包之间时都可以使用, 不适用时 upgrade.sh 会提示, 不会改动程序
set -euo pipefail
die() { echo "[失败] $*" >&2; exit 1; }
DIR="$(cd "$(dirname "$0")" && pwd)/out"
case "${1:-}" in -h|--help) sed -n '2,5p' "$0"; exit 0 ;; esac
OLD="${1:-$(ls "$DIR"/o2oa_update_*_all.tar.gz 2>/dev/null | head -n 1)}"
NEW="${2:-$(ls "$DIR"/o2oa_update_*_all.tar.gz 2>/dev/null | tail -n 1)}"
[ -f "$OLD" ] && [ -f "$NEW" ] || die "找不到完整的升级包, 请先执行: bash deploy/build_update.sh all"
[ "$(basename "$OLD")" != "$(basename "$NEW")" ] || die "只有一个完整的升级包, 没有可以比较的旧包"
command -v python3 >/dev/null || die "缺少 python3"
python3 - "$OLD" "$NEW" "$DIR" <<'P'
import hashlib,io,os,sys,tarfile,zipfile
old,new,folder=sys.argv[1:4]
# war 中的 api.json 每次编译顺序都不同, 文件时间也不同, 只比较实际内容. 要和 upgrade.sh 中的相同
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
def files(path):
    with tarfile.open(path,encoding='utf-8') as t:
        for m in t:
            if m.isfile() and m.name.startswith('update/'):
                yield m,m.name[7:],t.extractfile(m).read()
print('==> 旧包: '+os.path.basename(old)); print('==> 新包: '+os.path.basename(new),flush=True)
a={n:canon(n.encode('utf-8'),b) for _,n,b in files(old)}
if 'BUILD' not in a: sys.exit('[失败] 旧包不是 build_update.sh 生成的升级包')
stamp=lambda p: os.path.basename(p).replace('o2oa_update_','').replace('_all.tar.gz','')
out=os.path.join(folder,'o2oa_delta_%s_to_%s.tar.gz'%(stamp(old),stamp(new)))
same=[]; changed=[]
with tarfile.open(out+'.tmp','w:gz',format=tarfile.GNU_FORMAT,encoding='utf-8') as t:
    def add(m,name,b):
        i=tarfile.TarInfo('delta/'+name); i.size=len(b); i.mode=m.mode if m else 0o644; i.mtime=int(m.mtime) if m else 0
        t.addfile(i,io.BytesIO(b))
    for m,n,b in files(new):
        if n=='BUILD':
            build=b.decode('utf-8').strip(); add(m,n,(build+' (增量, 旧包 '+stamp(old)+')\n').encode('utf-8')); continue
        h=canon(n.encode('utf-8'),b)
        if a.get(n)==h: same.append(h+b' '+n.encode('utf-8'))
        else: changed.append(n); add(m,n,b)
    add(None,'SAME',b'\n'.join(same)+b'\n')
if not changed:
    os.remove(out+'.tmp'); sys.exit('[失败] 两个包的内容相同, 不需要升级')
os.replace(out+'.tmp',out)
for n in changed:
    if not n.startswith('servers/'): print('    '+n)
print('    前端文件 %d 个'%sum(n.startswith('servers/') for n in changed))
mb=lambda p:os.path.getsize(p)/1048576.0
print('[完成] %s'%out); print('       %.1f MB, 完整包是 %.1f MB'%(mb(out),mb(new)))
P
