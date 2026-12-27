"""Drive the live script with offline screen transitions and no adb process."""
from datetime import datetime
from pathlib import Path
import runpy
import unittest
from unittest.mock import Mock, patch

live = runpy.run_path(str(Path(__file__).resolve().parents[2] / "androidApp/live-check.py"))
verify = live["verify_first_refresh"]


class FirstRefresh(unittest.TestCase):
    def exercise(self, seconds, failed=False, wrong_city=False):
        times = iter(seconds)
        cities = iter([True, not wrong_city])

        def find(label, scroll=False):
            if label == "Montréal, QC":
                if not next(cities):
                    raise RuntimeError("wrong city")
                return label, ""
            return f"Downloaded · 2026-12-27  ·  10:01:{next(times):02} UTC-05:00", ""

        download = Mock(side_effect=RuntimeError("cached failure") if failed else None)
        with patch.dict(verify.__globals__, find=find, top=Mock(), download=download):
            result = verify()
            download.assert_called_once_with("Refresh")
            return result

    def test_no_op_unchanged_or_older_receipt_cannot_pass(self):
        for second in (10, 9):
            with self.assertRaisesRegex(RuntimeError, "no new receipt"):
                self.exercise([10, second])

    def test_failed_refresh_and_wrong_city_cannot_pass(self):
        with self.assertRaisesRegex(RuntimeError, "cached failure"):
            self.exercise([10], failed=True)
        with self.assertRaisesRegex(RuntimeError, "wrong city"):
            self.exercise([10, 11], wrong_city=True)

    def test_new_receipt_in_same_minute_needs_no_observation_change(self):
        self.assertEqual(self.exercise([10, 11]), datetime.fromisoformat("2026-12-27T15:01:11+00:00"))
