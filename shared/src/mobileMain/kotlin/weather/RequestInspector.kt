package weather

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val requestNotice = Bilingual(
    "ECCC sees your IP address and chosen area. One request gets the forecast. " +
        "Another checks alerts at the area’s public forecast point. Your language choice stays on this device.",
    "ECCC voit votre adresse IP et la région choisie. Une demande sert à obtenir les prévisions, " +
        "l’autre à vérifier les alertes au point de prévision public de la région. " +
        "La langue choisie reste sur cet appareil.",
)

@Composable
internal fun RequestNotice(language: Language) {
    Reading(requestNotice[language], color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall)
}

internal val LocalRequestDetailsExpanded = staticCompositionLocalOf { false }

private val server = Bilingual("Server", "Serveur")
private val attempted = Bilingual("Attempt time in that area", "Heure de la tentative dans cette région")
private val siteCode = Bilingual("Site code", "Code de site")
private val displayLanguage = Bilingual("Display language at the time", "Langue d’affichage à ce moment")
private val point = Bilingual(
    "The coordinates are the area’s public forecast point. The app sends no GPS location.",
    "Les coordonnées indiquent le point de prévision public de la région. L’appli n’envoie aucune position GPS.",
)

@Composable
internal fun RequestInspector(weather: WeatherState, language: Language) {
    val request = weather.lastRequest ?: return
    val expanded = LocalRequestDetailsExpanded.current
    var open by remember(request) { mutableStateOf(expanded) }
    TextButton(onClick = { open = !open }) {
        Reading((if (open) LocalLabels.hide else LocalLabels.last)[language])
    }
    if (!open) return

    val summary = remember(request, weather.selection?.site, language) {
        RequestSummary(request, weather.selection?.site, language)
    }
    Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Reading(summary.area, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Reading(summary.purpose)
            Reading("${server[language]} · ${summary.host}")
            Reading("${attempted[language]} · ${summary.localTime}")
            HorizontalDivider()
            if (request.purpose == Purpose.WARNINGS) Reading(point[language])
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Reading("${siteCode[language]} · ${summary.siteCode}")
                    Reading("${displayLanguage[language]} · ${summary.displayLanguage}")
                    Reading("UTC · ${request.attemptedAt}")
                    Reading(request.destination, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
