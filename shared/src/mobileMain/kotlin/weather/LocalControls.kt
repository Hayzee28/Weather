package weather

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch

internal val LocalRequestDetailsExpanded = staticCompositionLocalOf { false }

@Composable
internal fun SavedAreaChoice(controller: WeatherController, language: Language) {
    val local = controller.local ?: return
    val state by local.state.collectAsState()
    val saved = state.area ?: return
    val place = canadianCatalogue.entry(saved.selection.site) ?: return
    val focus = LocalFocusManager.current
    val status = if (saved.latest == null) LocalLabels.placeOnly else LocalLabels.hasCache
    val original = if (saved.selection.language == Language.EN) "English" else "Français"
    OutlinedButton(onClick = {
        focus.clearFocus()
        controller.chooseSaved(saved.selection)
    }) {
        Reading("${LocalLabels.openSaved[language]} · ${place.label(language)} · $original · ${status[language]}")
    }
}

@Composable
internal fun LocalControls(controller: WeatherController, language: Language, onClear: () -> Unit) {
    val local = controller.local ?: return
    val weather by controller.states.collectAsState()
    val state by local.state.collectAsState()
    val scope = rememberCoroutineScope()
    val draft by controller.draft.collectAsState()
    val choice = weather.selection.takeIf { draft == null && (weather.latest != null || weather.otherLanguage == null) }
    val saved = state.area?.selection
    val problem = state.problem
    val retrySave = problem == StorageProblem.SAVE && state.failedSave == choice
    if (problem != null && (problem != StorageProblem.SAVE || retrySave)) Reading(problem.message()[language])
    if (problem == StorageProblem.READ) {
        OutlinedButton(onClick = { scope.launch { controller.restore() } }) { Reading(Labels.retryRead[language]) }
    }
    if (saved == null && problem == null) {
        Reading(LocalLabels.session[language])
    } else if (saved != null && draft == null) {
        val area = canadianCatalogue.entry(saved.site)!!
        Reading("${LocalLabels.saved[language]} · ${area.label(language)} · ${saved.language.code}")
    }
    if (state.canSave && choice != null && (choice != saved || retrySave)) {
        OutlinedButton(onClick = { scope.launch { controller.remember() } }) {
            val label = when {
                retrySave && saved != null && saved != choice -> Labels.retryReplace
                retrySave -> Labels.retrySave
                saved == null -> LocalLabels.save
                else -> LocalLabels.replace
            }
            Reading(label[language])
        }
    }
    Reading(LocalLabels.privacy[language])
    weather.lastRequest?.let { details ->
        val expanded = LocalRequestDetailsExpanded.current
        var open by remember(details) { mutableStateOf(expanded) }
        TextButton(onClick = { open = !open }) {
            Reading((if (open) LocalLabels.hide else LocalLabels.last)[language])
        }
        if (open) {
            val purpose = if (details.purpose == Purpose.FORECAST) LocalLabels.forecast else LocalLabels.warnings
            val area = details.selection.site
            Reading("${purpose[language]} · ${area.source} ${area.code} · ${details.selection.language.code}")
            Reading(details.attemptedAt.toString())
            Reading(details.destination)
        }
    }
    val clear = if (problem == StorageProblem.ERASE) Labels.retryClear else LocalLabels.clear
    OutlinedButton(onClick = onClear) { Reading(clear[language]) }
}

@Composable
internal fun DownloadStatus(place: Place, state: WeatherState) {
    val language = state.selection?.language ?: return
    state.displayed?.let { report ->
        val issued = report.forecast.issuedAt?.let { place.localStamp(it, seconds = true) } ?: Labels.missingTime[language]
        Reading("${Labels.issued[language]}  $issued")
        Reading("${LocalLabels.received[language]} · ${place.localStamp(report.downloadedAt, seconds = true)}")
    }
    state.lastAttemptAt?.let {
        Reading("${LocalLabels.attempt[language]} · ${place.localStamp(it, seconds = true)}")
    }
}

internal object LocalLabels {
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
    val retained = Bilingual("Previous forecast · download age", "Prévisions précédentes · âge du téléchargement")
    val attempt = Bilingual("Last attempt", "Dernière tentative")
    val session = Bilingual("This session only", "Cette session seulement")
    val openSaved = Bilingual("Open saved area", "Ouvrir la région enregistrée")
    val placeOnly = Bilingual("Area only", "Région seulement")
    val hasCache = Bilingual("Forecast on device", "Prévisions sur cet appareil")
    val saved = Bilingual("Saved on this device", "Enregistré sur cet appareil")
    val save = Bilingual("Save this area", "Enregistrer cette région")
    val replace = Bilingual("Replace saved area", "Remplacer la région enregistrée")
}
