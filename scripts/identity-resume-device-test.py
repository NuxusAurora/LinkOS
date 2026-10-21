"""First-stage actual Keystore/Room/TLS resume, emulator-5580 only; FIFO required."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import time

ROOT = Path(__file__).resolve().parent.parent
CLASS = "dev.linkos.app.pairing.IdentityResumeDeviceTest"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ticket", type=int, required=True)
    parser.add_argument("--owner", required=True)
    parser.add_argument("--host-exe", type=Path, required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--test-apk", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    qualification = subprocess.run([os.sys.executable, "-B", str(ROOT / ".agents/skills/linkos-test-queue/scripts/reserve.py"), "poll", "--ticket", str(args.ticket), "--owner", args.owner], cwd=ROOT, capture_output=True, text=True, check=True)
    ticket = json.loads(qualification.stdout)
    if not ticket["ready"] or ticket["state"] != "active" or Path(ticket["worktree"]).resolve() != ROOT:
        raise ValueError("No active reservation for this tested worktree")
    adb = Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe"

    def command(*argv, timeout=60):
        result = subprocess.run(list(map(str, argv)), capture_output=True, timeout=timeout, creationflags=subprocess.CREATE_NO_WINDOW)
        text = result.stdout.decode("utf-8", "replace") + result.stderr.decode("utf-8", "replace")
        if result.returncode:
            raise RuntimeError(f"Command failed ({result.returncode}): {text[-3000:]}")
        return text

    def phone(*argv, timeout=60):
        return command(adb, "-s", "emulator-5580", *argv, timeout=timeout)

    def instrument(method):
        result = phone("shell", "am", "instrument", "-w", "-r", "-e", "class", CLASS + "#" + method, "dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner", timeout=100)
        (output / (method + ".log")).write_text(result, "utf-8")
        if "OK (1 test)" not in result or "FAILURES" in result:
            raise RuntimeError(result[-4000:])

    assert phone("get-state").strip() == "device"
    assert phone("shell", "getprop", "sys.boot_completed").strip() == "1"
    phone("install", "-r", "-t", args.apk, timeout=120)
    phone("install", "-r", "-t", args.test_apk, timeout=120)
    instrument("cleanupOwnedState")
    results = []
    try:
        for stage in range(3):
            phone("shell", "am", "force-stop", "dev.linkos.app")
            if stage == 2:
                phone("install", "-r", "-t", args.apk, timeout=120)
            for name in ["stop", "bridge.json", "result.json"]:
                (output / name).unlink(missing_ok=True)
            env = dict(os.environ, LINKOS_BRIDGE_OUTPUT=str(output))
            with (output / f"host-{stage}.log").open("wb") as log:
                host = subprocess.Popen([str(args.host_exe.resolve()), "--ignored", "--exact", "session::tests::identity_resume_tests::android_identity_resume_host", "--nocapture"], env=env, cwd=ROOT, stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
                try:
                    deadline = time.monotonic() + 20
                    while not (output / "bridge.json").exists():
                        if host.poll() is not None or time.monotonic() > deadline:
                            raise RuntimeError("Identity host did not become ready")
                        time.sleep(.1)
                    info = json.loads((output / "bridge.json").read_text("utf-8"))
                    phone("push", output / "bridge.json", "/data/local/tmp/linkos-identity-resume.json")
                    phone("shell", "run-as", "dev.linkos.app", "cp", "/data/local/tmp/linkos-identity-resume.json", "files/identity-resume-bridge.json")
                    phone("shell", "rm", "-f", "/data/local/tmp/linkos-identity-resume.json")
                    instrument("pairOriginalIdentityOnce" if stage == 0 else "automaticallyResumeOriginalAfterProcessRestartOrCoverInstall")
                finally:
                    (output / "stop").write_text("stop", "utf-8")
                    code = host.wait(25)
                    if code:
                        raise RuntimeError(f"Host stage {stage} failed with {code}")
            result = json.loads((output / "result.json").read_text("utf-8"))
            assert result["trusted_count"] == 1
            assert result["server_id"] == info["server_id"]
            results.append(result)
        assert len({r["identity_sha256"] for r in results}) == 1
        assert len({r["server_id"] for r in results}) == 1
        summary = {"passed": True, "ticket": args.ticket, "serial": "emulator-5580", "api": 36, "host_processes": 3, "controller_clock_days_forward": 3, "android_cover_install": "same-version same-APK install-r, not a future-version installer", "original_identity_kept": True, "trusted_count": 1, "apk_sha256": hashlib.sha256(args.apk.read_bytes()).hexdigest()}
        (output / "summary.json").write_text(json.dumps(summary, indent=2), "utf-8")
        print(json.dumps(summary))
    finally:
        instrument("cleanupOwnedState")
        phone("shell", "rm", "-f", "/data/local/tmp/linkos-identity-resume.json")


if __name__ == "__main__":
    main()
