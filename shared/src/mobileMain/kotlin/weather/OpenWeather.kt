package weather

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp

/** The same startup boundary is compiled into the production and display builds. */
@Composable
internal fun OpenWeather(session: WeatherSession) {
    val startupFocus = remember(session) { if (session.initialized) null else FocusRequester() }
    var ready by remember(session) { mutableStateOf(session.initialized) }
    LaunchedEffect(session) {
        session.open()
        ready = true
    }
    if (ready) {
        SessionContent(session, startupFocus)
        // Announce the available screen without opening the keyboard or activating a control.
        LaunchedEffect(startupFocus) { startupFocus?.requestFocus() }
    } else OpeningScreen()
}

internal val openingLabel = Bilingual("Opening saved weather…", "Ouverture des données météo enregistrées…")

@Composable
private fun OpeningScreen() {
    // The saved language is still unknown. Use the device locale only on this surface.
    val language = if (Locale.current.language == "fr") Language.FR else Language.EN
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                CircularProgressIndicator()
                Reading(openingLabel[language], style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
