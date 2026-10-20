"""Call the current user's LinkOS API without UI automation or token output."""
import argparse
import base64
import ctypes
from ctypes import wintypes
import json
import os
from pathlib import Path
import re
import sys
import urllib.error
import urllib.request


def unprotect(value):
    if os.name != "nt":
        raise ValueError("Desktop API credentials require this Windows user")
    class Blob(ctypes.Structure):
        _fields_ = [("size", wintypes.DWORD), ("data", ctypes.POINTER(ctypes.c_ubyte))]
    raw = base64.b64decode(value, validate=True)
    if not raw or len(raw) > 16384:
        raise ValueError("Invalid credential size")
    buffer = (ctypes.c_ubyte * len(raw)).from_buffer_copy(raw)
    source, target = Blob(len(raw), buffer), Blob()
    crypt = ctypes.WinDLL("crypt32", use_last_error=True)
    crypt.CryptUnprotectData.argtypes = [ctypes.POINTER(Blob), ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, wintypes.DWORD, ctypes.POINTER(Blob)]
    crypt.CryptUnprotectData.restype = wintypes.BOOL
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel.LocalFree.argtypes = [ctypes.c_void_p]
    kernel.LocalFree.restype = ctypes.c_void_p
    if not crypt.CryptUnprotectData(ctypes.byref(source), None, None, None, None, 1, ctypes.byref(target)):
        raise ValueError("Cannot decrypt API credential as this Windows user")
    try:
        token = ctypes.string_at(target.data, target.size).decode("ascii")
        if not re.fullmatch(r"[0-9a-f]{64}", token):
            raise ValueError("Invalid API credential")
        return token
    finally:
        ctypes.memset(target.data, 0, target.size)
        kernel.LocalFree(target.data)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def call(state_dir, method, path, body=None):
    manifest = Path(state_dir) / "local-api.json"
    if manifest.stat().st_size > 32768:
        raise ValueError("API descriptor too large")
    value = json.loads(manifest.read_text("utf-8"))
    if value.get("version") != 1 or not isinstance(value.get("pid"), int) or value["pid"] <= 0:
        raise ValueError("Invalid API descriptor")
    base = value.get("base_url", "")
    if not re.fullmatch(r"http://127\.0\.0\.1:[1-9][0-9]{0,4}", base) or int(base.rsplit(":", 1)[1]) > 65535:
        raise ValueError("API must use loopback HTTP")
    token = unprotect(value["token_dpapi"])
    data = None if body is None else json.dumps(body, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if data is not None and len(data) > 16384:
        raise ValueError("API body too large")
    request = urllib.request.Request(base + path, data=data, method=method, headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
    # Never leak the credential through a configured proxy or HTTP redirect.
    client = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    with client.open(request, timeout=35) as response:
        raw = response.read(1048577)
        if len(raw) > 1048576:
            raise ValueError("API response too large")
        return json.loads(raw)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--state-dir", default=str(Path(os.environ.get("LOCALAPPDATA", "")) / "dev.linkos.desktop"))
    parser.add_argument("--method", choices=["GET", "PUT", "POST"], default="GET")
    parser.add_argument("--path", choices=['/v1/mirror', '/v1/mirror/input', '/v1/mirror/release', '/v1/mirror/volume', '/v1/mirror/files', '/v1/mirror/cancel-files', '/v1/mirror/deliver', '/v1/mirror/drag', '/v1/ui/notification-center', '/v1/update', '/v1/update/configuration', '/v1/files', '/v1/files/send', '/v1/files/save-to-phone', '/v1/files/action', '/v1/files/reveal', '/v1/files/open', '/v1/files/folder', '/v1/peripherals', '/v1/peripherals/request', '/v1/peripherals/copy-photo', '/v1/peripherals/photo-preview', '/v1/screen', '/v1/screen/stop', '/v1/clipboard', '/v1/clipboard/configuration', "/v1/notifications", "/v1/notifications/configuration", "/v1/notifications/action", "/v1/status", "/v1/chat", "/v1/channels/wifi", "/v1/channels/bluetooth", "/v1/connection/stop", "/v1/audio/status", "/v1/audio/devices", "/v1/audio/configuration", "/v1/audio/volume", "/v1/audio/stop"], default="/v1/status")
    parser.add_argument("--json", dest="body", help="JSON body; camera flip: /v1/peripherals/request with device, op=camera_flip, entry=current camera request ID, offset=0, audio=null")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    result = call(args.state_dir, args.method, args.path, None if args.body is None else json.loads(args.body))
    text = json.dumps(result, ensure_ascii=False, indent=2)
    if args.output:
        args.output.write_text(text + "\n", "utf-8")
    else:
        print(text)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    try:
        main()
    except urllib.error.HTTPError as error:
        print(json.dumps({"status": error.code, "error": "API request rejected"}), file=sys.stderr)
        sys.exit(1)
    except (OSError, ValueError, KeyError, urllib.error.URLError):
        print("Desktop API unavailable or invalid request; check the running LinkOS and state directory.", file=sys.stderr)
        sys.exit(1)
