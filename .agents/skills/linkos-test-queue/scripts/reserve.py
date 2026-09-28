"""Persistent, cooperative FIFO test reservations shared by Git worktrees."""

import argparse
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
from datetime import datetime, timezone


SCHEMA_VERSION = 1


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
        version = connection.execute("PRAGMA user_version").fetchone()[0]
        if version not in (0, SCHEMA_VERSION):
            raise ValueError("Unsupported queue schema; do not delete the database.")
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
        connection.execute("""
            CREATE UNIQUE INDEX IF NOT EXISTS one_active
            ON tickets(state) WHERE state = 'active'
        """)
        connection.execute("""
            CREATE UNIQUE INDEX IF NOT EXISTS one_open_per_owner
            ON tickets(owner) WHERE state IN ('waiting', 'active')
        """)
        connection.execute(f"PRAGMA user_version = {SCHEMA_VERSION}")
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


def grant_if_first(connection, ticket):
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
    row["ready"] = row["state"] == "active"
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
        if args.action == "status":
            rows = connection.execute("""
                SELECT * FROM tickets WHERE state IN ('waiting', 'active')
                ORDER BY ticket
            """).fetchall()
            output = {"tickets": [ticket_snapshot(connection, row["ticket"])
                                  for row in rows]}
            code = 0
        elif args.action == "request":
            row = connection.execute("""
                SELECT * FROM tickets
                WHERE owner = ? AND state IN ('waiting', 'active')
            """, (args.owner,)).fetchone()
            if row is not None:
                if (row["scope"] != args.scope or row["command"] != args.command
                        or row["worktree"] != str(project)):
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
            grant_if_first(connection, ticket)
            output = ticket_snapshot(connection, ticket)
            code = 0 if output["ready"] else 2
        else:
            row = owned_ticket(connection, args.ticket, args.owner)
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
                """, (now(), args.note, args.ticket))
            elif args.action == "finish":
                if row["state"] != "active":
                    raise ValueError("Only an active ticket can finish.")
                if not args.confirm_stopped:
                    raise ValueError("Verify all test processes stopped, then pass --confirm-stopped.")
                connection.execute("""
                    UPDATE tickets SET state = 'finished', ended_at = ?, result = ?, note = ?
                    WHERE ticket = ?
                """, (now(), args.result, args.note, args.ticket))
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
    request = actions.add_parser("request")
    request.add_argument("--owner", required=True, type=nonempty)
    request.add_argument("--scope", required=True, type=nonempty)
    request.add_argument("--command", required=True, type=nonempty)
    for action in ("poll", "cancel", "finish"):
        command = actions.add_parser(action)
        command.add_argument("--ticket", required=True, type=int)
        command.add_argument("--owner", required=True, type=nonempty)
        if action in ("cancel", "finish"):
            command.add_argument("--note", required=True, type=nonempty)
        if action == "finish":
            command.add_argument("--result", required=True,
                                 choices=("passed", "failed", "interrupted", "not-run"))
            command.add_argument("--confirm-stopped", action="store_true")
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
