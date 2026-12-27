package weather

/** Scoped to one window. Holds no Activity, Compose scope or saved-instance bundle. */
class WeatherSession(val local: LocalWeather) {
    internal val controller: WeatherController by lazy { windowController(local) }
    internal var initialized = false
}
