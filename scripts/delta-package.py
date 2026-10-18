"""Bounded copy/literal delta for complete signed packages; never installs them."""
import argparse,gzip,hashlib,json,pathlib,struct
MAX=350*1024*1024
MAGIC=b'LINKOSD1'
GEAR=[int.from_bytes(hashlib.sha256(bytes([n])).digest()[:4],'little') for n in range(256)]
def sha(path):
    with pathlib.Path(path).open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def chunks(data):
    start=0;rolling=0
    for i,b in enumerate(data):
        rolling=((rolling<<1)+GEAR[b])&0xffffffff
        size=i+1-start
        if size>=8192 and (rolling&16383==0 or size>=65536):
            yield start,i+1;start=i+1;rolling=0
    if start<len(data):yield start,len(data)
def generate(base,target,patch,base_version,target_version):
    base,target,patch=map(pathlib.Path,(base,target,patch))
    if not 0<base.stat().st_size<=MAX or not 0<target.stat().st_size<=MAX:raise ValueError('Package size')
    old=base.read_bytes();new=target.read_bytes();index={}
    for a,b in chunks(old):index.setdefault(hashlib.sha256(old[a:b]).digest(),(a,b-a))
    with patch.open('wb') as raw,gzip.GzipFile(filename='',fileobj=raw,mode='wb',mtime=0,compresslevel=9) as out:
        out.write(MAGIC+struct.pack('<Q',len(new))+hashlib.sha256(old).digest()+hashlib.sha256(new).digest())
        literal=bytearray()
        def flush():
            if literal:out.write(b'\x01'+struct.pack('<I',len(literal))+literal);literal.clear()
        for a,b in chunks(new):
            match=index.get(hashlib.sha256(new[a:b]).digest())
            if match:flush();out.write(b'\x00'+struct.pack('<QI',*match))
            else:
                if len(literal)+b-a>65536:flush()
                literal.extend(new[a:b])
        flush();out.write(b'\xff')
    return dict(format='linkos-copy-v1',base_version=base_version,target_version=target_version,base_size=len(old),base_sha256=sha(base),target_size=len(new),target_sha256=sha(target),patch_size=patch.stat().st_size,patch_sha256=sha(patch))
def apply(base,patch,output,meta):
    base,patch,output=map(pathlib.Path,(base,patch,output))
    if output.resolve() in (base.resolve(),patch.resolve()):raise ValueError('Output aliases input')
    if output.exists():raise ValueError('Output must be new')
    if not 0<meta['target_size']<=MAX or not 0<meta['patch_size']<=MAX:raise ValueError('Size bound')
    if base.stat().st_size!=meta['base_size'] or sha(base)!=meta['base_sha256'] or patch.stat().st_size!=meta['patch_size'] or sha(patch)!=meta['patch_sha256']:raise ValueError('Input hash')
    def read(f,n):
        value=f.read(n)
        if len(value)!=n:raise ValueError('Truncated delta')
        return value
    try:
        with base.open('rb') as old,gzip.open(patch,'rb') as data,output.open('xb') as out:
            if read(data,8)!=MAGIC or struct.unpack('<Q',read(data,8))[0]!=meta['target_size'] or read(data,32).hex()!=meta['base_sha256'] or read(data,32).hex()!=meta['target_sha256']:raise ValueError('Header')
            total=0;operations=0
            while True:
                op=read(data,1)
                if op==b'\xff':break
                operations+=1
                if operations>131072:raise ValueError('Operation bound')
                if op==b'\x00':
                    offset,length=struct.unpack('<QI',read(data,12))
                    if offset+length>meta['base_size']:raise ValueError('Copy bound')
                    old.seek(offset);source=old
                elif op==b'\x01':length=struct.unpack('<I',read(data,4))[0];source=data
                else:raise ValueError('Opcode')
                if length<=0 or total+length>meta['target_size']:raise ValueError('Output bound')
                remaining=length
                while remaining:
                    block=read(source,min(65536,remaining));out.write(block);remaining-=len(block)
                total+=length
            if total!=meta['target_size'] or data.read(1):raise ValueError('Output length/trailing data')
        if sha(output)!=meta['target_sha256']:raise ValueError('Target hash')
    except BaseException:output.unlink(missing_ok=True);raise
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base',type=pathlib.Path,required=True);p.add_argument('--target',type=pathlib.Path,required=True);p.add_argument('--patch',type=pathlib.Path,required=True);p.add_argument('--metadata',type=pathlib.Path,required=True);p.add_argument('--base-version',required=True);p.add_argument('--target-version',required=True)
    a=p.parse_args();m=generate(a.base,a.target,a.patch,a.base_version,a.target_version);a.metadata.write_text(json.dumps(m,indent=2)+'\n','utf-8');print(json.dumps({'full':m['target_size'],'delta':m['patch_size'],'smaller':m['patch_size']<m['target_size']}))
