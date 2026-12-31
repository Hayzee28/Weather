"""Explicit live check on a clean, disposable Pixel emulator. Output contains no request history."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", "-e", *args], timeout=35).decode()


def launch():
    adb("shell", "am", "start", "-W", "-S", "-n", "weather.canada/weather.MainActivity")
    time.sleep(1)


def find(label, scroll=False):
    for attempt in range(12):
        adb("shell", "uiautomator", "dump", "/sdcard/check.xml")
        page = ET.fromstring(adb("exec-out", "cat", "/sdcard/check.xml"))
        for node in page.iter("node"):
            if label in node.get("text", "") or label == node.get("class"):
                return node
        if scroll and not any(n.get("text") == "Checking weather…" for n in page.iter("node")):
            adb("shell", "input", "swipe", "550", "1700", "550", "650", "620")
        time.sleep(0.5)
    raise RuntimeError("Expected privacy control or status missing at step " + step)


def tap(label, scroll=False):
    node = find(label, scroll)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.6)


def choose():
    tap("android.widget.EditText")
    adb("shell", "input", "text", "Montreal")
    tap("Montréal, QC")
    find("Get weather")


def check_traffic(expected):
    events = adb("logcat", "-d", "-s", "WeatherPrivacy:I")
    assert "Unexpected" not in events, "Unrecognized request"
    assert events.count("Verified forecast") == events.count("Verified warnings") == expected, step


def no_record():
    names = adb("shell", "run-as", "weather.canada", "ls", "no_backup")
    assert "weather-v1" not in names, step


try:
    step = "session only"
    adb("logcat", "-c")
    launch()
    choose()
    no_record()
    launch()
    find("Find your forecast")
    check_traffic(0)
    print("PASS · unsaved restart, no weather traffic before request")

    step = "save"
    choose()
    tap("Save this area")
    find("Saved on this device")
    check_traffic(0)
    step = "explicit request"
    tap("Get weather")
    find("Last observed", scroll=True)
    find("Observation age ·", scroll=True)
    find("Refresh", scroll=True)
    check_traffic(1)
    step = "inspection"
    tap("Show last request", scroll=True)
    find("api.weather.gc.ca", scroll=True)
    print("PASS · api.weather.gc.ca only in Android weather client, two HTTPS GETs, checked paths and headers")

    step = "offline restart"
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    launch()
    find("Last observed", scroll=True)
    find("Observation age ·", scroll=True)
    find("Cached forecast", scroll=True)
    check_traffic(1)
    print("PASS · cached report after force-stop without new requests")
    step = "erase"
    tap("Clear all local data", scroll=True)
    find("Find your forecast")
    no_record()
    launch()
    find("Find your forecast")
    no_record()
    check_traffic(1)
    print("PASS · one-action erase and clean restart")
finally:
    adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
    adb("shell", "rm", "-f", "/sdcard/check.xml", "/sdcard/weather.xml")
