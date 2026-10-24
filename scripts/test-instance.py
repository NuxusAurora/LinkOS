"""Start/status/stop an isolated EXE + AVD lane under an existing test reservation.

Creates no queue tickets implicitly. Keep the ticket active until stop succeeds.
"""
import argparse
import ctypes
from ctypes import wintypes
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import time
import re

ROOT = Path(__file__).resolve().parents[1]
QUEUE = ROOT / ".agents/skills/linkos-test-queue/scripts/reserve.py"
LANES = {"a": ("lane-a", "emulator-5580"), "b": ("lane-b", "emulator-5582")}
KERNEL = ctypes.WinDLL("kernel32", use_last_error=True)
KERNEL.OpenProcess.argtypes = [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD]
KERNEL.OpenProcess.restype = wintypes.HANDLE
KERNEL.CloseHandle.argtypes = [wintypes.HANDLE]
KERNEL.QueryFullProcessImageNameW.argtypes = [wintypes.HANDLE, wintypes.DWORD, wintypes.LPWSTR, ctypes.POINTER(wintypes.DWORD)]
KERNEL.GetProcessTimes.argtypes = [wintypes.HANDLE] + [ctypes.POINTER(wintypes.FILETIME)] * 4
KERNEL.GetExitCodeProcess.argtypes = [wintypes.HANDLE, ctypes.POINTER(wintypes.DWORD)]


def exited(handle):
    code = wintypes.DWORD()
    if not KERNEL.GetExitCodeProcess(handle, ctypes.byref(code)):
        raise ctypes.WinError(ctypes.get_last_error())
    return code.value != 259


def process_identity(pid):
    handle = KERNEL.OpenProcess(0x1000, False, pid)
    if not handle:
        if ctypes.get_last_error() == 87:
            return None
        raise OSError(ctypes.get_last_error(), "Cannot inspect process; retain reservation")
    try:
        if exited(handle):
            return None
        size = wintypes.DWORD(32768)
        name = ctypes.create_unicode_buffer(size.value)
        if not KERNEL.QueryFullProcessImageNameW(handle, 0, name, ctypes.byref(size)):
            if exited(handle):
                return None
            raise ctypes.WinError(ctypes.get_last_error())
        stamps = [wintypes.FILETIME() for _ in range(4)]
        if not KERNEL.GetProcessTimes(handle, *[ctypes.byref(s) for s in stamps]):
            raise ctypes.WinError(ctypes.get_last_error())
        created = (stamps[0].dwHighDateTime << 32) | stamps[0].dwLowDateTime
        return {"executable": str(Path(name.value).resolve()), "creation_filetime": created}
    finally:
        KERNEL.CloseHandle(handle)


def execute(*args):
    result = subprocess.run(list(map(str, args)), capture_output=True, text=True, encoding="utf-8", errors="replace")
    if result.returncode:
        raise RuntimeError(result.stderr.strip() or result.stdout.strip() or f"Command failed: {args[0]}")
    return result.stdout.strip()


def no_links(path):
    for part in [path, *path.parents]:
        if part.is_symlink() or part.is_junction():
            raise ValueError("Test path contains a reparse point")


