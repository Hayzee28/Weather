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
fun WeatherScreen(session: WeatherSession) {
    val controller = session.controller
    var ready by remember(session) { mutableStateOf(session.initialized) }
    LaunchedEffect(session) {
        if (!session.initialized) {
            controller.restore()
            session.initialized = true
        }
        controller.ageWarnings(controller.now())
        ready = true
    }
    if (ready) SessionContent(session)
}

internal fun windowController(local: LocalWeather): WeatherController {
    lateinit var session: WeatherController
    val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
    session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
    return session
}
