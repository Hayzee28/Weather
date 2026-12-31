package weather

import androidx.compose.runtime.*

/** The same startup boundary is compiled into the production and display builds. */
@Composable
internal fun OpenWeather(session: WeatherSession) {
    var ready by remember(session) { mutableStateOf(session.initialized) }
    LaunchedEffect(session) {
        session.open()
        ready = true
    }
    if (ready) SessionContent(session)
}
