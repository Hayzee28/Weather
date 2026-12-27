package weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
fun WeatherScreen() {
    val controller = remember {
        lateinit var session: WeatherController
        val reader = mobileWeatherReader(onRequest = { session.attempted(it) })
        session = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        session
    }
    WeatherScreen(controller)
}
