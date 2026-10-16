"""Explicit WASAPI endpoint integration. Synthetic PCM only; no audible-quality claim.

Run under a LinkOS test ticket. Prefer an installed virtual render endpoint to
avoid audible output. Never selects or changes the system default endpoint.
"""
import argparse
import json
import math
import queue
import struct
import subprocess
import threading
import time


def read_exact(stream, size):
    data = bytearray()
    while len(data) < size:
        part = stream.read(size - len(data))
        if not part:
            raise EOFError("native helper ended")
        data.extend(part)
    return bytes(data)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--helper", required=True)
    cli.add_argument("--endpoint", required=True)
    args = cli.parse_args()
    flags = subprocess.CREATE_NO_WINDOW
    devices = json.loads(subprocess.check_output([args.helper, "--share-devices"], creationflags=flags))
    assert any(d["id"] == args.endpoint for d in devices), "explicit endpoint not active"
    invalid = subprocess.run([args.helper, "--share-play", "missing-endpoint"], capture_output=True, creationflags=flags, timeout=5)
    assert invalid.returncode != 0 and b"READY" not in invalid.stdout
    processes = []
    reader = None
    try:
        def start(mode):
            child = subprocess.Popen([args.helper, mode, args.endpoint], stdin=subprocess.PIPE,
                                     stdout=subprocess.PIPE, stderr=subprocess.PIPE, creationflags=flags)
            processes.append(child)
            ready = queue.Queue()
            thread = threading.Thread(target=lambda: ready.put(child.stdout.readline()), daemon=True)
            thread.start()
            assert ready.get(timeout=5).strip() == b"READY", "WASAPI readiness failed"
            thread.join(timeout=1)
            return child
        capture = start("--share-capture")
        frames = queue.Queue(maxsize=100)
        def read_capture():
            try:
                while True:
                    size = struct.unpack(">I", read_exact(capture.stdout, 4))[0]
                    assert 4 <= size <= 7680 and size % 4 == 0
                    frames.put_nowait(read_exact(capture.stdout, size))
            except (EOFError, OSError, queue.Full):
                pass
        reader = threading.Thread(target=read_capture, daemon=True)
        reader.start()
        playback = start("--share-play")
        # Low-amplitude stereo 440Hz at the declared 48kHz PCM16 format.
        block = b"".join(struct.pack("<hh", round(240 * math.sin(2 * math.pi * 440 * n / 48000)),
                                   round(240 * math.sin(2 * math.pi * 440 * n / 48000))) for n in range(1920))
        for _ in range(15):
            playback.stdin.write(struct.pack(">I", len(block)) + block)
            playback.stdin.flush()
            time.sleep(.04)
        peak = 0
        count = 0
        deadline = time.monotonic() + 2
        while time.monotonic() < deadline:
            try:
                pcm = frames.get(timeout=.1)
            except queue.Empty:
                continue
            count += 1
            peak = max(peak, max(abs(v[0]) for v in struct.iter_unpack("<h", pcm)))
        assert count > 0 and peak > 10, "loopback did not contain the rendered test signal"
        playback.stdin.close()
        assert playback.wait(timeout=5) == 0
        print(json.dumps({"stereo48k": True, "frames": count, "peak": peak,
                          "missing_endpoint_rejected": True, "default_device_changed": False,
                          "evidence": "synthetic PCM integration; hardware listening pending"}))
    finally:
        for child in processes:
            if child.poll() is None:
                child.kill()
            child.wait(timeout=5)
            for stream in (child.stdin, child.stdout, child.stderr):
                if stream and not stream.closed:
                    stream.close()
        if reader:
            reader.join(timeout=2)


if __name__ == "__main__":
    main()
