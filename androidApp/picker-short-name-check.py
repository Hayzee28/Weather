"""Select real short-name results on the disposable, offline traffic-check APK."""
import picker_ui as ui


def exercise():
    # Each launch must start in the picker. A saved-area footer cannot stand in
    # for the active selection when no record is present.
    for query, label, french in (
        ("Mississauga, ON", "Mississauga (Peel), ON", False),
        ("Kitchener, ON", "Kitchener (Waterloo), ON", False),
        ("Barrie, ON", "Barrie (Simcoe), ON", True),
        ("Laval, QC", "Laval (Laval), QC", True),
    ):
        ui.launch()
        if french:
            ui.tap("Français")
        ui.tap(ui.EDIT_TEXT)
        ui.adb("shell", "input", "text", query.replace(" ", "%s"))
        if ui.field().get("text") != query:
            raise RuntimeError("The complete province query did not reach the picker")
        ui.tap(label)
        ui.find("Voir la météo" if french else "Get weather")
        ui.find(label)
        if "weather-v1" in ui.adb("shell", "run-as", "weather.canada", "ls", "no_backup"):
            raise RuntimeError("A search or selection wrote local weather data")


if __name__ == "__main__":
    exercise()
