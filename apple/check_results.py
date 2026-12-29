"""Require a fresh successful execution of every Swift test in the selected suite."""
import json
from pathlib import Path
import re
import sys


def inventory(mode, folder=Path(__file__).parent / "UITests"):
    if mode not in {"live", "offline"}:
        raise ValueError("unknown UI test mode")
    tests = set()
    for source in folder.glob("*.swift"):
        if (source.stem == "LiveWeatherTests") != (mode == "live"):
            continue
        names = re.findall(r"^\s*func (test\w+)\s*\(\s*\)", source.read_text(), re.M)
        if not names or len(names) != len(set(names)):
            raise ValueError(f"Missing or duplicate tests in {source.name}")
        tests.update(f"{source.stem}/{method}" for method in names)
    if not tests:
        raise ValueError("No UI tests discovered")
    return tests


def verify(results, expected):
    seen = set()

    def visit(node):
        if node.get("nodeType") == "Test Case":
            test = node.get("nodeIdentifier", "").removesuffix("()")
            if node.get("result") != "Passed" or test in seen or test not in expected:
                raise ValueError(f"Unsuccessful, duplicate or unexpected case {test}")
            seen.add(test)
        for child in node.get("children", []):
            visit(child)

    for root in results["testNodes"]:
        visit(root)
    if expected != seen:
        raise ValueError(f"Missing UI tests {sorted(expected - seen)}")
    return len(seen)


if __name__ == "__main__":
    total = verify(json.loads(Path(sys.argv[1]).read_text()), inventory(sys.argv[2]))
    print(f"{sys.argv[2]} UI tests · {total}/{total} passed, 0 skipped")
