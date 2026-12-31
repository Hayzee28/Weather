package weather

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Instant

private val ink = Color(0xFF103042)
private val accent = Color(0xFF006B63)
private val mist = Color(0xFFF0F6F6)
private val muted = Color(0xFF435F6A)
private val rounded = RoundedCornerShape(22.dp)
private val palette = lightColorScheme(primary = accent, background = mist, surface = Color.White,
    onSurface = ink, onBackground = ink, onSurfaceVariant = muted)

@Composable
internal expect fun PickerBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
internal fun SessionContent(session: WeatherSession, startupFocus: FocusRequester? = null) {
    val controller = session.controller
    val state by controller.states.collectAsState()
    val removal = controller.clearStatus.collectAsState().value
    val draft by controller.draft.collectAsState()
    val language = draft?.language ?: state.selection?.language ?: Language.EN
    val focus = LocalFocusManager.current
    val returnToForecast = {
        focus.clearFocus()
        controller.cancelArea()
    }
    PickerBackHandler(draft != null && state.selection != null, returnToForecast)
    var reset by remember { mutableIntStateOf(0) }
    val onClear = {
        reset++
        focus.clearFocus()
        session.clearLocalData(removal)
    }
    val selection = state.selection
    val place = selection?.let { canadianCatalogue.select(it.site) }
    // Sample immediately on return as well as on each tick. Never age a stored counter.
    val focused = LocalWindowInfo.current.isWindowFocused
    val now by produceState(controller.now(), controller, state.displayed, state.warnings, focused) {
        while (state.displayed != null || state.warnings != WarningStatus.Unavailable) {
            value = controller.now()
            controller.ageWarnings(value)
            delay(1000)
        }
    }
    val scroll = rememberScrollState()
    LaunchedEffect(selection, draft != null && selection != null, reset) {
        scroll.scrollTo(0)
    }
    MaterialTheme(colorScheme = palette) {
        Box(Modifier.fillMaxSize().background(mist).safeDrawingPadding().imePadding(), Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(scroll).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(if (place == null || draft != null) 16.dp else 10.dp),
            ) {
                if (removal is ClearStatus.Working) {
                    Clearing(removal.language)
                    return@Column
                }
                Masthead(language, startupFocus) {
                    val next = language.other
                    if (draft != null || selection == null) {
                        controller.editArea(AreaDraft(next, draft?.query.orEmpty()))
                    } else controller.select(selection.copy(language = next))
                }
                when (removal) {
                    is ClearStatus.Complete -> Cleared(removal.language)
                    is ClearStatus.Failed -> ClearControls(removal.language, retry = true, onClear = onClear)
                    else -> Unit
                }
                if (place == null || draft != null) {
                    if (place != null) {
                        OutlinedButton(onClick = returnToForecast, modifier = Modifier.heightIn(min = 48.dp)) {
                            Reading(Labels.backToReport[language])
                        }
                    }
                    OfflineControls(controller, language)
                    if (draft?.query.isNullOrBlank()) SavedAreaChoice(controller, language)
                    key(reset) {
                        AreaPicker(language, draft?.query.orEmpty(), { controller.editArea(AreaDraft(language, it)) }) {
                            controller.select(Selection(it.id, language))
                        }
                    }
                } else {
                    Reading(place.label(language), Modifier.semantics { heading() }, color = ink,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val action = state.weatherAction()
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            enabled = !state.loading,
                            onClick = session::requestWeather,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Reading(action[language])
                        }
                        OutlinedButton(onClick = controller::changeArea, modifier = Modifier.heightIn(min = 48.dp)) {
                            Reading(Labels.change[language])
                        }
                    }
                    state.error?.let { Reading(it.message()[language], color = MaterialTheme.colorScheme.error) }
                    RequestNotice(language)
                    SavedReportStatus(controller, language)
                    if (state.lastAttemptAt != null || state.displayed != null) {
                        Alerts(place, language, state.warnings.currentAt(now), state.warningProgress)
                        state.displayed?.let { report ->
                            if (state.latest == null) {
                                Reading(Labels.originalForecast[language], fontWeight = FontWeight.SemiBold)
                            }
                            ConditionsPanel(place, language, state, now)
                            LocalForecastPanel(place, language, report.forecast, now)
                        }
                        ForecastDetails(place, language, state)
                    }
                    OfflineControls(controller, language)
                }
                RequestInspector(state, language)
                if (removal == null) {
                    // A fresh window may share a file adapter that remembers a failed erase.
                    val storage by session.local.state.collectAsState()
                    ClearControls(language, retry = storage.problem == StorageProblem.ERASE, onClear = onClear)
                }
            }
        }
    }
}

