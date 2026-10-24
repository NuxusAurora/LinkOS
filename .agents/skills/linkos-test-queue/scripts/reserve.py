"""Persistent, cooperative FIFO test reservations shared by Git worktrees."""

import argparse
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
import re
from datetime import datetime, timezone


SCHEMA_VERSION = 2
GUARDED_SCHEMA_VERSION = 3


def version(connection):
    stored = connection.execute("PRAGMA user_version").fetchone()[0]
    if stored == GUARDED_SCHEMA_VERSION:
        row = connection.execute("SELECT base_schema FROM queue_guard WHERE singleton=1").fetchone()
        if row is None or row[0] not in (1, 2) or not external_blocks(connection):
            raise ValueError("Invalid external guard metadata; do not reset the database.")
        return row[0]
    return stored


def external_blocks(connection):
    exists = connection.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='external_blocks'").fetchone()
    return [dict(row) for row in connection.execute(
        "SELECT * FROM external_blocks WHERE closed_at IS NULL ORDER BY block"
    )] if exists else []


def resources(values):
    result = set()
    for value in values or ["global-exclusive"]:
        if value in ("slot:a", "avd:emulator-5580", "device:emulator-5580", "instance:lane-a"):
            result.update(("slot:a", "avd:emulator-5580", "instance:lane-a"))
        elif value in ("slot:b", "avd:emulator-5582", "device:emulator-5582", "instance:lane-b"):
            result.update(("slot:b", "avd:emulator-5582", "instance:lane-b"))
        elif value in ("global-exclusive", "desktop-ui", "bluetooth-adapter", "build-heavy"):
            result.add(value)
        elif re.fullmatch(r"(device|instance):[a-z0-9][a-z0-9.:-]{0,79}", value):
            result.add(value)
        else:
            raise ValueError("Unknown resource; use slot:a/slot:b, desktop-ui, bluetooth-adapter, build-heavy or device/instance:<id>.")
    return sorted(result)


def conflicts(left, right):
    return "global-exclusive" in left or "global-exclusive" in right or bool(set(left) & set(right))


def blockers(connection, ticket):
    row = connection.execute("SELECT resources FROM tickets WHERE ticket=?", (ticket,)).fetchone()
    wanted = json.loads(row["resources"])
    active = connection.execute("SELECT ticket, resources FROM tickets WHERE state='active' AND ticket!=?", (ticket,)).fetchall()
    earlier = connection.execute("SELECT ticket, resources FROM tickets WHERE state='waiting' AND ticket<?", (ticket,)).fetchall()
    blocked = [{"ticket": other["ticket"], "resources": json.loads(other["resources"])}
               for other in [*active, *earlier] if conflicts(wanted, json.loads(other["resources"]))]
    if len(active) >= 2:
        blocked.append({"capacity": 2, "tickets": [other["ticket"] for other in active]})
    return blocked


