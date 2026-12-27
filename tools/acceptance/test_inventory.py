"""Synthetic Gradle reports, including the original four-suite false pass."""
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from test_totals import TARGETS, inventory, verify


def write(folder, name, count, **fields):
    root = ET.Element("testsuite", name=f"weather.{name}", tests=str(count), skipped="0", failures="0", errors="0")
    root.attrib.update(fields)
    for index in range(count):
        ET.SubElement(root, "testcase", name=f"case{index}")
    path = folder / f"TEST-{name}.xml"
    ET.ElementTree(root).write(path)
    return path


class ReportChecks(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def complete(self, target):
        folder = self.root / target
        folder.mkdir(exist_ok=True)
        for name, count in inventory(target).items():
            write(folder, name, count)
        return folder

    def test_target_specific_inventory(self):
        for target in TARGETS:
            folder = self.complete(target)
            self.assertEqual(verify(folder), sum(inventory(target).values()))
            mobile = folder / "TEST-PrivateWeatherFileTest.xml"
            if target in ("testDebugUnitTest", "iosSimulatorArm64Test"):
                mobile.unlink()
            else:
                write(folder, "PrivateWeatherFileTest", 1)
            with self.assertRaises(ValueError):
                verify(folder)

    def test_original_partial_report(self):
        folder = self.root / "jvmTest"
        folder.mkdir()
        for name in ("PlaceCatalogueTest", "EcccForecastTest", "EcccWarningsTest", "RefreshTest"):
            write(folder, name, 1)
        with self.assertRaises(ValueError):
            verify(folder)

    def test_reject_corruption_duplicates_and_false_counts(self):
        folder = self.complete("jvmTest")
        path = folder / "TEST-CacheTest.xml"
        good = path.read_text()
        for bad in ("<", good.replace("case0", "case1"), good.replace("testcase", "missing"),
                    good.replace("/>", "><skipped/></testcase>", 1),
                    *[good.replace(f'{key}="0"', f'{key}="1"') for key in ("errors", "failures", "skipped")]):
            path.write_text(bad)
            with self.assertRaises(ValueError):
                verify(folder)
        path.write_text(good)
        (folder / "TEST-duplicate.xml").write_text(good)
        with self.assertRaises(ValueError):
            verify(folder)
