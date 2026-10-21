"""Current-user desktop process context; no credentials, UI, queue or app imports."""
import ctypes
from ctypes import wintypes as w
import os
from pathlib import Path
import subprocess


class StartupInfo(ctypes.Structure):
    _fields_ = [("cb", w.DWORD), ("reserved", w.LPWSTR), ("desktop", w.LPWSTR), ("title", w.LPWSTR),
                ("x", w.DWORD), ("y", w.DWORD), ("width", w.DWORD), ("height", w.DWORD),
                ("x_chars", w.DWORD), ("y_chars", w.DWORD), ("fill", w.DWORD), ("flags", w.DWORD),
                ("show", w.WORD), ("reserved_size", w.WORD), ("reserved_data", ctypes.c_void_p),
                ("stdin", w.HANDLE), ("stdout", w.HANDLE), ("stderr", w.HANDLE)]


class StartupInfoEx(ctypes.Structure):
    _fields_ = [("startup", StartupInfo), ("attributes", ctypes.c_void_p)]


class ProcessInfo(ctypes.Structure):
    _fields_ = [("process", w.HANDLE), ("thread", w.HANDLE), ("pid", w.DWORD), ("thread_id", w.DWORD)]


def kernel_api():
    if os.name != "nt":
        raise ValueError("Requires the current Windows desktop user")
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel.OpenProcess.argtypes = [w.DWORD, w.BOOL, w.DWORD]
    kernel.OpenProcess.restype = w.HANDLE
    kernel.GetCurrentProcess.restype = w.HANDLE
    kernel.CloseHandle.argtypes = [w.HANDLE]
    kernel.InitializeProcThreadAttributeList.argtypes = [ctypes.c_void_p, w.DWORD, w.DWORD, ctypes.POINTER(ctypes.c_size_t)]
    kernel.UpdateProcThreadAttribute.argtypes = [ctypes.c_void_p, w.DWORD, ctypes.c_size_t, ctypes.c_void_p, ctypes.c_size_t, ctypes.c_void_p, ctypes.c_void_p]
    kernel.DeleteProcThreadAttributeList.argtypes = [ctypes.c_void_p]
    kernel.CreateProcessW.argtypes = [w.LPCWSTR, w.LPWSTR, ctypes.c_void_p, ctypes.c_void_p, w.BOOL, w.DWORD, ctypes.c_void_p, w.LPCWSTR, ctypes.POINTER(StartupInfo), ctypes.POINTER(ProcessInfo)]
    kernel.WaitForSingleObject.argtypes = [w.HANDLE, w.DWORD]
    kernel.GetExitCodeProcess.argtypes = [w.HANDLE, ctypes.POINTER(w.DWORD)]
    return kernel


def _user(kernel, process):
    advapi = ctypes.WinDLL("advapi32", use_last_error=True)
    advapi.OpenProcessToken.argtypes = [w.HANDLE, w.DWORD, ctypes.POINTER(w.HANDLE)]
    advapi.GetTokenInformation.argtypes = [w.HANDLE, w.DWORD, ctypes.c_void_p, w.DWORD, ctypes.POINTER(w.DWORD)]
    token = w.HANDLE()
    if not advapi.OpenProcessToken(process, 8, ctypes.byref(token)):
        raise ctypes.WinError(ctypes.get_last_error())
    try:
        size = w.DWORD()
        advapi.GetTokenInformation(token, 1, None, 0, ctypes.byref(size))
        if not 0 < size.value <= 4096:
            raise ValueError("Invalid desktop user token")
        data = ctypes.create_string_buffer(size.value)
        if not advapi.GetTokenInformation(token, 1, data, size, ctypes.byref(size)):
            raise ctypes.WinError(ctypes.get_last_error())
        return data
    finally:
        kernel.CloseHandle(token)


def physical_path(path):
    kernel = kernel_api()
    kernel.CreateFileW.argtypes = [w.LPCWSTR, w.DWORD, w.DWORD, ctypes.c_void_p, w.DWORD, w.DWORD, w.HANDLE]
    kernel.CreateFileW.restype = w.HANDLE
    kernel.GetFinalPathNameByHandleW.argtypes = [w.HANDLE, w.LPWSTR, w.DWORD, w.DWORD]
    handle = kernel.CreateFileW(str(path), 0, 7, None, 3, 0x02000000, None)
    if handle == ctypes.c_void_p(-1).value:
        raise ctypes.WinError(ctypes.get_last_error())
    try:
        value = ctypes.create_unicode_buffer(32768)
        size = kernel.GetFinalPathNameByHandleW(handle, value, len(value), 0)
        if not 0 < size < len(value):
            raise ValueError("Cannot verify physical storage path")
        return value.value
    finally:
        kernel.CloseHandle(handle)


