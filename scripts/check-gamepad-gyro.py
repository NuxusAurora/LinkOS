"""Drive the real Android sensor adapter test on one already-installed AVD under a FIFO ticket."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--ticket", type=int, required=True)
    parser.add_argument("--owner", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if not re.fullmatch(r"emulator-\d+", args.serial):
        parser.error("This helper uses the emulator sensor console; specify an explicit AVD serial.")
    root = Path(__file__).resolve().parents[1]
    queue = root / ".agents/skills/linkos-test-queue/scripts/reserve.py"
    check = subprocess.run([sys.executable, "-B", str(queue), "--project", str(root), "poll", "--ticket", str(args.ticket), "--owner", args.owner], capture_output=True, text=True)
    if check.returncode != 0 or not json.loads(check.stdout).get("ready"):
        raise RuntimeError("Active ready FIFO ticket required; no device action performed.")
    sdk = Path(os.environ.get("ANDROID_HOME", Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk"))
    adb = sdk / "platform-tools/adb.exe"

    def call(*command):
        result = subprocess.run([str(adb), "-s", args.serial, *command], capture_output=True, text=True, timeout=20)
        if result.returncode or "KO:" in result.stdout:
            raise RuntimeError(f"ADB sensor operation failed: {result.stdout[-300:]} {result.stderr[-300:]}")
        return result.stdout

    original = call("emu", "sensor", "get", "gyroscope")
    match = re.search(r"gyroscope\s*=\s*([\d.eE+:\-]+)", original)
    if not match:
        raise RuntimeError("AVD did not report gyroscope state.")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    process = None
    try:
        with args.output.open("x", encoding="utf-8") as output:
            process = subprocess.Popen([str(adb), "-s", args.serial, "shell", "am", "instrument", "-w", "-r", "-e", "class", "dev.linkos.app.modules.GyroHostDeviceTest#native_sensor_reaches_stick_switch_off_preserves_control_and_pause_releases", "dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"], stdout=output, stderr=subprocess.STDOUT)
            injected = False
            deadline = time.monotonic() + 90
            while process.poll() is None:
                text = args.output.read_text(encoding="utf-8", errors="replace")
                if not injected and "gyro_native=awaiting_injection" in text:
                    call("emu", "sensor", "set", "gyroscope", "0.4:0.6:0")
                    injected = True
                if time.monotonic() >= deadline:
                    raise RuntimeError("Sensor instrumentation exceeded 90 seconds.")
                time.sleep(.1)
        text = args.output.read_text(encoding="utf-8", errors="replace")
        if process.returncode or not injected or "gyro_native=received:" not in text or "OK (1 test)" not in text or "FAILURES" in text:
            raise RuntimeError("Native gyroscope test failed; inspect its output (ADB exit alone is insufficient).")
        print("Native SensorManager -> right stick, switch off and lifecycle release: passed.")
    finally:
        try:
            if process is not None and process.poll() is None:
                try:
                    call("shell", "am", "force-stop", "dev.linkos.app")
                finally:
                    if process.poll() is None:
                        process.terminate()
                    process.wait(timeout=10)
        finally:
            call("emu", "sensor", "set", "gyroscope", match.group(1))


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        print(f"ERROR: {error}", file=sys.stderr)
        sys.exit(1)
