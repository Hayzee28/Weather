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

    def test_explicit_retry_and_invalid_reply(self):
        download = live["download"]
        idle = [("Try again", "", "")]
        ready = [("Last observed  2026-12-27  ·  10:00 UTC-05:00", "", ""), ("Refresh", "", "")]
        tap = Mock()
        with patch.dict(download.__globals__, tap=tap, screen=Mock(side_effect=[idle, ready]), time=Mock()):
            download("Refresh")
        self.assertEqual([call.args[0] for call in tap.call_args_list], ["Refresh", "Try again"])
        invalid = idle + [("The reply was incomplete or invalid.", "", "")]
        with patch.dict(download.__globals__, tap=Mock(), screen=lambda: invalid, time=Mock()):
            with self.assertRaisesRegex(RuntimeError, "rejected"):
                download("Refresh")

    def test_controls_below_alerts_still_require_conditions(self):
        download = live["download"]
        alerts = [("Français", "", ""), ("Official alerts", "", "")]
        controls = [("Refresh", "", "")]
        conditions = [("Last observed  2026-12-27  ·  10:00 UTC-05:00", "", "")]
        for present in (True, False):
            pages = [alerts, conditions if present else alerts, controls]
            position = 0

            def swipe(*args):
                nonlocal position
                direction = 1 if int(args[4]) > int(args[6]) else -1
                position = min(len(pages) - 1, max(0, position + direction))

            with patch.dict(download.__globals__, tap=Mock(), adb=swipe, time=Mock(),
                            screen=lambda: pages[position]):
                if present:
                    download("Get weather")
                    self.assertEqual(pages[position], conditions)
                else:
                    with self.assertRaisesRegex(RuntimeError, "Last observed"):
                        download("Get weather")


class Observation(unittest.TestCase):
    timestamp = datetime.fromisoformat("2026-12-27T15:00:00+00:00")
    stamp = "Last observed  2026-12-27  ·  10:00 UTC-05:00"

    def check(self, elapsed, age, stamp=None):
        now = int(self.timestamp.timestamp()) + elapsed
        live["check_observation"](self.timestamp, stamp or self.stamp, "Observation age · " + age, now, now + 2)

    def test_age_at_midnight_eight_days_later_and_after_clock_correction(self):
        self.check(14 * 3600 + 10, "14 h 0 min")
        self.check(8 * 86400 + 10, "8 d 0 h")
        self.check(-30, "Unknown (future time)")
        self.check(20, "< 1 min")

    def test_minute_boundary_during_ui_dump(self):
        self.check(3599, "59 min")
        self.check(3599, "1 h 0 min")

    def test_recent_receipt_cannot_replace_old_observation_time_or_age(self):
        with self.assertRaisesRegex(AssertionError, "observation age"):
            self.check(4325, "< 1 min")
        with self.assertRaisesRegex(AssertionError, "observation time"):
            self.check(4325, "1 h 12 min", "Last observed  2026-12-27  ·  11:12 UTC-05:00")
