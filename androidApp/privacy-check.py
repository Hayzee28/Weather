"""Explicit live check on a clean, disposable Pixel emulator. Output contains no request history."""
from pathlib import Path
import runpy

ui = runpy.run_path(str(Path(__file__).with_name("live-check.py")))
adb, launch, find, tap = (ui[name] for name in ("adb", "launch", "find", "tap"))


def choose():
    ui["choose"]("Montreal", "Montréal, QC")


def check_traffic(expected):
    events = adb("logcat", "-d", "-s", "WeatherPrivacy:I")
    assert "Unexpected" not in events, "Unrecognized request"
    assert events.count("Verified forecast") == events.count("Verified warnings") == expected, step


def inspect_details(cached=False):
    find("Last observed", scroll=True)
    find("Observation age ·", scroll=True)
    if cached:
        find("Cached forecast", scroll=True)
    check_traffic(1)
    timestamps = ui["local_details"](cached=cached)
    check_traffic(1)
    return timestamps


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
    # A warning failure can leave a usable forecast. Never retry in this one-pair replay.
    find(("Refresh", "Retry weather"))
    step = "live forecast details"
    original_times = inspect_details()
    step = "inspection"
    tap("Show last request", scroll=True)
    find("api.weather.gc.ca", scroll=True)
    print("PASS · api.weather.gc.ca only in Android weather client, two HTTPS GETs, checked paths and headers")

    step = "offline restart"
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    launch()
    find("Montréal, QC")
    restored_times = inspect_details(cached=True)
    assert restored_times == original_times, "Cached timestamps changed"
    print("PASS · live and offline forecast details retain timestamps without new requests")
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
    adb("shell", "rm", "-f", "/sdcard/weather.xml")
