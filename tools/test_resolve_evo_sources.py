import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import resolve_evo_sources as evo


class EvoSourcesTest(unittest.TestCase):
    @patch("resolve_evo_sources.subprocess.check_output")
    def test_one_snapshot_for_three_repositories(self, lookup):
        revisions = [digit * 40 for digit in "123"]
        lookup.side_effect = [f"{sha}\trefs/heads/main\n" for sha in revisions]
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "outputs"
            summary = Path(directory) / "summary"
            with patch.dict(os.environ, GITHUB_OUTPUT=str(output), GITHUB_STEP_SUMMARY=str(summary)), \
                    patch("sys.argv", ["resolve_evo_sources.py", "--github"]):
                evo.main()
            line, = output.read_text().splitlines()
            self.assertTrue(line.startswith("snapshot="))
            lock = json.loads(line.removeprefix("snapshot="))
            self.assertEqual(lookup.call_count, 3)
            for prefix, sha, call in zip(("", "lua_", "octagram_"), revisions, lookup.call_args_list):
                repo = lock[prefix + "repository"]
                self.assertEqual(call.args[0][-2:], [f"https://github.com/{repo}.git", "refs/heads/main"])
                self.assertEqual(lock[prefix + "commit"], sha)
                self.assertIn(f"/{repo}/commit/{sha}", summary.read_text())

    def test_ambiguous_missing_or_unexpected_refs_are_rejected(self):
        sha = "a" * 40
        for listing in ("", f"{sha}\tHEAD\n", f"{sha}\trefs/heads/main\n" * 2,
                        "abc123\trefs/heads/main\n", f"{sha}\trefs/heads/main\nextra"):
            with self.subTest(listing=listing), patch("subprocess.check_output", return_value=listing):
                with self.assertRaises(ValueError):
                    evo.snapshot()

    @patch("resolve_evo_sources.time.sleep")
    @patch("resolve_evo_sources.subprocess.check_output")
    def test_failed_lookup_does_not_emit_partial_snapshot(self, lookup, sleep):
        lookup.side_effect = ["a" * 40 + "\trefs/heads/main\n"] + [subprocess.CalledProcessError(128, "git")] * 3
        with patch("sys.argv", ["resolve_evo_sources.py", "--github"]), patch("builtins.print") as emit:
            with self.assertRaises(subprocess.CalledProcessError):
                evo.main()
            emit.assert_not_called()
            self.assertEqual(sleep.call_count, 2)
