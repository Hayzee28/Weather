package weather

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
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
    val focus = LocalFocusManager.current
    val status = if (saved.latest == null) LocalLabels.placeOnly else LocalLabels.hasCache
    OutlinedButton(onClick = {
        focus.clearFocus()
        controller.chooseSaved(saved.selection)
    }) {
        Reading("${LocalLabels.openSaved[language]} · ${saved.selection.savedLabel(language)} · ${status[language]}")
    }
}

@Composable
internal fun SavedReportStatus(controller: WeatherController, language: Language) {
    val local = controller.local ?: return
    val state by local.state.collectAsState()
    val weather by controller.states.collectAsState()
    val saved = state.area?.selection
    val status = state.offlineStatus(weather)
    Column {
        if (saved != null) {
            Reading("${LocalLabels.saved[language]} · ${saved.savedLabel(language)}",
                style = MaterialTheme.typography.bodyMedium)
        }
        Reading(status.label[language])
        if (state.area?.latest != null && status != OfflineStatus.CURRENT) {
            val record = checkNotNull(state.area)
            val place = checkNotNull(canadianCatalogue.select(record.selection.site))
            val receipt = place.localStamp(checkNotNull(record.latest).downloadedAt, seconds = true)
            Reading("${LocalLabels.savedReceipt[language]} · $receipt", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun OfflineControls(controller: WeatherController, language: Language) {
    val local = controller.local ?: return
    val weather by controller.states.collectAsState()
    val state by local.state.collectAsState()
    val scope = rememberCoroutineScope()
    val draft by controller.draft.collectAsState()
    val offer = if (draft == null) state.saveOffer(weather) else null
    val saved = state.area?.selection
    val problem = state.problem
    if (problem != null && (problem != StorageProblem.SAVE || offer?.retry == true)) Reading(problem.message()[language])
    if (problem == StorageProblem.READ) {
        OutlinedButton(onClick = { scope.launch { controller.restore() } }) { Reading(Labels.retryRead[language]) }
    }
    if (state.writing && draft == null) Reading(LocalLabels.saving[language])
    if (offer != null) {
        offer.replacement(language)?.let { Reading(it, style = MaterialTheme.typography.bodyMedium) }
        OutlinedButton(onClick = { scope.launch { controller.remember(offer) } }) {
            val label = when {
                offer.retry && saved != null && saved != offer.target.selection -> Labels.retryReplace
                offer.retry -> Labels.retrySave
                saved == null -> LocalLabels.save
                saved == offer.target.selection -> LocalLabels.saveForecast
                else -> LocalLabels.replace
            }
            Reading(label[language])
        }
    }
}

@Composable
internal fun LocalControls(controller: WeatherController, language: Language, onClear: () -> Unit) {
    val local = controller.local ?: return
    val weather by controller.states.collectAsState()
    val state by local.state.collectAsState()
    val problem = state.problem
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
    val savedReceipt = Bilingual("Saved download", "Téléchargement enregistré")
    val openSaved = Bilingual("Open saved area", "Ouvrir la région enregistrée")
    val placeOnly = Bilingual("Area only", "Région seulement")
    val hasCache = Bilingual("Forecast on device", "Prévisions sur cet appareil")
    val saved = Bilingual("Saved on this device", "Enregistré sur cet appareil")
    val saving = Bilingual("Saving on this device…", "Enregistrement sur cet appareil…")
    val saveForecast = Bilingual("Save this forecast", "Enregistrer ces prévisions")
    val save = Bilingual("Save this area", "Enregistrer cette région")
    val replace = Bilingual("Replace saved area", "Remplacer la région enregistrée")
}
