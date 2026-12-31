"""Synthetic accessibility pages must prove both editing and reading continuity."""
from pathlib import Path
import runpy
import sys
import unittest
from unittest.mock import patch
from xml.etree import ElementTree as ET

android = Path(__file__).resolve().parents[2] / "androidApp"
with patch.object(sys, "path", [str(android), *sys.path]):
    check = runpy.run_path(str(android / "rotation-check.py"))["check_draft"]


def page(text="saint", focused="true", clear="Effacer la recherche"):
    return [
        ET.Element("node", {"class": "android.widget.EditText", "text": text, "focused": focused}),
        ET.Element("node", {"content-desc": clear}),
        ET.Element("node", text="Saint-Basile-le-Grand, QC"),
        ET.Element("node", text="Sainte-Julie, QC"),
    ]


class RotationChecks(unittest.TestCase):
    def test_query_language_and_focus_are_all_required(self):
        check(page(), True)
        for changed in (page(text=""), page(clear="Clear search"), page(focused="false"), []):
            with self.assertRaises(RuntimeError):
                check(changed, True)

    def test_expansion_alone_cannot_establish_nearby_row(self):
        reading = page(focused="false")
        nearby = check(reading, False, {"Saint-Basile-le-Grand, QC"})
        check(reading[:-1], False, nearby)
        with self.assertRaisesRegex(RuntimeError, "position"):
            check(reading[:2] + [ET.Element("node", text="Saint-Constant, QC")], False, nearby)
