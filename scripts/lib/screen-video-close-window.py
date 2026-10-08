"""Send the ordinary OS close event only to this test EXE's exact video window."""
import ctypes
from ctypes import wintypes
from pathlib import Path
import sys

exe=Path(sys.argv[1]).resolve()
user=ctypes.WinDLL('user32',use_last_error=True)
kernel=ctypes.WinDLL('kernel32',use_last_error=True)
callback=ctypes.WINFUNCTYPE(wintypes.BOOL,wintypes.HWND,wintypes.LPARAM)
user.EnumWindows.argtypes=[callback,wintypes.LPARAM]
user.GetWindowTextW.argtypes=[wintypes.HWND,wintypes.LPWSTR,ctypes.c_int]
user.GetWindowThreadProcessId.argtypes=[wintypes.HWND,ctypes.POINTER(wintypes.DWORD)]
user.PostMessageW.argtypes=[wintypes.HWND,wintypes.UINT,wintypes.WPARAM,wintypes.LPARAM]
kernel.OpenProcess.argtypes=[wintypes.DWORD,wintypes.BOOL,wintypes.DWORD]
kernel.OpenProcess.restype=wintypes.HANDLE
kernel.QueryFullProcessImageNameW.argtypes=[wintypes.HANDLE,wintypes.DWORD,wintypes.LPWSTR,ctypes.POINTER(wintypes.DWORD)]
kernel.CloseHandle.argtypes=[wintypes.HANDLE]
matches=[]
@callback
def visit(hwnd,_):
    title=ctypes.create_unicode_buffer(512)
    user.GetWindowTextW(hwnd,title,512)
    if title.value!='LinkOS · 手机屏幕':return True
    pid=wintypes.DWORD();user.GetWindowThreadProcessId(hwnd,ctypes.byref(pid))
    process=kernel.OpenProcess(0x1000,False,pid.value)
    if not process:return True
    try:
        path=ctypes.create_unicode_buffer(32768);size=wintypes.DWORD(32768)
        if kernel.QueryFullProcessImageNameW(process,0,path,ctypes.byref(size)) and Path(path.value).resolve()==exe:matches.append(hwnd)
    finally:kernel.CloseHandle(process)
    return True
if not user.EnumWindows(visit,0):raise ctypes.WinError(ctypes.get_last_error())
if len(matches)!=1:raise RuntimeError('Expected exactly one video window owned by the requested test EXE')
if not user.PostMessageW(matches[0],0x0010,0,0):raise ctypes.WinError(ctypes.get_last_error())
print('Posted WM_CLOSE to the owned native video window')
