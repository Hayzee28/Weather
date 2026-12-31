"""A missing UI Automator root during activity startup must never pass a picker check."""
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

with patch.object(sys, "path", [str(Path(__file__).resolve().parents[2] / "androidApp"), *sys.path]):
    import picker_ui as ui


def dump(xml):
    return [None, None, xml, None]


class PickerSnapshot(unittest.TestCase):
    def test_retries_only_observation_until_a_fresh_weather_page_arrives(self):
        replies = (dump("cat: no such file") + dump("<broken") +
                   dump('<root><node package="keyboard"/></root>') +
                   dump('<root><node package="weather.canada" text="Français"/></root>'))
        with patch.object(ui, "adb", side_effect=replies) as adb, patch.object(ui.time, "sleep"):
            page = ui.screen()
        self.assertEqual([node.get("text") for node in page], ["Français"])
        self.assertEqual(adb.call_count, 16)
        for start in range(0, 16, 4):
            self.assertEqual([c.args[1] for c in adb.call_args_list[start:start+4]],
                             ["rm", "uiautomator", "cat", "rm"])

    def test_persistent_missing_root_fails_without_a_phantom_tap(self):
        with patch.object(ui, "adb", side_effect=dump("") * 4), patch.object(ui.time, "sleep"):
            with self.assertRaisesRegex(RuntimeError, "No fresh Weather"):
                ui.tap("Français")
