package weather

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.time.Instant
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import kotlinx.coroutines.CoroutineStart
import androidx.compose.ui.text.input.TextFieldValue

private val ink = Color(0xFF103042)
private val accent = Color(0xFF006B63)
private val mist = Color(0xFFF0F6F6)
private val muted = Color(0xFF435F6A)
private val rounded = RoundedCornerShape(22.dp)
private val palette = lightColorScheme(primary = accent, background = mist, surface = Color.White,
    onSurface = ink, onBackground = ink, onSurfaceVariant = muted)

@Composable
internal fun WeatherScreen(
    controller: WeatherController,
    picker: PickerState = remember(controller) { PickerState() },
) {
    val state by controller.states.collectAsState()
    val scope = rememberCoroutineScope()
    val draft = picker.draft
    val selection = state.selection
    val language = selection?.language ?: draft.language
    val place = selection?.let { canadianCatalogue.select(it.site) }
    val now by produceState(controller.now(), state.latest, state.warnings) {
        while (state.latest != null || state.warnings != WarningStatus.Unavailable) {
            value = controller.now()
            controller.ageWarnings(value)
            delay(1000)
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(selection) {
        scroll.scrollTo(0)
    }
    MaterialTheme(colorScheme = palette) {
        Box(Modifier.fillMaxSize().background(mist).safeDrawingPadding().imePadding(), Alignment.TopCenter) {
            val width = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            val switchLanguage = {
                val next = if (language == Language.EN) Language.FR else Language.EN
                if (selection == null) draft.language = next
                else controller.select(selection.copy(language = next))
            }
            val controls: @Composable () -> Unit = {
                LocalControls(controller, language) {
                    picker.reset()
                    // Invalidate the old choice before a rotation can cancel the screen's scope.
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { controller.clear() }
                }
            }
            if (place == null) {
                key(draft) {
                    // The field and its internal editor state stay out of the saved-instance bundle.
                    CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
                        AreaPicker(width, draft, switchLanguage, controls, picker::dismiss) {
                            val choice = Selection(it.id, draft.language)
                            controller.select(choice)
                            if (controller.states.value.selection == choice) picker.reset()
                        }
                    }
                }
            } else {
                Column(
                    width.verticalScroll(scroll).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Masthead(language, switchLanguage)
                    if (state.cached) DownloadStatus(place, state, now)
                    ConditionsPanel(place, language, state.latest?.forecast)
                    state.error?.let { Reading(it.message()[language], color = MaterialTheme.colorScheme.error) }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            enabled = !state.loading,
                            onClick = { scope.launch { controller.refresh() } },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            val label = when {
                                state.loading -> Labels.loading
                                state.error != null -> Labels.retry
                                state.latest != null -> Labels.refresh
                                else -> Labels.request
                            }
                            Reading(label[language])
                        }
                        OutlinedButton(onClick = {
                            picker.reset(language)
                            controller.select(null)
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Reading(Labels.change[language])
                        }
                    }
                    if (!state.cached) DownloadStatus(place, state, now)
                    if (state.lastAttemptAt != null || state.latest != null) {
                        Alerts(place, language, state.warnings.currentAt(now), state.loading)
                    }
                    state.latest?.let { LocalForecastPanel(place, it.forecast, now) }
                    controls()
                }
            }
        }
    }
}

@Composable
private fun LocalForecastPanel(place: Place, forecast: Forecast, now: Instant) {
    val language = forecast.selection.language
    val today = place.localTime(now).date
    val periods = remember(forecast, today) { forecast.localPeriods(place, now) }
    Surface(shape = rounded, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Reading(Labels.forecast[language], style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            val issued = forecast.issuedAt?.let { place.localStamp(it) } ?: Labels.missingTime[language]
            Reading("${Labels.issued[language]}  $issued", color = muted, style = MaterialTheme.typography.bodyMedium)
            if (periods.isEmpty()) Reading(Labels.noPeriods[language])
            for (period in periods) {
                HorizontalDivider(color = mist)
                Reading(period.label, color = accent, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Reading(period.text)
            }
        }
    }
}

@Composable
private fun Masthead(language: Language, switch: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Canvas(Modifier.size(30.dp)) {
            val leaf = Path().apply {
                moveTo(15f, 1f)
                for ((x, y) in listOf(18 to 7, 21 to 5, 20 to 14, 24 to 10, 25 to 13,
                    30 to 12, 28 to 17, 30 to 18, 22 to 24, 23 to 26, 16 to 25, 16 to 30,
                    14 to 30, 14 to 25, 7 to 26, 8 to 24, 0 to 18, 2 to 17, 0 to 12,
                    5 to 13, 6 to 10, 10 to 14, 9 to 5, 12 to 7)) lineTo(x.toFloat(), y.toFloat())
                close()
            }
            withTransform({
                scale(size.width / 30, size.height / 30, Offset.Zero)
            }) { drawPath(leaf, Color(0xFFD7403B)) }
        }
        Spacer(Modifier.width(10.dp))
        Reading(Labels.title[language], Modifier.weight(1f), color = ink,
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = switch) { Reading(Labels.language[language]) }
    }
}