@Composable
private fun LocalForecastPanel(place: Place, language: Language, forecast: Forecast, now: Instant) {
    val today = place.localTime(now).date
    val outlook = remember(forecast, today) { forecast.localOutlook(place, now) }
    Surface(shape = rounded, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Reading(Labels.forecast[language], style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            if (outlook.current.isEmpty()) Reading(Labels.noPeriods[language])
            for (period in outlook.current) ForecastEntry(period)
            if (outlook.later.isNotEmpty()) {
                var expanded by remember(forecast) { mutableStateOf(false) }
                OutlookButton(language, expanded) { expanded = !expanded }
                if (expanded) {
                    val issued = forecast.issuedAt?.let { place.localStamp(it, seconds = true) } ?: Labels.missingTime[language]
                    Reading("${Labels.issued[language]}  $issued", color = muted, style = MaterialTheme.typography.bodyMedium)
                    for (period in outlook.later) ForecastEntry(period)
                }
            }
        }
    }
}

@Composable
private fun ForecastEntry(period: ForecastPeriod) {
    HorizontalDivider(color = mist)
    Reading(period.label, color = accent, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold)
    Reading(period.text)
}

@Composable
private fun Masthead(language: Language, startupFocus: FocusRequester?, switch: () -> Unit) {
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
        val title = Modifier.weight(1f).semantics { heading() }
        val target = if (startupFocus == null) title else title.focusRequester(startupFocus).focusable()
        Reading(Labels.title[language], target, color = ink,
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = switch) { Reading(Labels.language[language]) }
    }
}

