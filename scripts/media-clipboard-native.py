"""Native clipboard fixtures for the media integration, under a global FIFO ticket."""
import argparse,base64,ctypes,hashlib,json,os,re,struct,subprocess,sys
from ctypes import wintypes as w
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
u=ctypes.WinDLL('user32',use_last_error=True)
k=ctypes.WinDLL('kernel32',use_last_error=True)
shell=ctypes.WinDLL('shell32',use_last_error=True)
for name in ['GlobalLock','GlobalAlloc']:
    getattr(k,name).restype=ctypes.c_void_p
k.GlobalAlloc.argtypes=[w.UINT,ctypes.c_size_t]
k.GlobalLock.argtypes=[ctypes.c_void_p]
k.GlobalUnlock.argtypes=[ctypes.c_void_p]
k.GlobalFree.argtypes=[ctypes.c_void_p]
k.GlobalSize.argtypes=[ctypes.c_void_p];k.GlobalSize.restype=ctypes.c_size_t
u.OpenClipboard.argtypes=[ctypes.c_void_p]
u.GetClipboardData.argtypes=[w.UINT];u.GetClipboardData.restype=ctypes.c_void_p
u.SetClipboardData.argtypes=[w.UINT,ctypes.c_void_p];u.SetClipboardData.restype=ctypes.c_void_p
u.RegisterClipboardFormatW.argtypes=[w.LPCWSTR];u.RegisterClipboardFormatW.restype=w.UINT
u.CreateWindowExW.argtypes=[w.DWORD,w.LPCWSTR,w.LPCWSTR,w.DWORD,ctypes.c_int,ctypes.c_int,ctypes.c_int,ctypes.c_int,ctypes.c_void_p,ctypes.c_void_p,ctypes.c_void_p,ctypes.c_void_p]
u.CreateWindowExW.restype=ctypes.c_void_p;u.DestroyWindow.argtypes=[ctypes.c_void_p]
shell.DragQueryFileW.argtypes=[ctypes.c_void_p,w.UINT,w.LPWSTR,w.UINT]

def read(kind):
    handle=u.GetClipboardData(kind)
    n=k.GlobalSize(handle) if handle else 0
    if n<=0 or n>128*1024*1024:return None
    p=k.GlobalLock(handle)
    if not p:return None
    try:return ctypes.string_at(p,n)
    finally:k.GlobalUnlock(handle)

def put(kind,data):
    handle=k.GlobalAlloc(2,len(data));p=k.GlobalLock(handle)
    if not p:raise ctypes.WinError(ctypes.get_last_error())
    ctypes.memmove(p,data,len(data));k.GlobalUnlock(handle)
    if not u.SetClipboardData(kind,handle):
        k.GlobalFree(handle);raise ctypes.WinError(ctypes.get_last_error())

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action',choices=['backup','restore','copy-png','copy-file','copy-text','status'])
    parser.add_argument('--ticket',required=True,type=int);parser.add_argument('--owner',required=True)
    parser.add_argument('--path',type=Path);parser.add_argument('--text',default='LinkOS media preflight')
    parser.add_argument('--instance',default='lane-a')
    args=parser.parse_args()
    if not re.fullmatch(r'[a-z0-9-]{1,32}',args.instance):raise ValueError('Invalid test instance')
    result=subprocess.run([sys.executable,'-B',str(ROOT/'.agents/skills/linkos-test-queue/scripts/reserve.py'),'status'],cwd=ROOT,capture_output=True,text=True,check=True)
    row=next((r for r in json.loads(result.stdout)['tickets'] if r['ticket']==args.ticket and r['owner']==args.owner),None)
    if not row or not row['ready'] or Path(row['worktree']).resolve()!=ROOT or 'global-exclusive' not in row.get('resources',['global-exclusive']):raise ValueError('Active global ticket for this worktree required')
    owner=u.CreateWindowExW(0,'STATIC','LinkOS fixture',0,0,0,0,0,None,None,None,None)
    if not owner:raise ctypes.WinError(ctypes.get_last_error())
    try:
        if not u.OpenClipboard(owner):raise ctypes.WinError(ctypes.get_last_error())
        try:
            if args.action=='backup':
                if any(u.IsClipboardFormatAvailable(kind) for kind in [3,9,14,128]):
                    raise ValueError('Clipboard contains GDI/owner-display data; preserve it and do not run destructive clipboard fixtures')
                formats={};kind=0;total=0
                while True:
                    kind=u.EnumClipboardFormats(kind)
                    if not kind:break
                    if kind in [2,3,9,14,128]:continue # GDI handles; request synthesized DIB below.
                    data=read(kind)
                    if data is not None:
                        total+=len(data)
                        if total>128*1024*1024:raise ValueError('Clipboard backup exceeds bounded fixture budget')
                        formats[str(kind)]=base64.b64encode(data).decode('ascii')
                if u.IsClipboardFormatAvailable(8) and '8' not in formats:
                    data=read(8)
                    if data:formats['8']=base64.b64encode(data).decode('ascii')
                args.path.write_text(json.dumps(formats),encoding='utf-8');print(json.dumps({'formats':len(formats)}))
            elif args.action=='status':
                value={'sequence':u.GetClipboardSequenceNumber()}
                if u.IsClipboardFormatAvailable(15):
                    h=u.GetClipboardData(15);n=shell.DragQueryFileW(h,0,None,0);buf=ctypes.create_unicode_buffer(n+1);shell.DragQueryFileW(h,0,buf,n+1);path=Path(buf.value)
                    value.update(path=str(path),sha256=hashlib.sha256(path.read_bytes()).hexdigest())
                if u.IsClipboardFormatAvailable(8):
                    dib=read(8)
                    if dib and len(dib)>=12:value['dib_width'],value['dib_height']=struct.unpack_from('<ii',dib,4)
                png=read(u.RegisterClipboardFormatW('PNG')) if u.IsClipboardFormatAvailable(u.RegisterClipboardFormatW('PNG')) else None
                if png:value['png_sha256']=hashlib.sha256(png).hexdigest()
                text=read(13) if u.IsClipboardFormatAvailable(13) else None
                if text:value['text']=text.decode('utf-16-le').rstrip('\0')
                print(json.dumps(value))
            else:
                if args.action=='restore':formats={int(f):base64.b64decode(b) for f,b in json.loads(args.path.read_text(encoding='utf-8')).items()}
                elif args.action=='copy-text':formats={13:(args.text+'\0').encode('utf-16-le')}
                else:
                    path=args.path.resolve();fixtures=Path(os.environ['LOCALAPPDATA'])/'LinkOS/TestInstances'/args.instance/'fixtures'
                    if not path.is_relative_to(fixtures.resolve()):raise ValueError('Fixture sources must belong to the current instance')
                    if args.action=='copy-png':formats={u.RegisterClipboardFormatW('PNG'):path.read_bytes()}
                    else:formats={15:struct.pack('<IiiII',20,0,0,0,1)+(str(path)+'\0\0').encode('utf-16-le')}
                if not u.EmptyClipboard():raise ctypes.WinError(ctypes.get_last_error())
                for kind,data in formats.items():put(kind,data)
                print(json.dumps({'applied':True}))
        finally:u.CloseClipboard()
    finally:u.DestroyWindow(owner)

if __name__=='__main__':main()