@Composable
private fun AreaPicker(
    modifier: Modifier,
    draft: PickerDraft,
    switchLanguage: () -> Unit,
    controls: @Composable () -> Unit,
    dismiss: () -> Unit,
    choose: (Place) -> Unit,
) {
    val language = draft.language
    val query = draft.query
    val limit = draft.limit
    val matches = remember(query) { canadianCatalogue.results(query) }
    val list = remember { LazyListState(draft.firstVisible, draft.offset) }
    val input = remember { FocusRequester() }
    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                draft.firstVisible = index
                draft.offset = offset
            }
    }

    // A pinned lazy-list header can steal Tab from the next offscreen result.
    // Keep the editor outside the scrolling results and in the same focus chain.
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 320.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).onPreviewKeyEvent { event ->
            if (event.key == Key.Escape && query.isNotEmpty()) {
                if (event.type == KeyEventType.KeyDown) dismiss()
                return@onPreviewKeyEvent true
            }
            if (event.key != Key.F || !(event.isCtrlPressed || event.isMetaPressed)) {
                return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) input.requestFocus()
            true
        }) {
            if (!compact) Masthead(language, switchLanguage)
            if (!compact && query.isEmpty()) {
                Reading(Labels.choose[language], color = ink, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineLarge)
            }
            Box(Modifier.padding(vertical = 8.dp)) {
                SearchField(draft, input, edit = { value ->
                    val changed = value.text != draft.query
                    draft.edit(value)
                    if (changed) list.requestScrollToItem(0)
                }, reveal = { list.requestScrollToItem(0) })
            }
            LazyColumn(state = list) {
                when (matches) {
                    SearchResult.EmptyQuery -> item("hint") {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Reading(Labels.hint[language], color = muted)
                            NorthernSky()
                        }
                    }
                    SearchResult.NotListed -> item("no-match") { Reading(Labels.notFound[language], color = muted) }
                    is SearchResult.Matches -> {
                        val visible = matches.entries.take(limit)
                        item("count") {
                            Box(Modifier.padding(bottom = 8.dp)) {
                                MatchCount(language, visible.size, matches.entries.size)
                            }
                        }
                        items(visible, key = { it.id.code }) { entry ->
                            Surface(color = Color.White) {
                                Column {
                                    AreaResult(entry, language, choose)
                                    HorizontalDivider(color = mist)
                                }
                            }
                        }
                        if (visible.none { it.place != null }) item("refine") {
                            Reading(Labels.refine[language], Modifier.padding(vertical = 12.dp), color = muted)
                        }
                        if (matches.entries.size > limit) item("more") {
                            val focus = LocalFocusManager.current
                            var focused by remember { mutableStateOf(false) }
                            TextButton(onClick = {
                                // Leave keyboard users beside the new rows as this button moves.
                                if (focused) focus.moveFocus(FocusDirection.Previous)
                                draft.showMore()
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .onFocusChanged { focused = it.isFocused }) {
                                Reading(Labels.more[language])
                            }
                        }
                    }
                }
                item("local") {
                    Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (compact) Masthead(language, switchLanguage)
                        controls()
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchCount(language: Language, shown: Int, total: Int) {
    Reading(Labels.areaCount(shown, total)[language],
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = muted, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun SearchField(
    draft: PickerDraft,
    input: FocusRequester,
    edit: (TextFieldValue) -> Unit,
    reveal: () -> Unit,
) {
    val language = draft.language
    val restoreFocus = remember { draft.focused }
    var editing by remember { mutableStateOf(false) }
    // Do not let the editor's final blur on disposal overwrite the next window's intent.
    LaunchedEffect(input) { if (restoreFocus) input.requestFocus() }
    LaunchedEffect(editing) { draft.focused = editing }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun search() {
        draft.focused = false
        focus.clearFocus()
        keyboard?.hide()
        reveal()
    }
    OutlinedTextField(value = draft.field, onValueChange = edit,
        label = { Reading(Labels.search[language]) }, singleLine = true,
        leadingIcon = {
            Canvas(Modifier.size(22.dp)) {
                val r = size.width * 0.34f
                drawCircle(accent, r, Offset(r * 1.2f, r * 1.2f), style = Stroke(2.dp.toPx()))
                drawLine(accent, Offset(r * 1.9f, r * 1.9f), Offset(size.width, size.height), 2.dp.toPx())
            }
        },
        trailingIcon = if (draft.query.isEmpty()) null else {
            {
                IconButton(onClick = {
                    edit(TextFieldValue())
                    input.requestFocus()
                    keyboard?.show()
                }, modifier = Modifier.semantics { contentDescription = Labels.clearSearch[language] }) {
                    Canvas(Modifier.size(18.dp)) {
                        val stroke = 2.dp.toPx()
                        drawLine(muted, Offset.Zero, Offset(size.width, size.height), stroke)
                        drawLine(muted, Offset(size.width, 0f), Offset(0f, size.height), stroke)
                    }
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { search() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().focusRequester(input)
            .onFocusChanged { editing = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) search()
                true
            })
}

/** A decorative landscape only on the empty picker, before any conditions are known. */
@Composable
private fun NorthernSky() {
    Canvas(Modifier.fillMaxWidth().height(176.dp).clip(rounded)) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(ink, Color(0xFF267782), Color(0xFFA1E5CD))))
        for (i in 1..38) drawCircle(Color.White.copy(alpha = 0.6f), (i % 3 + 1) * 0.35.dp.toPx(),
            Offset((i * 67 % 101) / 101f * w, (i * i % 47) / 100f * h))
        val glow = Path().apply {
            moveTo(0f, h * 0.32f)
            cubicTo(w * 0.31f, -h * 0.1f, w * 0.45f, h * 0.67f, w, h * 0.05f)
            lineTo(w, 0f)
            lineTo(0f, 0f)
            close()
        }
        drawPath(glow, Brush.verticalGradient(listOf(Color.Transparent, Color(0x664EFACA)), endY = h * 0.43f))
        drawCircle(Color(0xFFFFE5B7), h * 0.13f, Offset(w * 0.76f, h * 0.40f))
        fun ridge(color: Color, vararg points: Pair<Int, Int>) {
            val path = Path().apply {
                moveTo(0f, h)
                for ((x, y) in points) lineTo(x * w / 100, y * h / 100)
                lineTo(w, h)
                close()
            }
            drawPath(path, color)
        }
        ridge(Color(0xFF529097), 0 to 61, 14 to 40, 26 to 61, 38 to 32, 50 to 59,
            56 to 49, 68 to 65, 86 to 42, 100 to 67)
        ridge(Color(0xFF1D5966), 0 to 55, 25 to 76, 51 to 54, 72 to 72, 100 to 53)
        ridge(ink, 0 to 71, 20 to 83, 54 to 91, 77 to 84, 100 to 72)
        for (i in 0..36) {
            val x = w * i / 36
            val y = h * (0.91f - kotlin.math.abs(i - 18) * 0.010f)
            val tree = h * (0.025f + (i * 7 % 11) * 0.012f)
            val pine = Path().apply {
                moveTo(x, y - tree)
                lineTo(x + tree * 0.34f, h)
                lineTo(x - tree * 0.34f, h)
                close()
            }
            drawPath(pine, ink)
        }
    }
}

@Composable
private fun ConditionsPanel(place: Place, language: Language, forecast: Forecast?) {
    val wash = Brush.linearGradient(listOf(ink, Color(0xFF075C60)))
    Column(Modifier.fillMaxWidth().clip(rounded).background(wash).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Reading(place.label(language), color = Color.White, style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold)
        if (forecast != null) {
            val conditions = forecast.conditions
            val light = Color(0xFFC1EBE6)
            Reading(Labels.current[language], color = light)
            val temperature = conditions?.reading(language)
            if (temperature != null) {
                Reading(temperature, color = Color.White, fontSize = 48.sp, lineHeight = 54.sp,
                    fontWeight = FontWeight.Bold)
            } else Reading(Labels.temperatureMissing[language], color = Color.White)
            conditions?.description?.let { Reading(it, color = Color.White, style = MaterialTheme.typography.titleLarge) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.25f))
            val observed = conditions?.observedAt?.let { place.localStamp(it) } ?: Labels.missingTime[language]
            Reading("${Labels.observed[language]}  $observed", color = light, style = MaterialTheme.typography.bodyMedium)
            val origin = if (language == Language.FR && forecast.credit.originator == ECCC)
                "Environnement et Changement climatique Canada" else forecast.credit.originator
            Reading("${Labels.source[language]}  ·  $origin", color = light,
                style = MaterialTheme.typography.bodyMedium)
            forecast.credit.licenceFor(language)?.let { address ->
                val handler = LocalUriHandler.current
                var failed by remember(address) { mutableStateOf(false) }
                TextButton(onClick = {
                    failed = runCatching { handler.openUri(address) }.isFailure
                }) {
                    Reading(Labels.licence[language], color = light, fontWeight = FontWeight.Bold)
                }
                SelectionContainer {
                    Reading(address, color = light, style = MaterialTheme.typography.bodySmall)
                }
                if (failed) Reading(Labels.openFailed[language], color = Color.White)
            }
        }
    }
}

// The display checks inspect text after Compose has measured it, including off-screen paragraphs.
internal val LocalTextMeasurement = staticCompositionLocalOf<((TextLayoutResult) -> Unit)?> { null }

@Composable
internal fun Reading(
    value: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(value, modifier, color = color, fontWeight = fontWeight, fontSize = fontSize,
        lineHeight = lineHeight, style = style, onTextLayout = LocalTextMeasurement.current)
}

@Composable
private fun Alerts(place: Place, language: Language, status: WarningStatus, loading: Boolean) {
    val active = status is WarningStatus.Active
    val lastCheck = when (status) {
        is WarningStatus.Active -> status.checkedAt
        is WarningStatus.NoneReported -> status.checkedAt
        is WarningStatus.Outdated -> status.lastCheckedAt
        WarningStatus.Unavailable -> null
    }
    val title = when (status) {
        is WarningStatus.Active -> Labels.alerts
        is WarningStatus.NoneReported -> Labels.noAlerts
        is WarningStatus.Outdated -> Labels.oldAlerts
        WarningStatus.Unavailable -> if (loading) Labels.checking else Labels.unknownAlerts
    }
    Surface(shape = rounded, modifier = Modifier.fillMaxWidth(),
        color = if (active) Color(0xFFFFEBC7) else Color.White, contentColor = ink) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Reading(title[language], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (lastCheck != null) {
                Reading("${Labels.checked[language]}  ${place.localStamp(lastCheck)}",
                    color = muted, style = MaterialTheme.typography.bodyMedium)
            }
            if (status is WarningStatus.Active) {
                if (status.checkFailed) Reading(Labels.failedCheck[language], fontWeight = FontWeight.Bold)
                for (notice in status.notices) key(notice.id, notice.issuedAt) {
                    var expanded by remember { mutableStateOf(true) }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color(0xFFE6C891))
                    Reading(notice.headline, color = Color(0xFF803409), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    notice.riskLevel?.let { level ->
                        Reading("${Labels.risk[language]} · $level", fontWeight = FontWeight.Bold)
                    }
                    Reading(notice.affectedArea, fontWeight = FontWeight.SemiBold)
                    Reading(notice.authority, style = MaterialTheme.typography.bodyMedium)
                    notice.issuedAt?.let {
                        Reading("${Labels.issued[language]}  ${place.localStamp(it)}",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    notice.expiresAt?.let {
                        Reading("${Labels.expires[language]}  ${place.localStamp(it)}",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { expanded = !expanded }) {
                        Reading((if (expanded) Labels.hideText else Labels.showText)[language])
                    }
                    if (expanded) Reading(notice.text)
                }
            }
        }
    }
}
