"""Explicit endpoint mute/PCM/lifetime integration; run under an active FIFO ticket.

Prefer a virtual render endpoint for first stage. Restores the exact initial
mute state, checks volume preservation, and uses synthetic PCM without recording.
"""
import argparse
import ctypes
from ctypes import wintypes
import json
from pathlib import Path
import queue
import subprocess
import sys
import threading
import time
import uuid

FLAGS = subprocess.CREATE_NO_WINDOW


def set_mute(endpoint, value):
    # Test-only system adapter. No application endpoint or permission bypass.
    ole = ctypes.OleDLL('ole32')
    class Guid(ctypes.Structure):
        _fields_ = [('data', ctypes.c_ubyte * 16)]
    def guid(value): return Guid((ctypes.c_ubyte * 16).from_buffer_copy(uuid.UUID(value).bytes_le))
    def call(pointer, index, args, *values):
        table = ctypes.cast(pointer, ctypes.POINTER(ctypes.POINTER(ctypes.c_void_p))).contents
        fn = ctypes.WINFUNCTYPE(ctypes.c_long, ctypes.c_void_p, *args)(table[index])
        result = fn(pointer, *values)
        if result < 0: raise OSError(f'COM HRESULT {result & 0xffffffff:08x}')
    ole.CoInitializeEx(None, 0)
    pointers = []
    try:
        enumerator = ctypes.c_void_p()
        cls = guid('bcde0395-e52f-467c-8e3d-c4579291692e')
        iid = guid('a95664d2-9614-4f35-a746-de8db63617e6')
        ole.CoCreateInstance.argtypes = [ctypes.POINTER(Guid), ctypes.c_void_p, wintypes.DWORD, ctypes.POINTER(Guid), ctypes.POINTER(ctypes.c_void_p)]
        hr = ole.CoCreateInstance(ctypes.byref(cls), None, 1, ctypes.byref(iid), ctypes.byref(enumerator))
        if hr < 0: raise OSError('Cannot create endpoint enumerator')
        pointers.append(enumerator)
        device = ctypes.c_void_p()
        call(enumerator, 5, [wintypes.LPCWSTR, ctypes.POINTER(ctypes.c_void_p)], endpoint, ctypes.byref(device))
        pointers.append(device)
        volume = ctypes.c_void_p()
        volume_id = guid('5cdf2c82-841e-4546-9722-0cf74078229a')
        call(device, 3, [ctypes.POINTER(Guid), wintypes.DWORD, ctypes.c_void_p, ctypes.POINTER(ctypes.c_void_p)], ctypes.byref(volume_id), 1, None, ctypes.byref(volume))
        pointers.append(volume)
        call(volume, 14, [wintypes.BOOL, ctypes.c_void_p], value, None)
    finally:
        for pointer in reversed(pointers): call(pointer, 2, [])
        ole.CoUninitialize()


def line(child):
    received = queue.Queue()
    worker = threading.Thread(target=lambda: received.put(child.stdout.readline(16)), daemon=True)
    worker.start()
    try: return received.get(timeout=4).strip()
    finally: worker.join(timeout=.1)


def state(helper, endpoint):
    return json.loads(subprocess.check_output([helper, '--share-mute-state', endpoint], creationflags=FLAGS, timeout=4))


def start(helper, endpoint):
    child = subprocess.Popen([helper, '--share-mute-lease', endpoint], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE, creationflags=FLAGS)
    try:
        original = line(child)
        assert original in [b'STATE 0', b'STATE 1'], original
        child.stdin.write(b'MUTE\n'); child.stdin.flush()
        assert line(child) == b'READY'
        return child
    except BaseException:
        child.stdin.close()
        try: child.wait(timeout=4)
        except subprocess.TimeoutExpired: child.kill(); child.wait()
        raise


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--helper', required=True)
    cli.add_argument('--endpoint', required=True)
    cli.add_argument('--out', required=True)
    cli.add_argument('--orphan', action='store_true', help=argparse.SUPPRESS)
    args = cli.parse_args()
    if args.orphan:
        child = start(args.helper, args.endpoint)
        Path(args.out).write_text(str(child.pid), 'utf-8')
        # Abrupt application exit: no destructors/atexit. The pipe still closes.
        import os
        os._exit(0)
    initial = state(args.helper, args.endpoint)
    result = {'endpoint': args.endpoint, 'initial': initial}
    children = []
    try:
        for original in [False, True]:
            set_mute(args.endpoint, original)
            child = start(args.helper, args.endpoint); children.append(child)
            active = state(args.helper, args.endpoint)
            assert active['muted'] and active['volume'] == initial['volume']
            rejected = subprocess.run([args.helper, '--share-mute-lease', args.endpoint], input=b'MUTE\n', capture_output=True, creationflags=FLAGS, timeout=4)
            assert rejected.returncode != 0 and b'READY' not in rejected.stdout
            pcm = subprocess.run([sys.executable, '-B', str(Path(__file__).with_name('shared-audio-native-check.py')), '--helper', args.helper, '--endpoint', args.endpoint], capture_output=True, creationflags=FLAGS, timeout=15)
            assert pcm.returncode == 0, pcm.stderr.decode('utf-8', 'replace')
            child.stdin.close(); assert child.wait(timeout=4) == 0
            after = state(args.helper, args.endpoint)
            assert after == {'muted': original, 'volume': initial['volume']}, after
            result[f'initialMute{original}'] = {'mutedPcm': json.loads(pcm.stdout), 'restored': after, 'concurrentLeaseRejected': True}
        set_mute(args.endpoint, False)
        child = start(args.helper, args.endpoint); children.append(child)
        set_mute(args.endpoint, False)
        assert child.wait(timeout=4) == 3
        assert not state(args.helper, args.endpoint)['muted']
        result['userUnmutePreserved'] = True
        orphan_pid = Path(args.out).with_suffix('.pid')
        process = subprocess.run([sys.executable, '-B', __file__, '--helper', args.helper, '--endpoint', args.endpoint, '--out', str(orphan_pid), '--orphan'], creationflags=FLAGS, timeout=8)
        assert process.returncode == 0
        pid = int(orphan_pid.read_text()); orphan_pid.unlink()
        kernel = ctypes.WinDLL('kernel32', use_last_error=True)
        kernel.OpenProcess.argtypes = [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD]; kernel.OpenProcess.restype = wintypes.HANDLE
        handle = kernel.OpenProcess(0x100000, False, pid)
        if handle:
            kernel.WaitForSingleObject.argtypes = [wintypes.HANDLE, wintypes.DWORD]
            kernel.CloseHandle.argtypes = [wintypes.HANDLE]
            try: assert kernel.WaitForSingleObject(handle, 4000) == 0
            finally: kernel.CloseHandle(handle)
        assert not state(args.helper, args.endpoint)['muted']
        result['abruptParentExitRestored'] = True
    finally:
        for child in children:
            if child.stdin and not child.stdin.closed: child.stdin.close()
            try: child.wait(timeout=4)
            except subprocess.TimeoutExpired: child.kill(); child.wait()
        set_mute(args.endpoint, initial['muted'])
        result['final'] = state(args.helper, args.endpoint)
        assert result['final'] == initial
        Path(args.out).write_text(json.dumps(result, indent=2), 'utf-8')
    print(json.dumps(result))


if __name__ == '__main__': main()
