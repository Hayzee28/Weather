package weather

import androidx.compose.runtime.*

@Composable
fun WeatherScreen(local: LocalWeather) = WeatherScreen(remember(local) { WeatherSession(local) })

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
    if (ready) WeatherScreen(controller, session.picker)
}

internal fun windowController(local: LocalWeather): WeatherController {
    lateinit var session: WeatherController
    val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
    session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
    return session
}
