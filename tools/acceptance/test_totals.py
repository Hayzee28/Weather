"""Check Gradle XML against the independent Kotlin test source inventory."""
import re
import sys
from pathlib import Path
from xml.etree import ElementTree

SOURCE = Path(__file__).resolve().parents[2] / "shared/src"
TARGETS = {"jvmTest": ("commonTest",), "jsNodeTest": ("commonTest",),
           "testDebugUnitTest": ("commonTest", "mobileTest"),
           "iosSimulatorArm64Test": ("commonTest", "mobileTest")}


def inventory(target):
    if target not in TARGETS:
        raise ValueError(f"Unknown target {target}")
    expected = {}
    for source_set in TARGETS[target]:
        files = sorted((SOURCE / source_set / "kotlin").rglob("*Test.kt"))
        if not files:
            raise ValueError(f"No test sources in {source_set}")
        for path in files:
            count = len(re.findall(r"^\s*@Test\b", path.read_text(encoding="utf-8"), re.MULTILINE))
            if count == 0 or path.stem in expected:
                raise ValueError(f"Empty or ambiguous test source {path.name}")
            expected[path.stem] = count
    return expected


def verify(folder):
    expected = inventory(folder.name)
    seen = set()
    total = 0
    for path in sorted(folder.glob("TEST-*.xml")):
        try:
            suite = ElementTree.parse(path).getroot()
            name = suite.attrib["name"].split(".")[-1]
            count = int(suite.attrib["tests"])
            bad = any(int(suite.attrib[k]) for k in ("skipped", "failures", "errors"))
            cases = suite.findall("testcase")
            names = {case.attrib["name"] for case in cases}
        except (ElementTree.ParseError, KeyError, ValueError) as error:
            raise ValueError(f"Malformed result {path.name}") from error
        if suite.tag != "testsuite" or name not in expected or name in seen:
            raise ValueError(f"Unexpected or duplicate suite {name} for {folder.name}")
        if count != expected[name] or count != len(cases) or count != len(names) or "" in names:
            raise ValueError(f"Incomplete or duplicate cases in {name}, expected {expected[name]}")
        if bad or any(child.tag in ("failure", "error", "skipped") for child in suite.iter()):
            raise ValueError(f"Unsuccessful or skipped tests in {name}")
        seen.add(name)
        total += count
    missing = expected.keys() - seen
    if missing:
        raise ValueError(f"{folder.name} lacks {sorted(missing)}")
    return total


if __name__ == "__main__":
    root = Path("shared/build/test-results")
    if len(sys.argv) < 2:
        raise SystemExit("Supply at least one target")
    for task in sys.argv[1:]:
        count = verify(root / task)
        print(f"{task} · {count}/{count} passed · 0 skipped")
