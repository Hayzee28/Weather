package weather

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/** Exercise the same mounted picker under two real constraint sets on each simulator. */
@Composable
internal fun PickerResize(session: WeatherSession, onVerified: () -> Unit) {
    val draft = remember(session) {
        session.picker.draft.apply {
            language = Language.FR
            edit("saint")
            firstVisible = limit + 4
            showMore()
        }
    }
    val requests = remember { PendingRequest.calls to PendingRequest.warningCalls }
    val later = remember {
        (canadianCatalogue.results("saint") as SearchResult.Matches)
            .entries.drop(12).take(12).map { it.label(Language.FR) }
    }
    var firstWidth by remember { mutableIntStateOf(0) }
    val narrow = firstWidth > 0
    var width by remember(narrow) { mutableIntStateOf(0) }
    val labels = remember(narrow) { mutableStateMapOf<String, Boolean>() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val target = if (narrow) minOf(320.dp, maxWidth * 0.8f) else maxWidth
        Box(Modifier.width(target).fillMaxHeight().onSizeChanged { width = it.width }) {
            CompositionLocalProvider(LocalTextMeasurement provides { result ->
                labels[result.layoutInput.text.text] = !result.hasVisualOverflow
            }) {
                WeatherScreen(session.controller, session.picker)
            }
        }
    }
    LaunchedEffect(narrow) {
        try {
            withTimeout(8000) {
                snapshotFlow {
                    width > 0 && labels[Labels.search[Language.FR]] == true && later.any { labels[it] == true }
                }.first { it }
            }
            check(session.picker.draft === draft && draft.query == "saint" && draft.language == Language.FR)
            check(requests == (PendingRequest.calls to PendingRequest.warningCalls))
            if (!narrow) firstWidth = width
            else {
                check(width < firstWidth)
                session.picker.reset()
                recordDisplay("PASS picker resize")
                onVerified()
            }
        } catch (failure: Exception) {
            recordDisplay("DISPLAY FAILED picker resize")
        }
    }
}