def save(path, value):
    no_links(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    pending = path.with_suffix(".pending")
    no_links(pending)
    pending.write_text(json.dumps(value, indent=2), encoding="utf-8")
    os.replace(pending, path)


def reservation(args):
    state = json.loads(execute(sys.executable, "-B", QUEUE, "--project", ROOT, "status"))
    row = next((r for r in state["tickets"] if r["ticket"] == args.ticket and r["owner"] == args.owner), None)
    cleanup = getattr(args, "action", None) == "stop" and row and row.get("state") == "active"
    if not row or (not row["ready"] and not cleanup) or Path(row["worktree"]).resolve() != ROOT:
        raise ValueError("An active ticket owned by this worktree is required")
    allowed = row.get("resources", ["global-exclusive"])
    if getattr(args,"instance",None) and "global-exclusive" not in allowed:
        raise ValueError("A custom test identity requires a global-exclusive ticket")
    if "global-exclusive" not in allowed and f"slot:{args.lane}" not in allowed:
        raise ValueError("Ticket does not own this lane")

def instance_name(lane,requested=None):
    if requested is None:return LANES[lane][0]
    reserved={'con','prn','aux','nul',*[f'{prefix}{n}' for prefix in ('com','lpt') for n in range(1,10)]}
    if not re.fullmatch(r'[a-z0-9-]{1,32}',requested) or requested in reserved:
        raise ValueError("Invalid isolated instance ID")
    return requested


def reverse_rows(adb, serial):
    output = execute(adb, "-s", serial, "reverse", "--list")
    return [line.split()[-2:] for line in output.splitlines() if len(line.split()) >= 2]


def stop(lease_path, profile, adb, lease):
    identity = process_identity(lease["pid"])
    if identity is not None and identity != lease["process"]:
        raise ValueError("PID was reused; preserve evidence and investigate before cleanup")
    if identity:
        runtime = json.loads((profile / "runtime.json").read_text(encoding="utf-8"))
        if runtime["pid"] != lease["pid"]:
            raise ValueError("Runtime manifest no longer belongs to this process")
        save(profile / "stop-request.json", {k: runtime[k] for k in ("pid", "started_unix_ms")})
        deadline = time.monotonic() + 20
        while process_identity(lease["pid"]) is not None:
            if time.monotonic() >= deadline:
                raise TimeoutError("EXE did not stop; retain ticket and inspect process")
            time.sleep(0.2)
    if lease.get("reverse"):
        pair = lease["reverse"]
        rows = reverse_rows(adb, lease["serial"])
        if pair in rows:
            execute(adb, "-s", lease["serial"], "reverse", "--remove", pair[0])
        elif any(row[0] == pair[0] for row in rows):
            raise ValueError("Reverse mapping changed owner; do not remove it")
    if lease.get("pending_reverse") in reverse_rows(adb, lease["serial"]):
        raise ValueError("Ambiguous mapping from interrupted start; inspect ownership before closing ticket")
    lease["stopped"] = True
    save(lease_path, lease)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["start", "status", "stop"])
    parser.add_argument("--lane", choices=LANES, required=True)
    parser.add_argument("--ticket", type=int)
    parser.add_argument("--owner")
    parser.add_argument("--exe", type=Path)
    parser.add_argument("--instance", help="Unique identity under a global-exclusive ticket; lane still selects the AVD")
    args = parser.parse_args()
    _, serial = LANES[args.lane]
    instance=instance_name(args.lane,args.instance)
    profile = Path(os.environ["LOCALAPPDATA"]) / "LinkOS/TestInstances" / instance
    no_links(profile)
    lease_path = ROOT / "artifacts/test-instances" / (instance + ".json")
    adb = Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe"
    if args.action == "status":
        print((profile / "runtime.json").read_text(encoding="utf-8") if (profile / "runtime.json").exists() else '{"phase":"absent"}')
        return
    reservation(args)
    if args.action == "stop":
        lease = json.loads(lease_path.read_text(encoding="utf-8"))
        if lease["ticket"] != args.ticket or lease["owner"] != args.owner:
            raise ValueError("Lease belongs to another reservation")
        stop(lease_path, profile, adb, lease)
        print(json.dumps({"stopped": True, "lane": args.lane}))
        return
    if not args.exe or not args.exe.is_file():
        raise ValueError("--exe must identify the tested EXE")
    if lease_path.exists():
        previous = json.loads(lease_path.read_text(encoding="utf-8"))
        if not previous.get("stopped"):
            raise ValueError("Previous lease needs stop/recovery before starting")
    if execute(adb, "-s", serial, "get-state") != "device" or execute(adb, "-s", serial, "shell", "getprop", "sys.boot_completed") != "1":
        raise ValueError("Named AVD is not ready; start it under the same reservation first")
    exe = args.exe.resolve()
    # Debug console builds must not keep a caller's captured pipes open after
    # this short-lived launcher exits. Readiness remains runtime.json-based.
    child = subprocess.Popen([str(exe), "--test-instance", instance], cwd=exe.parent,
                             stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                             stderr=subprocess.DEVNULL, creationflags=subprocess.CREATE_NO_WINDOW)
    identity = process_identity(child.pid)
    lease = {"pid": child.pid, "process": identity, "ticket": args.ticket, "owner": args.owner, "serial": serial, "stopped": False}
    save(lease_path, lease)
    deadline = time.monotonic() + 60
    try:
        while True:
            if child.poll() is not None:
                raise RuntimeError("EXE exited before becoming ready (possibly duplicate instance)")
            try:
                runtime = json.loads((profile / "runtime.json").read_text(encoding="utf-8"))
                if runtime["pid"] == child.pid and runtime["phase"] == "ready":
                    break
            except (OSError, ValueError, KeyError):
                pass
            if time.monotonic() >= deadline:
                raise TimeoutError("Runtime did not become ready; retain lease for recovery")
            time.sleep(0.2)
        if runtime["sha256"] != hashlib.sha256(exe.read_bytes()).hexdigest():
            raise ValueError("EXE changed after launch")
        match = re.fullmatch(r"wss://127\.0\.0\.1:(\d+)/linkos", runtime["endpoint"])
        if not match:
            raise ValueError("Invalid isolated endpoint")
        port = int(match[1])
        pair = [f"tcp:{port}", f"tcp:{port}"]
        if any(row[0] == pair[0] for row in reverse_rows(adb, serial)):
            raise ValueError("Device port already mapped; do not replace another mapping")
        # Record intent, but never claim ownership until --no-rebind succeeds.
        lease["pending_reverse"] = pair
        save(lease_path, lease)
        execute(adb, "-s", serial, "reverse", "--no-rebind", *pair)
        lease["reverse"] = pair
        lease.pop("pending_reverse")
        save(lease_path, lease)
        print(json.dumps({"lane": args.lane, "pid": child.pid, "serial": serial, "endpoint": runtime["endpoint"]}))
    except Exception:
        # Preserve the lease on an unready process: do not kill by name or free the ticket.
        # Even a dead EXE may have left an owned/pending reverse mapping.
        # Only explicit stop, which checks both resources, completes the lease.
        raise


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        print(json.dumps({"error": str(error)}), file=sys.stderr)
        sys.exit(1)
