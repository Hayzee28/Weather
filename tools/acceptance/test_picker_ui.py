"""Offline guards for the controls used in the picker exercises."""
from pathlib import Path
import sys
import unittest
from unittest.mock import Mock, patch
from xml.etree import ElementTree as ET

with patch.object(sys, "path", [str(Path(__file__).resolve().parents[2] / "androidApp"), *sys.path]):
    import picker_ui as ui


class PickerControls(unittest.TestCase):
    def test_each_dump_is_fresh_and_scoped_to_the_app(self):
        recorded = '<root><node package="keyboard"/><node package="weather.canada"/></root>'
        adb = Mock(side_effect=[None, None, recorded, None, None, None, "", None])
        with patch.object(ui, "adb", adb):
            self.assertEqual([n.get("package") for n in ui._snapshot()], ["weather.canada"])
            with self.assertRaises(ET.ParseError):
                ui._snapshot()
        for start in (0, 4):
            calls = adb.call_args_list
            self.assertEqual(calls[start].args, ("shell", "rm", "-f", "/sdcard/weather.xml"))
            self.assertEqual(calls[start + 1].args[1:3], ("uiautomator", "dump"))
            self.assertEqual(calls[start], calls[start + 3])

    def test_exact_match_avoids_saved_footer_and_rejects_ambiguity(self):
        footer = ET.Element("node", text="Saved on this device · Ottawa, ON · en")
        target = ET.Element("node", text="Ottawa, ON")
        clear = ET.Element("node", {"content-desc": "Clear search"})
        with patch.object(ui, "screen", return_value=[footer, target, clear]):
            self.assertIs(ui.find("Ottawa, ON"), target)
            self.assertIs(ui.find("Clear search"), clear)
        with patch.object(ui, "screen", return_value=[target, target]):
            with self.assertRaisesRegex(RuntimeError, "Ambiguous"):
                ui.find("Ottawa, ON")

    def test_invalid_taps_do_not_send_input(self):
        target = ET.Element("node", text="Ottawa, ON", enabled="false", bounds="[5,1][5,9]")
        with patch.object(ui, "screen", return_value=[target]), patch.object(ui, "adb") as adb:
            with self.assertRaisesRegex(RuntimeError, "enabled"):
                ui.tap("Ottawa, ON")
            with self.assertRaisesRegex(RuntimeError, "bounds"):
                ui.tap_node(target)
            adb.assert_not_called()
