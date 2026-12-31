package weather

import androidx.compose.runtime.*

/** The launchers supply a private, non-backed-up directory. Never fall back to a public path. */
fun localWeather(directory: String?) = LocalWeather(PrivateWeatherFile(directory))

@Composable
fun WeatherScreen(local: LocalWeather) {
    val session = remember(local) { WeatherSession(local) }
    DisposableEffect(session) { onDispose { session.close() } }
    WeatherScreen(session)
}

@Composable
fun WeatherScreen(session: WeatherSession) = OpenWeather(session)

internal fun windowController(local: LocalWeather): WeatherController {
    lateinit var session: WeatherController
    val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
    session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
    return session
}
