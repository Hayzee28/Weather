package weather

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import kotlin.time.Instant

/** The launchers supply a private, non-backed-up directory. Never fall back to a public path. */
fun localWeather(directory: String?) = LocalWeather(PrivateWeatherFile(directory))

@Composable
internal fun LocalControls(controller: WeatherController, language: Language, onClear: () -> Unit) {
    val local = controller.local ?: return
    val weather by controller.states.collectAsState()
    val state by local.state.collectAsState()
    val scope = rememberCoroutineScope()
    val choice = weather.selection
    val saved = state.area?.selection
    val problem = state.problem
    if (problem != null) Text(problem.message()[language])
    if (problem == StorageProblem.READ) {
        OutlinedButton(onClick = { scope.launch { controller.restore() } }) { Text(Labels.retry[language]) }
    }
    if (saved == null && problem == null) {
        Text(LocalLabels.session[language])
    } else if (saved != null) {
        val area = canadianCatalogue.entry(saved.site)!!
        Text("${LocalLabels.saved[language]} · ${area.label(language)} · ${saved.language.code}")
    }
    if (state.canSave && choice != null && (choice != saved || problem == StorageProblem.SAVE)) {
        OutlinedButton(onClick = { scope.launch { controller.remember() } }) {
            val label = when {
                choice == saved -> Labels.retry
                saved == null -> LocalLabels.save
                else -> LocalLabels.replace
            }
            Text(label[language])
        }
    }
    Text(LocalLabels.privacy[language])
    weather.lastRequest?.let { details ->
        var open by remember(details) { mutableStateOf(false) }
        TextButton(onClick = { open = !open }) {
            Text((if (open) LocalLabels.hide else LocalLabels.last)[language])
        }
        if (open) {
            val purpose = if (details.purpose == Purpose.FORECAST) LocalLabels.forecast else LocalLabels.warnings
            val area = details.selection.site
            Text("${purpose[language]} · ${area.source} ${area.code} · ${details.selection.language.code}")
            Text(details.attemptedAt.toString())
            Text(details.destination)
        }
    }
    OutlinedButton(onClick = onClear) { Text(LocalLabels.clear[language]) }
}

@Composable
internal fun DownloadStatus(place: Place, state: WeatherState, now: Instant) {
    val language = state.selection?.language ?: return
    state.latest?.let { report ->
        val label = if (state.cached) LocalLabels.cached else LocalLabels.downloaded
        Text("${label[language]} · ${report.ageText(now, language)}")
        Text("${LocalLabels.received[language]} · ${place.localStamp(report.downloadedAt, seconds = true)}")
    }
    state.lastAttemptAt?.let {
        Text("${LocalLabels.attempt[language]} · ${place.localStamp(it)}")
    }
}

private object LocalLabels {
    val privacy = Bilingual(
        "When you request weather, ECCC sees your IP address and the requested region. Both languages come together.",
        "Lors d’une demande, ECCC voit votre adresse IP et la région demandée. La réponse contient les deux langues.",
    )
    val last = Bilingual("Show last request", "Voir la dernière demande")
    val hide = Bilingual("Hide last request", "Masquer la dernière demande")
    val forecast = Bilingual("Forecast", "Prévisions")
    val warnings = Bilingual("Weather warnings", "Alertes météo")
    val clear = Bilingual("Clear all local data", "Effacer toutes les données locales")
    val downloaded = Bilingual("Download age", "Âge du téléchargement")
    val received = Bilingual("Downloaded", "Téléchargé")
    val cached = Bilingual("Cached forecast · download age", "Prévisions en cache · âge du téléchargement")
    val attempt = Bilingual("Last attempt", "Dernière tentative")
    val session = Bilingual("This session only", "Cette session seulement")
    val saved = Bilingual("Saved on this device", "Enregistré sur cet appareil")
    val save = Bilingual("Save this area", "Enregistrer cette région")
    val replace = Bilingual("Replace saved area", "Remplacer la région enregistrée")
}
