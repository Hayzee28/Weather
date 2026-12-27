package weather

/** Scoped to one window. Holds no Activity, Compose scope or saved-instance bundle. */
class WeatherSession(val local: LocalWeather) {
    internal val controller: WeatherController by lazy {
        lateinit var session: WeatherController
        val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
        session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
        session
    }
    internal var initialized = false
}
