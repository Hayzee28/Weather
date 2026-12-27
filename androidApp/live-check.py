"""Explicit live smoke test on a disposable Android emulator with the standard debug APK."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", "-e", *args], timeout=25).decode("utf-8")


def find(fragment, attempts=8):
    for _ in range(attempts):
        adb("shell", "uiautomator", "dump", "/sdcard/weather.xml")
        page = ET.fromstring(adb("exec-out", "cat", "/sdcard/weather.xml"))
        for node in page.iter("node"):
            if fragment in node.get("text", "") or fragment == node.get("class"):
                return node
        time.sleep(1)
    raise RuntimeError(f"Screen did not show {fragment!r}")


def tap(label):
    node = find(label)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


tap("android.widget.EditText")
time.sleep(1)
adb("shell", "input", "text", "Montreal")
tap("Montréal, QC")
tap("Get weather")
find("Current conditions", attempts=12)
reading = find("°C").get("text")
assert re.search(r"-?\d+(?:\.\d+)? °C", reading), reading
find("Environment and Climate Change Canada")
find("Observed")
find("Refresh")
print("LIVE PASS · Montréal, QC · temperature, observation time, source and Refresh visible")
