"""Drive the live script with offline screen transitions and no adb process."""
from datetime import datetime
from pathlib import Path
import runpy
import unittest
from unittest.mock import Mock, patch

scripts = Path(__file__).resolve().parents[2] / "androidApp"
live = runpy.run_path(str(scripts / "live-check.py"))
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
            if label == "Downloaded ·":
                return f"Downloaded · 2026-12-27  ·  10:01:{next(times):02} UTC-05:00", ""
            return {
                "Data source": "Data source  ·  Environment and Climate Change Canada",
                "Issued": "Issued  2026-12-27  ·  07:30:00 UTC-05:00",
                "Last attempt ·": "Last attempt · 2026-12-27  ·  10:01:08 UTC-05:00",
                "https://eccc-msc.github.io/": "https://eccc-msc.github.io/open-data/en/licence/",
            }.get(label, label), ""

        download = Mock(side_effect=RuntimeError("cached failure") if failed else None)
        with patch.dict(verify.__globals__, find=find, tap=Mock(), top=Mock(), download=download):
            issued, result = verify()
            self.assertEqual(issued, datetime.fromisoformat("2026-12-27T12:30:00+00:00"))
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
        idle = [("Retry weather", "", "")]
        ready = [("Last observed  2026-12-27  ·  10:00 UTC-05:00", "", ""), ("Refresh", "", "")]
        tap = Mock()
        with patch.dict(download.__globals__, tap=tap, screen=Mock(side_effect=[idle, ready]), time=Mock()):
            download("Refresh")
        self.assertEqual([call.args[0] for call in tap.call_args_list], ["Refresh", "Retry weather"])
        invalid = idle + [("The reply was incomplete or invalid.", "", "")]
        with patch.dict(download.__globals__, tap=Mock(), screen=lambda: invalid, time=Mock()):
            with self.assertRaisesRegex(RuntimeError, "rejected"):
                download("Refresh")

    def test_warning_summaries_can_push_reading_offscreen_but_not_hide_missing_data(self):
        download = live["download"]
        for present in (True, False):
            pages = [["Français", "Refresh"], ["Official alerts"], ["Last observed  10:00"] if present else []]
            index = 0

            def swipe(*args):
                nonlocal index
                direction = 1 if int(args[4]) > int(args[6]) else -1
                index = min(len(pages) - 1, max(0, index + direction))

            with patch.dict(download.__globals__, tap=Mock(), adb=swipe, time=Mock(),
                            screen=lambda: [(value, "", "") for value in pages[index]]):
                if present:
                    download("Get weather")
                    self.assertEqual(index, 0)
                else:
                    with self.assertRaisesRegex(RuntimeError, "Last observed"):
                        download("Get weather")


class ForecastDetails(unittest.TestCase):
    def test_privacy_waits_for_an_exact_settled_action_without_retrying(self):
        find = live["find"]
        for action in ("Refresh", "Retry weather"):
            with self.subTest(action=action):
                pending = [("Checking alerts…", "", ""), (f"{action} later", "", "")]
                pages = Mock(side_effect=[pending, [(action, "", "button")]])
                adb = Mock()
                with patch.dict(find.__globals__, screen=pages, adb=adb, time=Mock()):
                    self.assertEqual(find(("Refresh", "Retry weather")), (action, "button"))
                self.assertEqual(pages.call_count, 2)
                adb.assert_not_called()

    def test_rotation_can_return_to_the_header_in_french(self):
        top = live["top"]
        pages = Mock(side_effect=[[("Touchez English pour revenir.", "", "")], [("English", "", "")]])
        adb = Mock()
        with patch.dict(top.__globals__, screen=pages, adb=adb, time=Mock()):
            top()
        self.assertEqual(pages.call_count, 2)
        self.assertEqual(adb.call_args.args[2], "swipe")

    def exercise(self, *, cached=False, replace=None):
        details = live["local_details"]
        credit = "Data source  ·  Environment and Climate Change Canada"
        address = "https://eccc-msc.github.io/open-data/en/licence/"
        times = ["Issued  2026-12-27  ·  06:00:01 UTC-05:00", "Downloaded · 2026-12-27  ·  10:01:10 UTC-05:00"]
        if not cached:
            times.append("Last attempt · 2026-12-27  ·  10:01:09 UTC-05:00")
        pages = [[credit], ["Forecast details and licence"]]
        index = 0
        taps = []

        def screen():
            return [((replace or {}).get(value, value), "", "[100,100][200,200]") for value in pages[index]]

        def adb(*args):
            nonlocal index
            if args[2] == "swipe":
                direction = 1 if int(args[4]) > int(args[6]) else -1
                index = min(len(pages) - 1, max(0, index + direction))
            else:
                self.assertEqual(args[2], "tap")
                taps.append(pages[index][0])
                if taps[-1] == "Forecast details and licence":
                    pages[1:] = [["Hide forecast details"], times, [address], ["ECCC data licence"]]
                else:
                    self.assertEqual(taps[-1], "Hide forecast details")
                    pages[1:] = [["Forecast details and licence"]]

        with patch.dict(details.__globals__, screen=screen, adb=adb, time=Mock()):
            result = details(cached=cached)
        self.assertEqual(taps, ["Forecast details and licence", "Hide forecast details"])
        return result

    def test_live_and_offline_use_local_disclosure_without_tapping_external_licence(self):
        expected = (datetime.fromisoformat("2026-12-27T11:00:01+00:00"),
                    datetime.fromisoformat("2026-12-27T15:01:10+00:00"))
        self.assertEqual(self.exercise(), expected)
        self.assertEqual(self.exercise(cached=True), expected)

    def test_wrong_credit_address_and_imprecise_receipt_fail(self):
        for old, new in [
            ("Data source  ·  Environment and Climate Change Canada", "Data source · Other"),
            ("https://eccc-msc.github.io/open-data/en/licence/", "https://eccc-msc.github.io/other"),
            ("Downloaded · 2026-12-27  ·  10:01:10 UTC-05:00", "Downloaded · 2026-12-27  ·  10:01 UTC-05:00"),
            ("Last attempt · 2026-12-27  ·  10:01:09 UTC-05:00", "Last attempt · 2026-12-27  ·  10:01:30 UTC-05:00"),
        ]:
            with self.subTest(old=old), self.assertRaises(RuntimeError):
                self.exercise(replace={old: new})

    def test_privacy_script_fails_on_extra_request_from_either_disclosure(self):
        run = runpy.run_path
        for offline in (False, True):
            events = []

            def adb(*args):
                return "\n".join(events) if args[0] == "logcat" else ""

            def tap(label, **kwargs):
                if label == "Get weather":
                    events.extend(["Verified forecast", "Verified warnings"])

            def disclose(cached):
                if cached == offline:
                    events.append("Verified forecast")

            ui = dict(adb=adb, tap=tap, find=Mock(), choose=Mock(), launch=Mock(), local_details=disclose)
            step = "offline restart" if offline else "live forecast details"
            with patch("runpy.run_path", return_value=ui), patch("builtins.print"):
                with self.assertRaisesRegex(AssertionError, step):
                    run(str(scripts / "privacy-check.py"))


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