def git(project, *arguments):
    result = subprocess.run(
        ["git", "-C", str(project), *arguments],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if result.returncode:
        raise ValueError("Cannot resolve Git repository; check --project.")
    return result.stdout.strip()


def database_path(project):
    common = Path(git(project, "rev-parse", "--git-common-dir"))
    if not common.is_absolute():
        common = project / common
    return common.resolve() / "linkos-test-queue" / "queue.sqlite3"


def connect(path):
    path.parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(path, timeout=10, isolation_level=None)
    connection.row_factory = sqlite3.Row
    try:
        connection.execute("BEGIN IMMEDIATE")
        stored = connection.execute("PRAGMA user_version").fetchone()[0]
        if stored not in (0, 1, SCHEMA_VERSION, GUARDED_SCHEMA_VERSION):
            raise ValueError("Unsupported queue schema; do not delete the database.")
        effective = version(connection)
        if stored != GUARDED_SCHEMA_VERSION and external_blocks(connection):
            raise ValueError("External guard lost its schema sentinel; do not reset the database.")
        connection.execute("""
            CREATE TABLE IF NOT EXISTS tickets (
                ticket INTEGER PRIMARY KEY AUTOINCREMENT,
                owner TEXT NOT NULL,
                scope TEXT NOT NULL,
                command TEXT NOT NULL,
                worktree TEXT NOT NULL,
                revision TEXT NOT NULL,
                submitted_at TEXT NOT NULL,
                started_at TEXT,
                ended_at TEXT,
                state TEXT NOT NULL CHECK (state IN
                    ('waiting', 'active', 'finished', 'cancelled')),
                result TEXT,
                note TEXT
            )
        """)
        if effective != 2:
            connection.execute("""
            CREATE UNIQUE INDEX IF NOT EXISTS one_active
            ON tickets(state) WHERE state = 'active'
            """)
        connection.execute("""
            CREATE UNIQUE INDEX IF NOT EXISTS one_open_per_owner
            ON tickets(owner) WHERE state IN ('waiting', 'active')
        """)
        if stored == 0:
            connection.execute("PRAGMA user_version = 1")
        connection.execute("COMMIT")
        return connection
    except BaseException:
        connection.close()
        raise


def now():
    return datetime.now(timezone.utc).isoformat()


def owned_ticket(connection, ticket, owner):
    row = connection.execute(
        "SELECT * FROM tickets WHERE ticket = ?", (ticket,),
    ).fetchone()
    if row is None or row["owner"] != owner:
        raise ValueError("Ticket does not exist or owner does not match.")
    return row


def check_worktree(row, project, args):
    original = Path(row["worktree"]).resolve()
    recovery = getattr(args, "recover_from", None)
    if recovery is not None:
        if recovery.resolve() != original or not args.confirm_stopped:
            raise ValueError("Recovery requires the original --recover-from path and --confirm-stopped.")
        return f"{args.note}; recovered-from={original}; recovered-by-worktree={project}"
    if original != project:
        raise ValueError("Worktree does not match reservation; close-only recovery requires --recover-from.")
    return getattr(args, "note", None)


def grant_if_first(connection, ticket):
    if external_blocks(connection):
        return
    if version(connection) == 2:
        if not blockers(connection, ticket):
            connection.execute("UPDATE tickets SET state='active', started_at=? WHERE ticket=? AND state='waiting'", (now(), ticket))
        return
    first = connection.execute("""
        SELECT ticket FROM tickets
        WHERE state IN ('waiting', 'active') ORDER BY ticket LIMIT 1
    """).fetchone()
    if first is not None and first["ticket"] == ticket:
        connection.execute("""
            UPDATE tickets SET state = 'active', started_at = ?
            WHERE ticket = ? AND state = 'waiting'
        """, (now(), ticket))


def ticket_snapshot(connection, ticket):
    row = dict(connection.execute(
        "SELECT * FROM tickets WHERE ticket = ?", (ticket,),
    ).fetchone())
    guards = external_blocks(connection)
    row["ready"] = row["state"] == "active" and not guards
    row["resources"] = json.loads(row.get("resources", '["global-exclusive"]'))
    row["blocked_by"] = blockers(connection, ticket) if version(connection) == 2 and row["state"] == "waiting" else []
    if row["state"] in ("waiting", "active"):
        row["blocked_by"].extend({"external_block": guard["block"], "owner": guard["owner"]} for guard in guards)
    row["position"] = None
    if row["state"] in ("active", "waiting"):
        ahead = connection.execute("""
            SELECT COUNT(*) FROM tickets
            WHERE state IN ('waiting', 'active') AND ticket < ?
        """, (ticket,)).fetchone()[0]
        row["position"] = ahead + 1
    return row


def operate(connection, args, project):
    # One transaction owns allocation, ordering and all state transitions.
    connection.execute("BEGIN IMMEDIATE")
    try:
        if args.action == "block-external":
            base_schema = version(connection)
            connection.execute("CREATE TABLE IF NOT EXISTS queue_guard (singleton INTEGER PRIMARY KEY CHECK(singleton=1), base_schema INTEGER NOT NULL CHECK(base_schema IN (1,2)))")
            connection.execute("""CREATE TABLE IF NOT EXISTS external_blocks (
                block INTEGER PRIMARY KEY AUTOINCREMENT, owner TEXT NOT NULL, worktree TEXT NOT NULL,
                opened_at TEXT NOT NULL, note TEXT NOT NULL, closed_at TEXT, close_note TEXT)""")
            connection.execute("CREATE UNIQUE INDEX IF NOT EXISTS one_external_block_per_owner ON external_blocks(owner) WHERE closed_at IS NULL")
            # Also reject an old reader that connected just before the guard committed.
            connection.execute("""CREATE TRIGGER IF NOT EXISTS no_grant_during_external_block
                BEFORE UPDATE OF state ON tickets WHEN NEW.state='active'
                AND EXISTS(SELECT 1 FROM external_blocks WHERE closed_at IS NULL)
                BEGIN SELECT RAISE(ABORT, 'External occupation blocks new grants'); END""")
            connection.execute("""CREATE TRIGGER IF NOT EXISTS no_active_insert_during_external_block
                BEFORE INSERT ON tickets WHEN NEW.state='active'
                AND EXISTS(SELECT 1 FROM external_blocks WHERE closed_at IS NULL)
                BEGIN SELECT RAISE(ABORT, 'External occupation blocks new grants'); END""")
            row = connection.execute("SELECT * FROM external_blocks WHERE owner=? AND closed_at IS NULL", (args.owner,)).fetchone()
            if row is not None:
                check_worktree(row, project, args)
                if row["note"] != args.note:
                    raise ValueError("Owner already has a different external block; use a unique owner per observed occupation.")
                block = row["block"]
            else:
                block = connection.execute("INSERT INTO external_blocks(owner,worktree,opened_at,note) VALUES (?,?,?,?)",
                                           (args.owner, str(project), now(), args.note)).lastrowid
            connection.execute("INSERT OR REPLACE INTO queue_guard VALUES (1,?)", (base_schema,))
            # Older readers reject 3 rather than granting over a guard they cannot see.
            connection.execute("PRAGMA user_version = 3")
            output, code = dict(connection.execute("SELECT * FROM external_blocks WHERE block=?", (block,)).fetchone()), 0
        elif args.action == "unblock-external":
            base_schema = version(connection)
            if not external_blocks(connection):
                raise ValueError("No open external blocks.")
            row = connection.execute("SELECT * FROM external_blocks WHERE block=?", (args.block,)).fetchone()
            if row is None or row["owner"] != args.owner or row["closed_at"] is not None:
                raise ValueError("External block does not exist, is closed, or owner does not match.")
            note = check_worktree(row, project, args)
            if not args.confirm_stopped:
                raise ValueError("Verify the external process/resources stopped, then pass --confirm-stopped.")
            connection.execute("UPDATE external_blocks SET closed_at=?,close_note=? WHERE block=?", (now(), note, args.block))
            if not external_blocks(connection):
                connection.execute(f"PRAGMA user_version = {base_schema}")
                connection.execute("DELETE FROM queue_guard")
            output, code = dict(connection.execute("SELECT * FROM external_blocks WHERE block=?", (args.block,)).fetchone()), 0
        elif args.action == "migrate":
            if external_blocks(connection):
                raise ValueError("External blocks must be closed before migration.")
            if not args.confirm_idle:
                raise ValueError("Verify external resources idle, then pass --confirm-idle.")
            if connection.execute("SELECT 1 FROM tickets WHERE state IN ('waiting','active')").fetchone():
                raise ValueError("Open tickets must finish/cancel before migration.")
            if version(connection) != 1:
                raise ValueError("Queue is already v2; no migration required.")
            backup = database_path(project).with_name("queue-v1-" + datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%f") + ".sqlite3")
            with backup.open("xb") as output_file:
                output_file.write(connection.serialize())
            connection.execute("""ALTER TABLE tickets ADD COLUMN resources TEXT NOT NULL DEFAULT '["global-exclusive"]'""")
            connection.execute("DROP INDEX one_active")
            connection.execute("PRAGMA user_version = 2")
            output, code = {"schema_version": 2, "backup": str(backup)}, 0
        elif args.action == "status":
            rows = connection.execute("""
                SELECT * FROM tickets WHERE state IN ('waiting', 'active')
                ORDER BY ticket
            """).fetchall()
            output = {"schema_version": version(connection), "capacity": 2 if version(connection)==2 else 1, "tickets": [ticket_snapshot(connection, row["ticket"])
                                  for row in rows], "storage_schema_version": connection.execute("PRAGMA user_version").fetchone()[0],
                      "external_blocks": external_blocks(connection)}
            code = 0
        elif args.action == "request":
            requested = resources(args.resource)
            if args.scope.startswith("main 合入") and requested != ["global-exclusive"]:
                raise ValueError("Main integration requires global-exclusive resources.")
            if version(connection) == 1 and requested != ["global-exclusive"]:
                raise ValueError("Resource concurrency requires explicit idle migration; current queue remains v1.")
            row = connection.execute("""
                SELECT * FROM tickets
                WHERE owner = ? AND state IN ('waiting', 'active')
            """, (args.owner,)).fetchone()
            if row is not None:
                if (row["scope"] != args.scope or row["command"] != args.command
                        or Path(row["worktree"]).resolve() != project
                        or (version(connection)==2 and json.loads(row["resources"]) != requested)):
                    raise ValueError("Owner already has a different open request.")
                ticket = row["ticket"]
            else:
                revision = git(project, "rev-parse", "--verify", "HEAD")
                ticket = connection.execute("""
                    INSERT INTO tickets
                    (owner, scope, command, worktree, revision, submitted_at, state)
                    VALUES (?, ?, ?, ?, ?, ?, 'waiting')
                """, (args.owner, args.scope, args.command, str(project),
                      revision, now())).lastrowid
                if version(connection)==2:
                    connection.execute("UPDATE tickets SET resources=? WHERE ticket=?", (json.dumps(requested), ticket))
            grant_if_first(connection, ticket)
            output = ticket_snapshot(connection, ticket)
            code = 0 if output["ready"] else 2
        else:
            row = owned_ticket(connection, args.ticket, args.owner)
            note = check_worktree(row, project, args)
            if args.action == "poll":
                if row["state"] not in ("waiting", "active"):
                    raise ValueError("Ticket is already closed; submit a new request.")
                grant_if_first(connection, args.ticket)
            elif args.action == "cancel":
                if row["state"] != "waiting":
                    raise ValueError("Only waiting tickets can be cancelled; active tests must finish.")
                connection.execute("""
                    UPDATE tickets SET state = 'cancelled', ended_at = ?, note = ?
                    WHERE ticket = ?
                """, (now(), note, args.ticket))
            elif args.action == "finish":
                if row["state"] != "active":
                    raise ValueError("Only an active ticket can finish.")
                if not args.confirm_stopped:
                    raise ValueError("Verify all test processes stopped, then pass --confirm-stopped.")
                connection.execute("""
                    UPDATE tickets SET state = 'finished', ended_at = ?, result = ?, note = ?
                    WHERE ticket = ?
                """, (now(), args.result, note, args.ticket))
            output = ticket_snapshot(connection, args.ticket)
            code = 2 if args.action == "poll" and not output["ready"] else 0
        connection.execute("COMMIT")
        return output, code
    except BaseException:
        connection.execute("ROLLBACK")
        raise


def nonempty(value):
    if not value.strip():
        raise argparse.ArgumentTypeError("Value must not be blank.")
    return value


def parser():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--project", type=Path, default=Path.cwd())
    actions = cli.add_subparsers(dest="action", required=True)
    actions.add_parser("status")
    migration = actions.add_parser("migrate")
    migration.add_argument("--confirm-idle", action="store_true")
    request = actions.add_parser("request")
    request.add_argument("--owner", required=True, type=nonempty)
    request.add_argument("--scope", required=True, type=nonempty)
    request.add_argument("--command", required=True, type=nonempty)
    request.add_argument("--resource", action="append", help="Repeat for all required resources; omission remains globally exclusive.")
    block = actions.add_parser("block-external", help="Pause all new work for an observed unregistered occupation; does not claim a test ticket.")
    block.add_argument("--owner", required=True, type=nonempty)
    block.add_argument("--note", required=True, type=nonempty)
    unblock = actions.add_parser("unblock-external")
    unblock.add_argument("--block", required=True, type=int)
    unblock.add_argument("--owner", required=True, type=nonempty)
    unblock.add_argument("--note", required=True, type=nonempty)
    unblock.add_argument("--confirm-stopped", action="store_true")
    unblock.add_argument("--recover-from", type=Path)
    for action in ("poll", "cancel", "finish"):
        command = actions.add_parser(action)
        command.add_argument("--ticket", required=True, type=int)
        command.add_argument("--owner", required=True, type=nonempty)
        if action in ("cancel", "finish"):
            command.add_argument("--note", required=True, type=nonempty)
            command.add_argument("--recover-from", type=Path, help="Original worktree path; audited close-only recovery, never grants a ticket.")
            command.add_argument("--confirm-stopped", action="store_true")
        if action == "finish":
            command.add_argument("--result", required=True,
                                 choices=("passed", "failed", "interrupted", "not-run"))
    return cli


def main():
    args = parser().parse_args()
    connection = None
    try:
        root = Path(git(args.project.resolve(), "rev-parse", "--show-toplevel")).resolve()
        path = database_path(root)
        connection = connect(path)
        output, code = operate(connection, args, root)
        output["database"] = str(path)
        print(json.dumps(output, ensure_ascii=True))
        return code
    except (ValueError, sqlite3.Error, OSError) as error:
        print(json.dumps({"error": str(error)}, ensure_ascii=True), file=sys.stderr)
        return 1
    finally:
        if connection is not None:
            connection.close()


if __name__ == "__main__":
    sys.exit(main())