def redirected(path):
    actual = physical_path(path)
    if actual.startswith("\\\\?\\"):
        actual = actual[4:]
    return os.path.normcase(os.path.abspath(path)).rstrip("\\/") != os.path.normcase(actual).rstrip("\\/")


class DesktopProcess:
    def __init__(self, kernel, info):
        self.kernel, self.handle, self.pid = kernel, info.process, info.pid

    def wait(self, timeout=60):
        if self.kernel.WaitForSingleObject(self.handle, int(timeout * 1000)) != 0:
            raise TimeoutError(f"Desktop process {self.pid} has not exited; do not repeat its operation")
        code = w.DWORD()
        if not self.kernel.GetExitCodeProcess(self.handle, ctypes.byref(code)):
            raise ctypes.WinError(ctypes.get_last_error())
        return code.value

    def close(self):
        if self.handle:
            self.kernel.CloseHandle(self.handle)
            self.handle = None

    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.close()


def launch(argv, cwd=None):
    """Explicit executable/argv only; no shell, elevation, inherited handles or UI."""
    if not argv or not Path(argv[0]).is_absolute():
        raise ValueError("Use an explicit absolute executable path")
    command = subprocess.list2cmdline(list(map(str, argv)))
    if "\0" in command or len(command) > 32766:
        raise ValueError("Invalid or oversized desktop command")
    kernel = kernel_api()
    user = ctypes.WinDLL("user32", use_last_error=True)
    user.GetShellWindow.restype = w.HWND
    user.GetWindowThreadProcessId.argtypes = [w.HWND, ctypes.POINTER(w.DWORD)]
    pid = w.DWORD()
    user.GetWindowThreadProcessId(user.GetShellWindow(), ctypes.byref(pid))
    if not pid.value:
        raise ValueError("The current user's interactive desktop is not ready")
    parent = kernel.OpenProcess(0x1080, False, pid.value)
    if not parent:
        raise ctypes.WinError(ctypes.get_last_error())
    initialized = False
    try:
        own, desktop = _user(kernel, kernel.GetCurrentProcess()), _user(kernel, parent)
        advapi = ctypes.WinDLL("advapi32", use_last_error=True)
        advapi.EqualSid.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
        if not advapi.EqualSid(ctypes.c_void_p.from_buffer(own), ctypes.c_void_p.from_buffer(desktop)):
            raise ValueError("Desktop user differs; refusing to change user context")
        size = ctypes.c_size_t()
        kernel.InitializeProcThreadAttributeList(None, 2, 0, ctypes.byref(size))
        if not 0 < size.value <= 65536:
            raise ValueError("Invalid desktop process attributes")
        attributes = ctypes.create_string_buffer(size.value)
        if not kernel.InitializeProcThreadAttributeList(attributes, 2, 0, ctypes.byref(size)):
            raise ctypes.WinError(ctypes.get_last_error())
        initialized = True
        parent_value, policy = w.HANDLE(parent), w.DWORD(1)
        for key, value in [(0x20000, parent_value), (0x20012, policy)]:
            if not kernel.UpdateProcThreadAttribute(attributes, 0, key, ctypes.byref(value), ctypes.sizeof(value), None, None):
                raise ctypes.WinError(ctypes.get_last_error())
        startup = StartupInfoEx()
        startup.startup.cb = ctypes.sizeof(startup)
        startup.startup.flags, startup.startup.show = 1, 0
        startup.attributes = ctypes.cast(attributes, ctypes.c_void_p)
        info = ProcessInfo()
        buffer = ctypes.create_unicode_buffer(command)
        if not kernel.CreateProcessW(str(argv[0]), buffer, None, None, False, 0x80000 | 0x08000000, None, str(cwd) if cwd else None, ctypes.byref(startup.startup), ctypes.byref(info)):
            raise ctypes.WinError(ctypes.get_last_error())
        kernel.CloseHandle(info.thread)
        return DesktopProcess(kernel, info)
    finally:
        if initialized:
            kernel.DeleteProcThreadAttributeList(attributes)
        kernel.CloseHandle(parent)
