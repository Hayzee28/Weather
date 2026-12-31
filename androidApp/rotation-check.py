"""Offline selection and activity recreation on the disposable API 35 emulator."""
import json
from pathlib import Path
import re
import runpy
import time

from types import SimpleNamespace

picker = SimpleNamespace(**runpy.run_path(str(Path(__file__).with_name("picker_ui.py"))))

ui = runpy.run_path(str(Path(__file__).with_name("live-check.py")))
adb, launch, screen, tap, choose = (ui[name] for name in ("adb", "launch", "screen", "tap", "choose"))
PACKAGE = "weather.canada"
RECORD = "no_backup/weather-v1.json"


def pid():
    return adb("shell", "pidof", PACKAGE).strip()


def saved():
    # Check replacement as well as contents, without printing any private data.
    raw = adb("exec-out", "run-as", PACKAGE, "cat", RECORD)
    identity = adb("shell", "run-as", PACKAGE, "stat", "-c", "%i:%Y", RECORD)
    return raw, identity


def rotate(turn):
    adb("shell", "wm", "user-rotation", "lock", str(turn))
    # Verify the display changed, even if the activity ignored configuration changes.
    for _ in range(20):
        display = adb("shell", "dumpsys", "window", "displays")
        size = re.search(r"\bcur=(\d+)x(\d+)", display)
        if size and (int(size[1]) > int(size[2])) == bool(turn):
            time.sleep(0.8)
            return
        time.sleep(0.4)
    raise RuntimeError("Emulator did not reach the requested orientation")


def visible(*expected):
    # A substring match on the saved-area footer could mistake it for the active city.
    for _ in range(8):
        labels = {text for text, _, _ in screen()}
        if labels.issuperset(expected):
            return
        time.sleep(0.5)
    raise RuntimeError("Expected city, language or picker did not survive the transition")


def resize():
    # The disposable Pixel emulator starts at its native portrait resolution.
    original = re.search(r"Physical size: (\d+)x(\d+)", adb("shell", "wm", "size"))
    if not original:
        raise RuntimeError("Cannot establish original display size")
    width, height = map(int, original.groups())
    for size, expected in (("960x1900", "960x1900"), ("reset", f"{width}x{height}")):
        if size == expected == f"{width}x{height}":
            raise RuntimeError("Resize did not change display size")
        adb("shell", "wm", "size", size)
        for _ in range(20):
            if f"cur={expected}" in adb("shell", "dumpsys", "window", "displays"):
                time.sleep(0.8)
                yield
                break
            time.sleep(0.4)
        else:
            raise RuntimeError("Window did not resize")


def check_draft(page, focused, nearby=()):
    fields = [node for node in page if node.get("class") == picker.EDIT_TEXT]
    if len(fields) != 1 or fields[0].get("text") != "saint":
        raise RuntimeError("Missing unfinished query")
    if fields[0].get("focused") != str(focused).lower():
        raise RuntimeError("Picker focus changed")
    if not any(n.get("content-desc") == "Effacer la recherche" for n in page):
        raise RuntimeError("Picker language changed")
    rows = {n.get("text", "") for n in page if n.get("text", "").endswith((", QC", ", NB"))}
    if nearby and not rows.intersection(nearby):
        raise RuntimeError("Lost the expanded results or reading position")
    return rows


def draft_round_trip(original=None):
    process = pid()
    picker.tap("Français")
    picker.tap(picker.EDIT_TEXT)
    adb("shell", "input", "text", "saint")
    check_draft(picker.screen(), True)
    for turn in (1, 0):
        rotate(turn)
        check_draft(picker.screen(), True)
        assert pid() == process

    # Dismiss editing, expand once and read beyond the initial twelve matches.
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    picker.tap("Afficher plus de secteurs", scroll=True)
    later = "Saint-Basile-le-Grand, QC"
    picker.find(later, scroll=True)
    nearby = check_draft(picker.screen(), False, {later})
    for turn in (1, 0):
        rotate(turn)
        check_draft(picker.screen(), False, nearby)
        assert pid() == process
        if original is not None:
            assert saved() == original

    for _ in resize():
        check_draft(picker.screen(), False, nearby)
        assert pid() == process
        if original is not None:
            assert saved() == original

    launch()
    assert pid() != process
    if original is None:
        visible("Find your forecast", "Français")
        assert "weather-v1" not in adb("shell", "run-as", PACKAGE, "ls", "no_backup")
    else:
        visible("Ottawa, ON", "Get weather")
        assert saved() == original
        picker.tap("Change area")
    assert picker.field().get("text") in ("", "City, town or site code")
    print("DRAFT PASS · rotation, resize and cold start checked with query, language, focus and nearby rows")


def exercise():
    rotate(0)
    draft_round_trip()
    choose("Ottawa", "Ottawa, ON")
    tap("Save this area", scroll=True)
    ui["find"]("Saved on this device")
    original = saved()
    area = json.loads(original[0])["area"]
    assert area["selection"]["site"]["code"] == "s0000430" and area.get("latest") is None
    tap("Change area")
    choose("Montreal", "Montréal, QC")
    tap("Français")
    visible("Montréal, QC", "Voir la météo")
    process = pid()
    for turn in (1, 0):
        rotate(turn)
        visible("Montréal, QC", "Voir la météo")
        assert pid() == process and saved() == original
    print("ROTATION PASS · same process, unsaved French choice, unchanged private record")

    launch()  # am start -S force-stops the process first.
    visible("Ottawa, ON", "Get weather")
    assert pid() != process and saved() == original
    print("RESTART PASS · new process restored only the saved English choice")

    picker.tap("Change area")
    draft_round_trip(original)
    for action in ("dismiss", "clear"):
        picker.tap(picker.EDIT_TEXT)
        adb("shell", "input", "text", "Atlantis")
        adb("shell", "input", "keyevent", "KEYCODE_ENTER")
        picker.find("No matching area. Try a different name or site code.")
        if action == "dismiss":
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
        else:
            picker.tap("Clear all local data", scroll=True)
        visible("Find your forecast")
        assert picker.field().get("text") in ("", "City, town or site code")
        if action == "dismiss":
            assert saved() == original
    for turn in (1, 0):
        rotate(turn)
        visible("Find your forecast")
    launch()
    visible("Find your forecast")
    assert "weather-v1" not in adb("shell", "run-as", PACKAGE, "ls", "no_backup")
    print("CLEAR PASS · picker retained through rotation and cold restart")


if __name__ == "__main__":
    try:
        adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
        exercise()
    finally:
        adb("shell", "wm", "size", "reset")
        adb("shell", "wm", "user-rotation", "free")
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
        adb("shell", "rm", "-f", "/sdcard/weather.xml", "/sdcard/launch.xml")
