"""The capture checker must validate the latest run even when the log is reused."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

CHECKER = Path(__file__).resolve().parents[1] / "tools" / "verify-atlas.py"


class VerifyAtlas(unittest.TestCase):
    def check_log(self, extra):
        save = dict.fromkeys(("map" + area for area in
                             "Abyss City Cliffs Crossroads Mines Deepnest FogCanyon FungalWastes "
                             "Greenpath Outskirts RoyalGardens RestingGrounds Dirtmouth Waterways".split()), False)
        save.update(version="1.3.2.9", profileID=1, mapMines=True)
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp) / "relay.log"
            log.write_text("HK Map relay started\nReceived Dirtmouth map revision 1 (42 bytes)\n"
                           "HK Map relay started\nRegistered area=Crystal_Peak profile=1 epoch=1\n"
                           "Received Crystal_Peak map revision 2 (42 bytes)" + extra)
            return subprocess.run([sys.executable, str(CHECKER), str(log)], text=True,
                                  input=json.dumps({"playerData": save}), capture_output=True)

    def test_old_format_is_ignored_before_restart(self):
        result = self.check_log(" root=0xa0")
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_missing_or_wrong_current_root_still_fails(self):
        for suffix in ("", " root=0x88"):
            result = self.check_log(suffix)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Missing or incorrect image root", result.stderr)

    def test_empty_latest_session_does_not_inherit_captures(self):
        result = self.check_log(" root=0xa0\nHK Map relay started\n")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("No matching profile", result.stderr)