@Composable
private fun AreaPicker(language: Language, query: String, edit: (String) -> Unit, choose: (Place) -> Unit) {
    var limit by remember(query) { mutableStateOf(12) }
    val focus = LocalFocusManager.current
    val matches = remember(query) { canadianCatalogue.results(query) }
    Reading(Labels.choose[language], color = ink, fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.headlineLarge)
    OutlinedTextField(value = query, onValueChange = edit,
        label = { Reading(Labels.search[language]) }, singleLine = true,
        leadingIcon = {
            Canvas(Modifier.size(22.dp)) {
                val r = size.width * 0.34f
                drawCircle(accent, r, Offset(r * 1.2f, r * 1.2f), style = Stroke(2.dp.toPx()))
                drawLine(accent, Offset(r * 1.9f, r * 1.9f), Offset(size.width, size.height), 2.dp.toPx())
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth())
    when (matches) {
        SearchResult.EmptyQuery -> {
            Reading(Labels.hint[language], color = muted)
            NorthernSky()
        }
        SearchResult.NotListed -> Reading(Labels.notFound[language], color = muted)
        is SearchResult.Matches -> Surface(shape = rounded) {
            Column {
                for (entry in matches.entries.take(limit)) {
                    val place = entry.place
                    Column(Modifier.fillMaxWidth().clickable(enabled = place != null) {
                        focus.clearFocus()
                        if (place != null) choose(place)
                    }.padding(16.dp)) {
                        Reading(entry.label(language), fontWeight = FontWeight.SemiBold,
                            color = if (place == null) muted else ink)
                        if (place == null) Reading(Labels.unavailable[language], color = muted)
                    }
                    HorizontalDivider(color = mist)
                }
                if (matches.entries.size > limit) TextButton(
                    onClick = { limit += 12 }, modifier = Modifier.fillMaxWidth()
                ) { Reading(Labels.more[language]) }
            }
        }
    }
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
private fun ConditionsPanel(place: Place, language: Language, state: WeatherState, now: Instant) {
    val report = state.displayed ?: return
    val wash = Brush.linearGradient(listOf(ink, Color(0xFF075C60)))
    Column(Modifier.fillMaxWidth().clip(rounded).background(wash).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val conditions = report.forecast.conditions
        val light = Color(0xFFC1EBE6)
        val temperature = conditions?.reading(language)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (temperature != null) {
                Reading(temperature, color = Color.White, fontSize = 38.sp, lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold)
            } else Reading(Labels.temperatureMissing[language], color = Color.White)
            conditions?.description?.let {
                Reading(it, Modifier.align(Alignment.CenterVertically), color = Color.White,
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        val observed = conditions?.observedAt?.let { place.localStamp(it) } ?: Labels.missingTime[language]
        Reading("${Labels.observed[language]}  $observed", color = light, style = MaterialTheme.typography.bodyMedium)
        Reading("${Labels.observationAge[language]} · ${conditions.observationAge(now, language)}",
            color = light, style = MaterialTheme.typography.bodyMedium)
        val freshness = when {
            state.error != null -> LocalLabels.retained
            state.cached -> LocalLabels.cached
            else -> LocalLabels.downloaded
        }
        Reading("${freshness[language]} · ${report.ageText(now, language)}", color = light,
            style = MaterialTheme.typography.bodyMedium, fontWeight = if (state.cached) FontWeight.Bold else null)
    }
}

@Composable
private fun ForecastDetails(place: Place, language: Language, state: WeatherState) {
    val credit = state.displayed?.forecast?.credit
    val address = credit?.licenceFor(language)
    var open by remember(state.selection) { mutableStateOf(false) }
    Surface(shape = rounded, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (credit != null) {
                val origin = if (language == Language.FR && credit.originator == ECCC)
                    "Environnement et Changement climatique Canada" else credit.originator
                Reading("${Labels.source[language]}  ·  $origin", color = ink,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            val label = when {
                open -> Labels.hideDetails
                address != null -> Labels.detailsLicence
                else -> Labels.details
            }
            DisclosureButton(label[language]) { open = !open }
            if (open) {
                DownloadStatus(place, state)
                if (address != null) {
                    SelectionContainer {
                        Reading(address, color = ink, style = MaterialTheme.typography.bodyMedium)
                    }
                    val handler = LocalUriHandler.current
                    var failed by remember(address) { mutableStateOf(false) }
                    TextButton(onClick = {
                        failed = runCatching { handler.openUri(address) }.isFailure
                    }) { Reading(Labels.licence[language], fontWeight = FontWeight.Bold) }
                    if (failed) Reading(Labels.openFailed[language], color = MaterialTheme.colorScheme.error)
                }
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
private fun Alerts(place: Place, language: Language, status: WarningStatus, progress: RequestProgress) {
    val active = status is WarningStatus.Active
    val lastCheck = when (status) {
        is WarningStatus.Active -> status.checkedAt
        is WarningStatus.NoneReported -> status.checkedAt
        is WarningStatus.Outdated -> status.lastCheckedAt
        WarningStatus.Unavailable -> null
    }
    val progressText = when (progress) {
        RequestProgress.PENDING -> Labels.checking
        RequestProgress.VERIFYING -> Labels.verifying
        else -> null
    }
    val title = when (status) {
        is WarningStatus.Active -> Labels.alerts
        is WarningStatus.NoneReported -> Labels.noAlerts
        is WarningStatus.Outdated -> Labels.oldAlerts
        WarningStatus.Unavailable -> progressText ?: Labels.unknownAlerts
    }
    Surface(shape = rounded, modifier = Modifier.fillMaxWidth(),
        color = if (active) Color(0xFFFFEBC7) else Color.White, contentColor = ink) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Reading(title[language], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (progressText != null && status != WarningStatus.Unavailable) Reading(progressText[language])
            if (lastCheck != null) {
                Reading("${Labels.checked[language]}  ${place.localStamp(lastCheck)}",
                    color = muted, style = MaterialTheme.typography.bodyMedium)
            }
            if (status is WarningStatus.Active) {
                if (status.checkFailed) Reading(Labels.failedCheck[language], fontWeight = FontWeight.Bold)
                for (notice in status.notices) key(status.selection, notice.id, notice.issuedAt) {
                    var expanded by remember { mutableStateOf(false) }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color(0xFFE6C891))
                    if ((notice.language ?: status.selection.language) != language) {
                        Reading(Labels.originalWarning[language], fontWeight = FontWeight.SemiBold)
                    }
                    Reading(notice.headline, color = Color(0xFF803409), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    notice.riskLevel?.let { level ->
                        Reading("${Labels.risk[language]} · $level", fontWeight = FontWeight.Bold)
                    }
                    Reading(notice.affectedArea, fontWeight = FontWeight.SemiBold)
                    notice.expiresAt?.let {
                        Reading("${Labels.expires[language]}  ${place.localStamp(it)}",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    DisclosureButton((if (expanded) Labels.hideText else Labels.showText)[language]) {
                        expanded = !expanded
                    }
                    if (expanded) {
                        Reading(notice.authority, style = MaterialTheme.typography.bodyMedium)
                        notice.issuedAt?.let {
                            Reading("${Labels.issued[language]}  ${place.localStamp(it)}",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Reading(notice.text)
                    }
                }
            }
        }
    }
}

// The offline display build exercises the same callbacks as taps on the device.
internal val LocalDisclosureCheck = staticCompositionLocalOf<((String, () -> Unit) -> Unit)?> { null }

@Composable
private fun DisclosureButton(label: String, toggle: () -> Unit) {
    LocalDisclosureCheck.current?.let { register -> SideEffect { register(label, toggle) } }
    TextButton(onClick = toggle, modifier = Modifier.heightIn(min = 48.dp)) {
        Reading(label, fontWeight = FontWeight.Bold)
    }
}
