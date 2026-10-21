"""Windows regression: synthetic profile, actual desktop child, no production keys."""
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from lib.desktop_runtime import launch


class DesktopRuntimeTests(unittest.TestCase):
    def test_rejects_relative_executables_and_embedded_nul_before_launch(self):
        with self.assertRaises(ValueError):
            launch(["python.exe"])
        with self.assertRaises(ValueError):
            launch([sys.executable, "bad\0argument"])

    def test_desktop_child_preserves_argv_and_uses_one_real_profile_across_restarts(self):
        with tempfile.TemporaryDirectory(prefix="linkos-runtime-", dir=os.environ.get("LINKOS_TEST_OUTPUT")) as root:
            root = Path(root).resolve()
            probe = root / "probe.py"
            probe.write_text('''import ctypes, json, os, shutil, sys
from ctypes import wintypes as w
from pathlib import Path
profile=Path(os.environ["LOCALAPPDATA"])/"LinkOS/RuntimeProbe"/sys.argv[2]
profile.mkdir(parents=True, exist_ok=True)
marker=profile/"marker.txt"
if not marker.exists():marker.write_text("same-profile",encoding="utf-8")
kernel=ctypes.WinDLL("kernel32",use_last_error=True)
kernel.CreateFileW.argtypes=[w.LPCWSTR,w.DWORD,w.DWORD,ctypes.c_void_p,w.DWORD,w.DWORD,w.HANDLE];kernel.CreateFileW.restype=w.HANDLE
kernel.GetFinalPathNameByHandleW.argtypes=[w.HANDLE,w.LPWSTR,w.DWORD,w.DWORD];kernel.CloseHandle.argtypes=[w.HANDLE]
h=kernel.CreateFileW(str(marker),0,7,None,3,0,None)
value=ctypes.create_unicode_buffer(32768);assert kernel.GetFinalPathNameByHandleW(h,value,len(value),0);kernel.CloseHandle(h)
Path(sys.argv[1]).write_text(json.dumps({"expected":str(marker),"physical":value.value,"argv":sys.argv[4:],"marker":marker.read_text("utf-8")}),encoding="utf-8")
if sys.argv[3]=="last":shutil.rmtree(profile)
''', encoding="utf-8")
            argv = ["", "中文 path", 'quote"and\\', "C:\\path with space\\", "--background"]
            values = []
            for index in range(2):
                output = root / f"result-{index}.json"
                with launch([sys.executable, "-B", str(probe), str(output), root.name, "last" if index else "first", *argv]) as child:
                    self.assertEqual(child.wait(30), 0)
                value = json.loads(output.read_text("utf-8"))
                physical = value["physical"].removeprefix("\\\\?\\")
                self.assertEqual(os.path.normcase(physical), os.path.normcase(value["expected"]))
                self.assertEqual(value["argv"], argv)
                self.assertEqual(value["marker"], "same-profile")
                values.append(value)
            self.assertEqual(values[0]["physical"], values[1]["physical"])


if __name__ == "__main__":
    unittest.main()
