package weather

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

internal val showOutlook = Bilingual("Show later days", "Afficher les jours suivants")
internal val hideOutlook = Bilingual("Hide later days", "Masquer les jours suivants")
private val openState = Bilingual("Expanded", "Développé")
private val closedState = Bilingual("Collapsed", "Réduit")

internal fun SemanticsPropertyReceiver.outlookActions(language: Language, expanded: Boolean, toggle: () -> Unit) {
    stateDescription = (if (expanded) openState else closedState)[language]
    if (expanded) collapse(hideOutlook[language]) {
        toggle()
        true
    } else expand(showOutlook[language]) {
        toggle()
        true
    }
}

// The offline layout harness invokes the same control as a tap, without a second UI path.
internal val LocalOutlookCheck = staticCompositionLocalOf<((Boolean, () -> Unit) -> Unit)?> { null }

@Composable
internal fun OutlookButton(language: Language, expanded: Boolean, toggle: () -> Unit) {
    LocalOutlookCheck.current?.let { register -> SideEffect { register(expanded, toggle) } }
    OutlinedButton(
        onClick = toggle,
        modifier = Modifier.heightIn(min = 48.dp).semantics { outlookActions(language, expanded, toggle) },
    ) {
        Reading((if (expanded) hideOutlook else showOutlook)[language])
    }
}
