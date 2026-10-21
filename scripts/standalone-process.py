"""Launch an authorized maintenance command in the normal user's desktop context.

No shell or elevation. Use --wait for an installer/check and write child results to
an explicit file outside redirected AppData; no child stdout handles are inherited.
"""
import argparse
import json
from lib.desktop_runtime import launch


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--wait", action="store_true")
    parser.add_argument("--timeout", type=int, default=60)
    parser.add_argument("--cwd")
    parser.add_argument("argv", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    argv = args.argv[1:] if args.argv[:1] == ["--"] else args.argv
    if not 1 <= args.timeout <= 3600:
        parser.error("timeout must be 1..3600 seconds")
    with launch(argv, args.cwd) as child:
        code = child.wait(args.timeout) if args.wait else None
        print(json.dumps({"pid": child.pid, "exit_code": code}))
        return code or 0


if __name__ == "__main__":
    raise SystemExit(main())
