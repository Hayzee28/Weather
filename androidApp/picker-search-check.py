"""Exercise the real picker on the offline, traffic-audited Pixel emulator."""
import time

import picker_ui as ui


def setting(namespace, key, value):
    if value == "null":
        ui.adb("shell", "settings", "delete", namespace, key)
    else:
        ui.adb("shell", "settings", "put", namespace, key, value)


def enter(text):
    ui.adb("shell", "input", "text", text)
    if ui.field().get("text") != text:
        raise RuntimeError("Text did not reach the field")


def check_focus(expected):
    if ui.field().get("focused") != str(expected).lower():
        raise RuntimeError("Unexpected search focus")


def exercise():
    ui.launch()
    ui.tap(ui.EDIT_TEXT)
    enter("saint")
    check_focus(True)
    ui.find("12 of 32 areas")
    if "mInputShown=true" not in ui.adb("shell", "dumpsys", "input_method"):
        raise RuntimeError("Expected the on-screen keyboard")
    # Hardware Enter reveals results, even when a single match could be chosen.
    ui.adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    check_focus(False)
    ui.find("Saint-Michel-des-Saints, QC")
    ui.tap("Show more areas", scroll=True)
    ui.find("Saint-Basile-le-Grand, QC", scroll=True)
    # A late result and the field must be reachable together.
    ui.tap("Clear search")
    check_focus(True)
    ui.find("Search across Canada. Your search stays on this device.")
    enter("s000")
    ui.find("12 of 847 areas")
    ui.adb("shell", "input", "text", "0635")
    ui.find("1 area")
    ui.adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    check_focus(False)
    ui.find("Montréal, QC")
    ui.tap("Clear search")
    check_focus(True)
    assert "weather-v1" not in ui.adb("shell", "run-as", "weather.canada", "ls", "no_backup")
    print("SEARCH PASS · large text, visible keyboard, later rows, narrowing, Enter and clear")


if __name__ == "__main__":
    scale = ui.adb("shell", "settings", "get", "system", "font_scale").strip()
    ime = ui.adb("shell", "settings", "get", "secure", "show_ime_with_hard_keyboard").strip()
    try:
        setting("system", "font_scale", "1.5")
        setting("secure", "show_ime_with_hard_keyboard", "1")
        time.sleep(1)
        exercise()
    finally:
        setting("secure", "show_ime_with_hard_keyboard", ime)
        setting("system", "font_scale", scale)
