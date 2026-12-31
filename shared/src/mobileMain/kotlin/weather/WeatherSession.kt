package weather

/** Scoped to one window. Holds no Activity, Compose scope or saved-instance bundle. */
class WeatherSession(val local: LocalWeather) {
    internal val controller: WeatherController by lazy { windowController(local) }
    internal val picker = PickerState()
    internal var initialized = false

    val hasUnfinishedSearch: Boolean get() = picker.draft.query.isNotEmpty()
    fun dismissSearch() = picker.dismiss()
}
