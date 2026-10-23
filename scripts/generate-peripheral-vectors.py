"""Development-only contract vector generation; normal verification reads saved vectors."""
import json
import struct
from pathlib import Path

root = Path(__file__).resolve().parent.parent
identifier = "00112233445566778899aabbccddeeff"
request = {"v": 1, "type": "peripheral_request", "id": identifier, "op": "roots"}
valid = [json.dumps(request, separators=(",", ":"))]
for op in ("camera", "microphone", "photo", "list", "fetch", "stop"):
    row = dict(request, op=op)
    if op in ("list", "fetch", "stop"):
        row["entry"] = "1" * 32
    valid.append(json.dumps(row, separators=(",", ":")))
valid.append(json.dumps(dict(request, op="camera", entry="1" * 32), separators=(",", ":")))
invalid = []
for change in ({"v": 2}, {"id": "../outside"}, {"op": "delete"}, {"op": "fetch"}, {"entry": "content://arbitrary/path"}, {"offset": -1}, {"offset": 20001}, {"offset": 1.5}, {"offset": "1"}, {"v": "1"}, {"path": "/storage/emulated/0"}):
    invalid.append(json.dumps(dict(request, **change), separators=(",", ":")))
invalid.append(valid[0][:-1] + ',"op":"camera"}')
invalid.append(json.dumps(dict(request, op="camera", entry="1" * 32, offset=1), separators=(",", ":")))
packets = []
for kind, payload in ((1, bytes.fromhex("ffd8ffd9")), (2, bytes.fromhex("0000ff7f0080"))):
    data = b"LPAV" + bytes((1, kind, 0, 0)) + bytes.fromhex(identifier) + struct.pack(">IQ", 3, 123456) + payload
    packets.append(dict(kind=kind, id=identifier, sequence=3, timeUs=123456, payload=payload.hex(), hex=data.hex()))
listings = []
for count, name, accepted in ((1, '中文"文件夹', True), (30, '中文目录', False), (1, 'x' * 1024, True)):
    entries = [dict(id="1" * 32, name=name, directory=True, size=0, mime="vnd.android.document/directory", modified=0) for _ in range(count)]
    value = json.dumps(dict(v=1, type="peripheral_listing", id=identifier, entries=entries, next=20000), ensure_ascii=False, separators=(",", ":"))
    listings.append(dict(value=value, accepted=accepted))
contract = {
    "name": "LinkOS phone peripherals", "version": 1,
    "authorization": "Authenticated pinned TLS only. Phone explicitly confirms capture and grants read-only SAF folders per trusted computer.",
    "negotiation": {"type": "peripheral_hello", "features": ["camera", "microphone", "photo", "folders"]},
    "request": {"type": "peripheral_request", "ops": ["camera", "microphone", "photo", "roots", "list", "fetch", "stop", "album", "album_fetch", "album_verify", "album_delete", "album_commit"], "id": "16 random bytes as lower hex", "entry": "opaque session-scoped entry or stopped request ID; never a path", "offset": "integer 0..20000", "maxBytes": 4096},
    "responses": {"peripheral_state": ["waiting", "starting", "ready", "streaming", "transferring", "completed", "failed", "stopped"], "peripheral_listing": "up to 50 opaque entries and optional provider next offset; complete UTF-8 JSON including envelope and escaping <=4096 bytes; roots and list both honor offset/next without dropping entries; root display labels <=256 UTF-16 units", "peripheral_delivery": "request id and exact transfer-v1 ID, sent before the offer"},
    "albumBackup": "See album-backup-v1.json; ordinary hello stays compatible with older desktops. Album operations require updated peers; never changes folder read-only behavior.",
    "media": {"headerBytes": 36, "magic": "LPAV", "version": 1, "kind": {"1": "JPEG, max 1280 per dimension", "2": "PCM signed LE16 mono 48000 Hz"}, "reserved": "two zero bytes", "requestId": "16 bytes", "sequence": "BE uint32, max 2^31-1, strictly increases", "timeUs": "BE uint64, monotonic sender time, max 2^63-1", "payloadMaxBytes": 64000, "audioMaxBytes": 8192, "audioLength": "nonempty and even", "transports": "Wi-Fi only; USB ADB forwarding is verification, not a physical USB transport"},
    "lifecycle": "stop/disconnect/revoke/timeout closes capture and native bridges; no permission inherited from discovery or reconnection; stale camera input becomes black after 2s",
    "cameraControl": "camera with nonempty entry and offset=0 flips the already confirmed streaming camera identified by entry. The control has a fresh id and camera state replies under that id; completed only after a new-lens frame is sent. Original request id, media sequence and microphone remain. Unknown/stopped/unconfirmed target or busy/missing lens fails; stop/disconnect cancels dependent controls. Older phones reject the duplicate camera request without stopping the original stream. Desktop local command is camera_flip; it serializes to this existing camera wire operation, preserving the four-feature hello.",
    "files": "reuse transfer-v1 hashes and atomic no-overwrite commit; exact ID correlates receipt; modification stays on PC",
    "vectors": dict(validRequests=valid, invalidRequests=invalid, packets=packets, listings=listings),
}
(root / "protocol/peripheral-v1.json").write_text(json.dumps(contract, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
