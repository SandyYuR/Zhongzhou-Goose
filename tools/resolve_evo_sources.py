#!/usr/bin/env python3
"""Resolve the three EVO main branches into one reproducible Android build input."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import time


REPOSITORIES = {
    "": "amzxyz/librime-evo",
    "lua_": "amzxyz/librime-evo-lua",
    "octagram_": "amzxyz/librime-evo-octagram",
}
REF = "refs/heads/main"


def resolve(repository):
    command = ["git", "ls-remote", "--exit-code", f"https://github.com/{repository}.git", REF]
    for attempt in range(3):
        try:
            listing = subprocess.check_output(command, text=True, timeout=45)
            break
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)
    match = re.fullmatch(r"([0-9a-f]{40})\t" + re.escape(REF) + r"\n?", listing)
    if not match:
        raise ValueError(f"Expected one full {REF} commit for {repository}")
    return match[1]


def snapshot():
    lock = {}
    for prefix, repository in REPOSITORIES.items():
        lock[prefix + "repository"] = repository
        lock[prefix + "commit"] = resolve(repository)
    return lock


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--github", action="store_true", help="Export the snapshot to subsequent jobs")
    args = parser.parse_args()
    lock = snapshot()
    payload = json.dumps(lock, separators=(",", ":"))
    print(payload)
    if args.github:
        with Path(os.environ["GITHUB_OUTPUT"]).open("a", encoding="utf-8") as output:
            print(f"snapshot={payload}", file=output)
        with Path(os.environ["GITHUB_STEP_SUMMARY"]).open("a", encoding="utf-8") as summary:
            print("### EVO source snapshot\n", file=summary)
            for prefix, repository in REPOSITORIES.items():
                commit = lock[prefix + "commit"]
                print(f"- [{repository}@{commit[:9]}](https://github.com/{repository}/commit/{commit})", file=summary)


if __name__ == "__main__":
    main()
