package weather

import androidx.compose.runtime.*

@Composable
fun WeatherScreen(local: LocalWeather) {
    val controller = remember(local) {
        lateinit var session: WeatherController
        val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
        session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
        session
    }
    var ready by remember(controller) { mutableStateOf(false) }
    LaunchedEffect(controller) {
        controller.restore()
        ready = true
    }
    if (ready) WeatherScreen(controller)
}
