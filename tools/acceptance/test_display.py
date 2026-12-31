"""A success banner alone cannot establish display coverage."""
import unittest

from verify_display import EXPECTED, verify


class DisplayChecks(unittest.TestCase):
    def setUp(self):
        self.cases = sorted(EXPECTED)
        self.summary = "DISPLAY PASS 34/34"

    def test_each_device_must_supply_all_layouts(self):
        for prefix in ("", "12-27 17:00:00.123  2345  2345 I WeatherCheck: "):
            self.assertEqual(verify(prefix + line for line in self.cases + [self.summary]), 34)

    def test_banner_cannot_hide_missing_or_duplicated_cases(self):
        for cases in ([], self.cases[1:], self.cases + [self.cases[0]],
                      self.cases[1:] + [self.cases[-1]], self.cases + ["PASS native UNKNOWN"]):
            with self.assertRaisesRegex(ValueError, "Missing"):
                verify(cases + [self.summary])

    def test_report_cases_cannot_substitute_for_resize(self):
        with self.assertRaisesRegex(ValueError, "picker resize"):
            verify([case for case in self.cases if case != "PASS picker resize"] + [self.summary])

    def test_overflow_failure_wins_even_if_followed_by_success(self):
        with self.assertRaisesRegex(ValueError, "overflow"):
            verify(self.cases + ["DISPLAY FAILED 360 RETRY_FR Text overflow", self.summary])

    def test_timeout_and_wrong_total_are_failures(self):
        for tail in ([], ["DISPLAY PASS 15/15"], [self.summary, self.summary]):
            with self.assertRaises(ValueError):
                verify(self.cases + tail)
