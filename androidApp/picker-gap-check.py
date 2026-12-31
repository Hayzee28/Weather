"""Exercise actual disabled rows on the offline, traffic-audited Android picker."""
import picker_ui as ui


def disabled_row(page, area, reason):
    # Android may expose merged text or separate descendants of the disabled group.
    for node in page:
        if node.get("enabled") != "false" or node.get("clickable") != "false":
            continue
        labels = [child.get(key, "") for child in node.iter() for key in ("text", "content-desc")]
        if any(area in text for text in labels) and any(reason in text for text in labels):
            return node
    raise RuntimeError("Area and reason not grouped in a disabled row")


def exercise(french):
    for query, area, reason in (
        ("Sidney", "Sidney, BC", "lien vérifié" if french else "verified link"),
        ("Eureka", "Eureka, NU", "pas de prévisions utilisables" if french else "no usable forecast"),
        ("Merritt", "route de Coquihalla - de Hope à Merritt, BC" if french
         else "Coquihalla Highway - Hope to Merritt, BC", "position" if french else "location"),
    ):
        ui.launch()
        if french:
            ui.tap("Français")
        ui.tap(ui.EDIT_TEXT)
        ui.adb("shell", "input", "text", query)
        if "mInputShown=true" in ui.adb("shell", "dumpsys", "input_method"):
            ui.adb("shell", "input", "keyevent", "KEYCODE_BACK")
        page = ui.screen()
        pid = ui.adb("shell", "pidof", "weather.canada")
        ui.tap_node(disabled_row(page, area, reason))
        after = ui.screen()
        disabled_row(after, area, reason)
        assert any(n.get("class") == ui.EDIT_TEXT and n.get("text") == query for n in after)
        assert ui.adb("shell", "pidof", "weather.canada") == pid

    # Merritt itself is usable. Only an explicit tap should leave search.
    ui.tap("Merritt, BC")
    ui.find("Voir la météo" if french else "Get weather")
    ui.find("Merritt, BC")
    assert not any(n.get("class") == ui.EDIT_TEXT for n in ui.screen())


if __name__ == "__main__":
    for french in (False, True):
        exercise(french)
    assert "weather-v1" not in ui.adb("shell", "run-as", "weather.canada", "ls", "no_backup")
    print("GAP PASS · bilingual disabled taps kept search intact, adjacent town selectable")
