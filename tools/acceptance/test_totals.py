"""Summarize actual Gradle XML. Fail closed on missing suites, skips and failures."""
import sys
from pathlib import Path
from xml.etree import ElementTree


def verify(folder):
    suites = [ElementTree.parse(path).getroot() for path in sorted(folder.glob("TEST-*.xml"))]
    if not suites:
        raise ValueError(f"{folder} has no XML results")
    names = {suite.attrib["name"].split(".")[-1] for suite in suites}
    for name in ("PlaceCatalogueTest", "EcccForecastTest", "EcccWarningsTest", "RefreshTest"):
        if name not in names:
            raise ValueError(f"{folder} lacks {name}")
    total = 0
    for suite in suites:
        count = int(suite.attrib["tests"])
        if count < 1 or count != len(suite.findall("testcase")):
            raise ValueError(f"Incomplete result for {suite.attrib['name']}")
        if any(int(suite.attrib[key]) for key in ("skipped", "failures", "errors")):
            raise ValueError(f"Unsuccessful or skipped tests in {suite.attrib['name']}")
        total += count
    return total


if __name__ == "__main__":
    root = Path("shared/build/test-results")
    for task in sys.argv[1:]:
        count = verify(root / task)
        print(f"{task} · {count}/{count} passed · 0 skipped")
