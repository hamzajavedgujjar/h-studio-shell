"""Pack a verified minimal ARM rootfs, ordering links last."""
import hashlib,gzip,os,struct,sys,tarfile,shutil
from collections import Counter
from pathlib import PurePosixPath as Path
def sha(s):
    h=hashlib.sha256()
    with open(s,'rb') as f:
        for b in iter(lambda:f.read(1048576),b''):h.update(b)
    return h.hexdigest()
arch=sys.argv[3] if len(sys.argv)>3 else "armhf"
if arch not in ("armhf","arm64"):sys.exit("Unsupported architecture")
expected="a361dca67700a6a54bbd25a2e219903eddf0cfbfdce5008ed8b2aab63ded7a31" if arch=="armhf" else os.environ.get("ARM64_ROOTFS_SHA256","")
if len(expected)!=64 or sha(sys.argv[1])!=expected.lower():sys.exit("Rootfs digest mismatch or missing verified ARM64 SHA-256")
def clean(s):
    p=Path(s).relative_to('kali-'+arch)
    assert '..' not in p.parts and not p.is_absolute()
    return str(p)
files=set();dirs=set();links=[];hard=[];stats=Counter()
dest=sys.argv[2]
os.makedirs(os.path.dirname(os.path.abspath(dest)),exist_ok=True)
with gzip.GzipFile(filename=dest+'.part',mode='wb',compresslevel=5,mtime=0) as out:
    out.write(b'FALAK01\n')
    def emit(kind,path,mode,n):
        b=path.encode()
        assert 0<len(b)<1400 and 0<=n<=512*1024*1024
        out.write(struct.pack('<BHHI',ord(kind),len(b),mode&0o777,n)+b)
        stats[kind]+=1
    def add_dir(p):
        if p=='.' or p in dirs:return
        add_dir(str(Path(p).parent))
        assert p not in files
        emit('d',p,0o755,0)
        dirs.add(p)
    with tarfile.open(sys.argv[1],'r|xz',bufsize=262144) as tar:
        for item in tar:
            p=clean(item.name)
            if p=='.' or p.split('/')[0] in ('sys','proc','dev'):continue
            if item.isdir(): add_dir(p);continue
            add_dir(str(Path(p).parent))
            if item.issym():links.append((p,item.linkname))
            elif item.islnk():hard.append((p,clean(item.linkname)))
            elif item.isfile():
                assert p not in files and p not in dirs
                emit('f',p,item.mode,item.size)
                shutil.copyfileobj(tar.extractfile(item),out,262144)
                files.add(p)
                stats['bytes']+=item.size
    for d in ['dev','dev/shm','proc','sys','tmp','run','root','etc/apt/apt.conf.d']:add_dir(d)
    for path,txt,mode in [('etc/resolv.conf',b'# DNS is populated from Android at startup.\n',0o644),
        ('etc/apt/apt.conf.d/99falak',b'APT::Sandbox::User "root";\nAcquire::Languages "none";\n',0o644),
        ('usr/sbin/policy-rc.d',b'#!/bin/sh\nexit 101\n',0o755),
        ('etc/falak.bashrc',b"""export TERM=xterm-256color LANG=C.UTF-8
export HISTFILE=/root/.bash_history HISTCONTROL=ignoreboth
shopt -s checkwinsize histappend
PS1='\\[\\033[1;36m\\]kali\\[\\033[0m\\] \\[\\033[1;34m\\]\\w\\[\\033[0m\\] \\$ '
alias ls='ls --color=auto'
alias ll='ls -lah'
printf '\\033[1;36mKali GNU/Linux\\033[0m  ARM Linux  /  NetHunter Minimal\\n\\n'
""",0o644)]:
        if path not in files and not any(x==path for x,y in links):
            if path=="etc/falak.bashrc":txt=txt.replace(b"ARM Linux",b"ARMhf" if arch=="armhf" else b"ARM64")
            emit('f',path,mode,len(txt));out.write(txt);files.add(path);stats['bytes']+=len(txt)
    for kind,lst in [('h',hard),('s',links)]:
        for path,target in lst:
            assert path not in files and path not in dirs
            if kind=='h':assert target in files
            assert 0<len(target.encode())<2048
            emit(kind,path,0,len(target.encode()));out.write(target.encode());files.add(path)
    out.write(b'\0'*9)
os.replace(dest+'.part',dest)
with open(os.path.join(os.path.dirname(dest),"runtime.properties"),"w",encoding="ascii") as meta:
    meta.write("arch="+arch+"\nrecords="+str(sum(stats[k] for k in "dfhs"))+"\n")
print(stats,os.path.getsize(dest),sha(dest),flush=True)
