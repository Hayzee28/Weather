package weather

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun AreaResult(entry: CatalogueEntry, language: Language, choose: (Place) -> Unit) {
    val place = entry.place
    val focus = LocalFocusManager.current
    val row = Modifier.fillMaxWidth()
    val action = if (place == null) {
        // Read the area and its reason together. Expose no tap or keyboard action.
        row.semantics(mergeDescendants = true) { disabled() }
    } else {
        row.clickable {
            focus.clearFocus()
            choose(place)
        }
    }
    Column(action.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Reading(entry.label(language), fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface)
        entry.gap?.let { gap ->
            Reading(Labels.unavailable(gap)[language], color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
