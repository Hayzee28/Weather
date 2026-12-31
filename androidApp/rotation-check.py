"""Offline selection and activity recreation on the disposable API 35 emulator."""
import json
from pathlib import Path
import re
import runpy
import time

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


def exercise():
    rotate(0)
    choose("Ottawa", "Ottawa, ON")
    tap("Save this area", scroll=True)
    visible("Saved on this device · Ottawa, ON · English", "Area only · no offline forecast")
    original = saved()
    area = json.loads(original[0])["area"]
    assert area["selection"]["site"]["code"] == "s0000430" and area.get("latest") is None
    tap("Change area")
    tap("android.widget.EditText")
    adb("shell", "input", "text", "Montreal")
    ui["find"]("Montréal, QC")
    tap("Back to forecast")
    visible("Ottawa, ON", "Get weather")
    tap("Change area")
    ui["find"]("Open saved area")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    visible("Ottawa, ON", "Get weather")
    assert saved() == original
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

    tap("Changer de secteur")
    tap("Ouvrir la région enregistrée")
    visible("Ottawa, ON", "Get weather")
    assert saved() == original
    tap("Change area")
    choose("Montreal", "Montréal, QC")
    tap("Français")
    visible("Montréal, QC", "Voir la météo")
    print("PICKER PASS · offline cancel, system Back and saved-language selection")

    launch()  # am start -S force-stops the process first.
    visible("Ottawa, ON", "Get weather")
    visible("Saved on this device · Ottawa, ON · English", "Area only · no offline forecast")
    assert pid() != process and saved() == original
    print("RESTART PASS · new process restored only the saved English choice")

    tap("Clear all local data", scroll=True)
    visible("Local data cleared.", "Find your forecast")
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
        adb("shell", "wm", "user-rotation", "free")
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
        adb("shell", "rm", "-f", "/sdcard/weather.xml", "/sdcard/launch.xml")
