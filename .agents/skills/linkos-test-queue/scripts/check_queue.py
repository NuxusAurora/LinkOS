"""Verify queue behavior using temporary Git repositories, never app resources."""

from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


QUEUE = Path(__file__).with_name("reserve.py")


class QueueChecks(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="linkos-queue-")
        self.addCleanup(self.temporary.cleanup)
        self.project = Path(self.temporary.name) / "repo"
        self.project.mkdir()
        self.git("init", "--quiet")
        self.git("-c", "user.name=Queue Check", "-c", "user.email=queue@example.invalid",
                 "commit", "--quiet", "--allow-empty", "-m", "fixture")

    def git(self, *args):
        subprocess.run(["git", "-C", str(self.project), *args],
                       check=True, capture_output=True)

    def call(self, *args, project=None, code=0):
        process = subprocess.run(
            [sys.executable, "-B", str(QUEUE), "--project", str(project or self.project),
             *map(str, args)], capture_output=True, text=True,
        )
        self.assertEqual(process.returncode, code, process.stdout + process.stderr)
        return json.loads(process.stdout if code in (0, 2) else process.stderr)

    def request(self, owner, code=0, project=None):
        return self.call("request", "--owner", owner, "--scope", "isolated check",
                         "--command", "fixture command", code=code, project=project)

    def finish(self, row, result="passed"):
        return self.call("finish", "--ticket", row["ticket"], "--owner", row["owner"],
                         "--result", result, "--note", "fixture stopped",
                         "--confirm-stopped")

    def test_fifo_survives_separate_processes_and_new_arrivals(self):
        first = self.request("first")
        second = self.request("second", code=2)
        third = self.request("third", code=2)
        self.assertEqual((first["position"], second["position"], third["position"]),
                         (1, 2, 3))
        self.finish(first, result="failed")
        fourth = self.request("fourth", code=2)
        self.assertFalse(fourth["ready"])
        self.call("poll", "--ticket", third["ticket"], "--owner", "third", code=2)
        self.assertTrue(self.call("poll", "--ticket", second["ticket"],
                                  "--owner", "second")["ready"])
        self.finish(second)
        self.assertTrue(self.call("poll", "--ticket", third["ticket"],
                                  "--owner", "third")["ready"])

    def test_concurrent_requests_have_one_active_and_unique_tickets(self):
        def submit(index):
            process = subprocess.run(
                [sys.executable, "-B", str(QUEUE), "--project", str(self.project),
                 "request", "--owner", f"worker-{index}", "--scope", "parallel check",
                 "--command", "fixture command"], capture_output=True, text=True,
            )
            self.assertIn(process.returncode, (0, 2), process.stderr)
            return json.loads(process.stdout)
        with ThreadPoolExecutor(max_workers=8) as pool:
            rows = list(pool.map(submit, range(8)))
        self.assertEqual(len({row["ticket"] for row in rows}), 8)
        self.assertEqual(sum(row["ready"] for row in rows), 1)
        active = next(row for row in rows if row["ready"])
        self.assertEqual(active["ticket"], min(row["ticket"] for row in rows))
        self.assertEqual(len(self.call("status")["tickets"]), 8)

    def test_ownership_cancellation_and_release_requirements(self):
        active = self.request("active")
        waiting = self.request("waiting", code=2)
        self.call("finish", "--ticket", active["ticket"], "--owner", "wrong-owner",
                  "--result", "passed", "--note", "stopped", "--confirm-stopped", code=1)
        self.call("finish", "--ticket", active["ticket"], "--owner", "active",
                  "--result", "passed", "--note", "stopped", code=1)
        self.call("cancel", "--ticket", active["ticket"], "--owner", "active",
                  "--note", "do not release running tests", code=1)
        self.call("cancel", "--ticket", waiting["ticket"], "--owner", "waiting",
                  "--note", "scope changed")
        self.assertEqual(len(self.call("status")["tickets"]), 1)
        self.finish(active, result="interrupted")
        self.assertEqual(self.call("status")["tickets"], [])
        self.call("poll", "--ticket", waiting["ticket"], "--owner", "waiting", code=1)

    def test_request_retry_is_idempotent_and_scope_change_rejected(self):
        first = self.request("same-owner")
        self.assertEqual(self.request("same-owner")["ticket"], first["ticket"])
        self.call("request", "--owner", "same-owner", "--scope", "other scope",
                  "--command", "fixture command", code=1)
        self.assertEqual(len(self.call("status")["tickets"]), 1)

    def test_linked_worktrees_share_queue(self):
        other = Path(self.temporary.name) / "other-worktree"
        self.git("worktree", "add", "--quiet", "--detach", str(other), "HEAD")
        first = self.request("primary")
        second = self.request("linked", code=2, project=other)
        self.assertEqual(first["database"], second["database"])
        self.finish(first)
        self.assertTrue(self.call("poll", "--ticket", second["ticket"], "--owner", "linked",
                                  project=other)["ready"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
