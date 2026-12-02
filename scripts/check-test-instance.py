"""Windows process identity regression, including exited processes with retained handles."""
import importlib.util
from pathlib import Path
import subprocess
import sys
import unittest
import json
import tempfile
from types import SimpleNamespace
from unittest.mock import patch

spec=importlib.util.spec_from_file_location("launcher",Path(__file__).with_name("test-instance.py"))
launcher=importlib.util.module_from_spec(spec)
spec.loader.exec_module(launcher)

class ProcessIdentityTests(unittest.TestCase):
    def test_direct_share_driver_rejects_paused_ticket_before_device_access(self):
        spec=importlib.util.spec_from_file_location('share_driver',Path(__file__).with_name('direct-share-device-test.py'))
        driver=importlib.util.module_from_spec(spec);spec.loader.exec_module(driver)
        row=dict(ticket=1,owner='test',state='active',ready=False,worktree=str(driver.ROOT),resources=['global-exclusive'])
        with tempfile.TemporaryDirectory(prefix='direct-share-guard-') as output:
            with patch.object(sys,'argv',['relay','--ticket','1','--owner','test','--out',output]), patch.object(driver.subprocess,'run',return_value=SimpleNamespace(stdout=json.dumps({'tickets':[row]}))) as run:
                with self.assertRaisesRegex(RuntimeError,'Active ready'):driver.main()
                self.assertEqual(run.call_count,1)

    def test_single_end_driver_rejects_paused_ticket_before_device_access(self):
        root=Path(__file__).resolve().parents[1]
        row=dict(ticket=1,owner='test',state='active',ready=False,worktree=str(root),resources=['global-exclusive'])
        status=json.dumps({'tickets':[row]}).replace("'","''")
        script=str(root/'scripts/single-end-device-test.ps1').replace("'","''")
        # Invalid serial is a second boundary: a missed queue gate still cannot reach ADB.
        code=f"function py {{ '{status}' }}; & '{script}' -Ticket 1 -Owner test -HostTestBinary unused -OutputDirectory unused -Serial blocked-probe"
        result=subprocess.run(['powershell','-NoProfile','-NonInteractive','-Command',code],capture_output=True,text=True)
        self.assertNotEqual(result.returncode,0)
        self.assertIn('active FIFO ticket required',result.stdout+result.stderr)

    def test_external_guard_blocks_start_but_allows_owned_active_cleanup(self):
        args=SimpleNamespace(ticket=1,owner='test',lane='a',instance=None,action='start')
        row=dict(ticket=1,owner='test',ready=False,state='active',worktree=str(launcher.ROOT),resources=['slot:a'])
        with patch.object(launcher,'execute',return_value=json.dumps({'tickets':[row]})) as execute:
            with self.assertRaises(ValueError):launcher.reservation(args)
            args.action='stop'
            launcher.reservation(args)
            row['state']='waiting'
            execute.return_value=json.dumps({'tickets':[row]})
            with self.assertRaises(ValueError):launcher.reservation(args)
    def test_unique_identity_paths_are_bounded_and_legacy_lane_is_unchanged(self):
        self.assertEqual(launcher.instance_name('a'),'lane-a')
        self.assertEqual(launcher.instance_name('b','media-clip-123'),'media-clip-123')
        for name in ['','../lane-a','Lane-a','con','lpt9','a'*33,'a/b','a.b']:
            with self.assertRaises(ValueError):launcher.instance_name('a',name)
    def test_custom_identity_requires_global_resources(self):
        args=SimpleNamespace(ticket=1,owner='test',lane='a',instance='media-clip-123')
        row=dict(ticket=1,owner='test',ready=True,worktree=str(launcher.ROOT),resources=['slot:a'])
        with patch.object(launcher,'execute',return_value=json.dumps({'tickets':[row]})):
            with self.assertRaises(ValueError):launcher.reservation(args)
        row['resources']=['global-exclusive']
        with patch.object(launcher,'execute',return_value=json.dumps({'tickets':[row]})):launcher.reservation(args)
    def test_dead_process_still_cleans_owned_mapping(self):
        lease={"pid":123,"serial":"emulator-5580","reverse":["tcp:1234","tcp:1234"],"stopped":False}
        with patch.object(launcher,"process_identity",return_value=None), patch.object(launcher,"reverse_rows",side_effect=[[lease["reverse"]],[]]), patch.object(launcher,"execute") as execute, patch.object(launcher,"save"):
            launcher.stop(Path("lease.json"),Path("profile"),"adb",lease)
            execute.assert_called_once_with("adb","-s","emulator-5580","reverse","--remove","tcp:1234")
            self.assertTrue(lease["stopped"])

    def test_ambiguous_mapping_keeps_lease_open(self):
        lease={"pid":123,"serial":"emulator-5580","pending_reverse":["tcp:1234","tcp:1234"],"stopped":False}
        with patch.object(launcher,"process_identity",return_value=None), patch.object(launcher,"reverse_rows",return_value=[lease["pending_reverse"]]), patch.object(launcher,"execute") as execute, patch.object(launcher,"save") as save:
            with self.assertRaises(ValueError):
                launcher.stop(Path("lease.json"),Path("profile"),"adb",lease)
            execute.assert_not_called();save.assert_not_called()
            self.assertFalse(lease["stopped"])

    def test_live_then_exited_process_with_handle_retained(self):
        child=subprocess.Popen([sys.executable,"-c","import time;time.sleep(30)"])
        try:
            identity=launcher.process_identity(child.pid)
            self.assertEqual(Path(identity["executable"]),Path(sys.executable).resolve())
            child.terminate();child.wait(timeout=10)
            # Popen still owns its Windows process handle here.
            self.assertIsNone(launcher.process_identity(child.pid))
        finally:
            if child.poll() is None:
                child.terminate();child.wait(timeout=10)

if __name__=="__main__":
    unittest.main(verbosity=2)
