"""Controls for the disposable Android emulator. Never print XML or entered text."""
from pathlib import Path
import re
import runpy
import time
import xml.etree.ElementTree as ET

_live = runpy.run_path(str(Path(__file__).with_name("live-check.py")))
adb, launch = _live["adb"], _live["launch"]
EDIT_TEXT = "android.widget.EditText"


def screen():
    # UI Automator can return a null root during a process or Activity transition.
    # Only repeat the observation. Never replay a tap or reuse an earlier dump.
    for attempt in range(4):
        try:
            nodes = _snapshot()
        except ET.ParseError:
            nodes = []
        if nodes:
            return nodes
        if attempt < 3:
            time.sleep(0.4)
    raise RuntimeError("No fresh Weather accessibility tree after four attempts")


def _snapshot():
    path = "/sdcard/weather.xml"
    adb("shell", "rm", "-f", path)
    try:
        adb("shell", "uiautomator", "dump", path)
        root = ET.fromstring(adb("exec-out", "cat", path))
        return [node for node in root.iter("node") if node.get("package") == "weather.canada"]
    finally:
        adb("shell", "rm", "-f", path)


def bounds(node):
    x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", node.get("bounds", "")))
    if x2 <= x1 or y2 <= y1:
        raise RuntimeError("Picker control has no visible bounds")
    return x1, y1, x2, y2


def swipe(up=True, page=None):
    page = screen() if page is None else page
    # Use the actual scrolling viewport, which can be smaller with the keyboard open.
    frames = [bounds(node) for node in page if node.get("scrollable") == "true"]
    if not frames:
        raise RuntimeError("No scrollable picker viewport")
    x1, y1, x2, y2 = max(frames, key=lambda frame: frame[3] - frame[1])
    x = str((x1 + x2) // 2)
    top, bottom = str(y1 + (y2 - y1) // 4), str(y2 - (y2 - y1) // 5)
    start, end = (bottom, top) if up else (top, bottom)
    adb("shell", "input", "swipe", x, start, x, end, "480")
    time.sleep(0.4)


def find(label, scroll=False):
    for _ in range(12 if scroll else 5):
        page = screen()
        matches = [node for node in page if label and label in
                   (node.get("text"), node.get("content-desc"), node.get("class"))]
        if len(matches) > 1:
            raise RuntimeError("Ambiguous picker control")
        if matches:
            return matches[0]
        if scroll and any(node.get("scrollable") == "true" for node in page):
            swipe(page=page)
        else:
            time.sleep(0.4)
    raise RuntimeError("Expected picker control did not appear")


def field():
    return find(EDIT_TEXT)


def tap_node(node):
    """Raw touch for tests that deliberately exercise a disabled row."""
    x1, y1, x2, y2 = bounds(node)
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.5)


def tap(label, scroll=False):
    node = find(label, scroll)
    if node.get("enabled") != "true":
        raise RuntimeError("Expected enabled picker control")
    tap_node(node)
