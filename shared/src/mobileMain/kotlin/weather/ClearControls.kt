package weather

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val scope = Bilingual(
    "Removes the saved area and forecast, resets the language, and clears your search and last request on this device.",
    "Supprime la région et les prévisions enregistrées, réinitialise la langue et efface la recherche et la dernière demande sur cet appareil.",
)
private val complete = Bilingual("Local data cleared.", "Données locales effacées.")
private val working = Bilingual("Clearing local data…", "Effacement des données locales…")

@Composable
internal fun ClearControls(language: Language, retry: Boolean, onClear: () -> Unit) {
    HorizontalDivider()
    if (retry) {
        Reading(StorageProblem.ERASE.message()[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error)
    }
    Reading(scope[language], style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(
        onClick = onClear,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Reading((if (retry) Labels.retryClear else LocalLabels.clear)[language])
    }
}

@Composable
internal fun Cleared(language: Language) {
    Reading(complete[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
internal fun Clearing(language: Language) {
    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    Reading(working[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
