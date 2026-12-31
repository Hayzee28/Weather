package weather

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal expect fun recordDisplay(message: String)

internal class DisplayFile : LocalFile {
    var data: String? = null
    var failRead = false
    var weatherRequests = 0
    override suspend fun read(): String? {
        check(!failRead)
        return data
    }
    override suspend fun replace(contents: String) { data = contents }
    override suspend fun erase() { data = null }
}

private enum class Scenario(val site: String, val language: Language, val city: String) {
    MONTREAL("s0000635", Language.FR, "qc-147"),
    VANCOUVER("s0000141", Language.EN, "bc-74"),
    OTTAWA("s0000430", Language.EN, "on-118"),
    STALE("s0000430", Language.EN, "on-118"),
    FAILED("s0000635", Language.FR, "qc-147"),
    REPLACE_EN("s0000430", Language.EN, "on-118"),
    REPLACE_FR("s0000141", Language.FR, "bc-74"),
    RETRY_EN("s0000430", Language.EN, "on-118"),
    RETRY_FR("s0000635", Language.FR, "qc-147"),
    CACHED_EN("s0000430", Language.EN, "on-118"),
    CACHED_FR("s0000635", Language.FR, "qc-147");

    val replacing get() = this == REPLACE_EN || this == REPLACE_FR
    val retrying get() = this == RETRY_EN || this == RETRY_FR
    val cached get() = this == CACHED_EN || this == CACHED_FR
    val choice get() = Selection(SiteId("ECCC", site), language)

    fun controller(file: DisplayFile): WeatherController {
        val time = when (this) {
            MONTREAL, FAILED, RETRY_FR, CACHED_FR -> "2026-12-27T15:37:50Z"
            STALE -> "2026-12-27T16:25:00Z"
            else -> "2026-12-27T16:12:12Z"
        }
        lateinit var controller: WeatherController
        val reader = EcccReader({ url ->
            file.weatherRequests++
            val sample = if ("weather-alerts" in url) when (this) {
                MONTREAL, RETRY_FR, CACHED_FR -> "montreal-alerts"
                VANCOUVER, REPLACE_FR -> "vancouver-alerts"
                FAILED -> throw WeatherRequestException(WeatherError.TIMEOUT)
                else -> "ottawa-alerts"
            } else city
            ecccSamples.getValue("$sample.json")
        }, { Instant.parse(time) }, { controller.attempted(it) })
        controller = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings,
            local = LocalWeather(file))
        return controller
    }

    suspend fun prepare(file: DisplayFile): WeatherController {
        if (replacing) {
            val other = if (language == Language.EN) MONTREAL else OTTAWA
            LocalWeather(file).remember(SavedArea(other.choice))
        }
        if (cached || retrying) {
            val seed = controller(file)
            seed.select(choice)
            seed.refresh()
            seed.remember()
            check(file.data != null)
        }
        file.failRead = retrying
        val app = controller(file)
        app.restore()
        app.select(choice)
        if (!cached && !retrying) app.refresh()
        return app
    }

    suspend fun exercise(app: WeatherController, file: DisplayFile, measured: Measurements) {
        if (retrying) {
            file.failRead = false
            app.restore()
            check(app.states.value.cached)
        } else if (!cached) {
            app.remember()
        }
        val cold = controller(file)
        cold.restore()
        check(cold.states.value.selection == choice && cold.states.value.lastRequest == null)
        val record = checkNotNull(file.data)
        check(listOf("api.weather.gc.ca", "lastRequest", "attemptedAt", "destination", "purpose").none { it in record })
        measured.verifyEarlierArea(this, app)
        app.clear()
        check(file.data == null && app.states.value == WeatherState())
    }
}

private class Measurements {
    val text = mutableSetOf<String>()
    private val overflow = mutableSetOf<String>()
    val warnings = WarningMeasurements()
    private val byNotice = mutableMapOf<String, MutableSet<String>>()

    fun measureNotice(id: String, value: String) {
        byNotice.getOrPut(id) { mutableSetOf() }.add(value)
    }

    fun verifySources(state: WeatherState) {
        val language = checkNotNull(state.selection).language
        val issuer = if (language == Language.FR) "Environnement et Changement climatique Canada" else ECCC
        check("${Labels.source[language]}  ·  $issuer" in text) { "Incorrect conditions credit" }
        val active = state.warnings as? WarningStatus.Active ?: return
        for (notice in active.notices) {
            val section = byNotice.getValue(notice.id)
            check(issuer in section && (language != Language.FR || ECCC !in section)) {
                "Incorrect bulletin issuer for ${notice.id} in $language"
            }
            check(notice.headline in section && notice.affectedArea in section && notice.text in section)
            notice.riskLevel?.let { check("${Labels.risk[language]} · $it" in section) }
        }
    }

    private val disclosures = mutableMapOf<String, () -> Unit>()

    fun register(label: String, toggle: () -> Unit) { disclosures[label] = toggle }

    suspend fun open(label: String) {
        check(label in text)
        checkNotNull(disclosures.remove(label)).invoke()
        repeat(3) { withFrameNanos { } }
    }

    suspend fun verifyOutlook(scenario: Scenario, forecast: Forecast, time: Instant) {
        val place = checkNotNull(canadianCatalogue.select(forecast.selection.site))
        val outlook = forecast.localOutlook(place, time)
        val language = forecast.selection.language
        check(outlook.current.isNotEmpty() && outlook.current.all { it.label in text && it.text in text })
        check(outlook.later.isNotEmpty() && outlook.later.none { it.label in text })
        val issued = place.localStamp(checkNotNull(forecast.issuedAt), seconds = true)
        open(showOutlook[language])
        withTimeout(5_000) {
            while (hideOutlook[language] !in text || "${Labels.issued[language]}  $issued" !in text ||
                outlook.later.any { it.label !in text || it.text !in text }) withFrameNanos { }
        }
        verifyFit(scenario)
        open(hideOutlook[language])
        check(showOutlook[language] in disclosures)
    }

    fun measure(layout: TextLayoutResult) {
        val value = layout.layoutInput.text.text
        text.add(value)
        if (layout.hasVisualOverflow) overflow.add(value)
    }

    suspend fun verifyEarlierArea(scenario: Scenario, app: WeatherController) {
        // Keep the expanded inspector open across a real selection change in each language.
        val next = when (scenario) {
            Scenario.FAILED -> Scenario.OTTAWA
            Scenario.OTTAWA -> Scenario.MONTREAL
            else -> return
        }
        val request = checkNotNull(app.states.value.lastRequest)
        app.select(next.choice)
        val expected = RequestSummary(request, next.choice.site, next.language).area
        withTimeout(5_000) {
            while (expected !in text) withFrameNanos { }
        }
        check(overflow.isEmpty() && app.states.value.lastRequest == request)
    }

    fun verifyFit(scenario: Scenario) {
        check(overflow.isEmpty()) { "Text overflow on $scenario" }
    }

    fun verify(scenario: Scenario, state: WeatherState) {
        val language = scenario.language
        check(LocalLabels.clear[language] in text)
        val offline = when {
            scenario.retrying -> OfflineStatus.UNKNOWN
            scenario.cached -> OfflineStatus.CURRENT
            scenario.replacing -> OfflineStatus.AREA_ONLY
            else -> OfflineStatus.SESSION
        }
        check(offline.label[language] in text)
        if (scenario.cached) {
            check("${LocalLabels.saved[language]} · ${scenario.choice.savedLabel(language)}" in text)
            check(LocalLabels.saveForecast[language] !in text)
        }
        check(requestNotice[language] in text)
        if (scenario.retrying) {
            check(Labels.retryRead[language] in text && StorageProblem.READ.message()[language] in text)
            check(LocalLabels.save[language] !in text && LocalLabels.replace[language] !in text)
            return
        }
        if (scenario.cached) {
            check(state.cached && state.lastRequest == null)
            check(text.any { it.startsWith(LocalLabels.cached[language]) })
        } else {
            val save = if (scenario.replacing) LocalLabels.replace else LocalLabels.save
            check(save[language] in text)
            val request = checkNotNull(state.lastRequest)
            val summary = RequestSummary(request, state.selection?.site, language)
            check(LocalLabels.hide[language] in text && request.destination in text)
            check(summary.area in text && summary.purpose in text)
            for (part in listOf(summary.host, summary.localTime, summary.siteCode, summary.displayLanguage)) {
                check(text.any { it.endsWith(" · $part") })
            }
            check("UTC · ${request.attemptedAt}" in text)
        }
        val report = checkNotNull(state.latest)
        val forecast = report.forecast
        val place = checkNotNull(canadianCatalogue.select(forecast.selection.site))
        val observed = place.localStamp(checkNotNull(forecast.conditions?.observedAt))
        check("${Labels.observed[language]}  $observed" in text)
        val expectedAge = when (scenario) {
            Scenario.MONTREAL, Scenario.FAILED, Scenario.CACHED_FR -> "37 min"
            Scenario.STALE -> "1 h 25 min"
            Scenario.VANCOUVER, Scenario.REPLACE_FR -> "58 min"
            else -> "1 h 12 min"
        }
        check("${Labels.observationAge[language]} · $expectedAge" in text) { "Wrong observation age on $scenario" }
        check("${Labels.issued[language]}  ${place.localStamp(checkNotNull(forecast.issuedAt), seconds = true)}" in text)
        check("${LocalLabels.received[language]} · ${place.localStamp(report.downloadedAt, seconds = true)}" in text)
        if (scenario.cached) check(text.none { it.startsWith(LocalLabels.attempt[language]) })
        else check("${LocalLabels.attempt[language]} · ${place.localStamp(checkNotNull(state.lastAttemptAt), seconds = true)}" in text)
        val expected = when (scenario) {
            Scenario.MONTREAL -> listOf("Montréal, QC", "2 °C", "Généralement nuageux", "10:00 UTC-05:00",
                "05:00:00 UTC-05:00", "Aujourd'hui", "Ce soir et cette nuit", "secteur de l'île de Montréal", "02:50 UTC-05:00",
                "18:50 UTC-05:00", "bulletin météorologique spécial")
            Scenario.VANCOUVER -> listOf("Vancouver, BC", "6.5 °C", "Cloudy", "08:14 UTC-07:00",
                "05:00:00 UTC-07:00", "coastal flooding warning", "Risk level · yellow",
                "Coastline of Metro Vancouver incl. Vancouver and Musqueam FN", "05:08 UTC-07:00", "21:08 UTC-07:00")
            Scenario.OTTAWA -> listOf("Ottawa, ON", "0.1 °C", "Partly Cloudy", "10:00 UTC-05:00",
                "05:00:00 UTC-05:00", "No alerts reported")
            Scenario.STALE -> listOf("Ottawa, ON", "Alert information is out of date")
            Scenario.FAILED -> listOf("Montréal, QC", "2 °C", "Généralement nuageux", "Alertes indisponibles")
            Scenario.REPLACE_FR -> listOf("Niveau de risque · jaune", "avertissement de submersion côtière",
                LocalLabels.saved[Language.FR])
            else -> listOf(LocalLabels.saved[language])
        }
        val lang = forecast.selection.language
        verifySources(state)
        for (value in expected + checkNotNull(forecast.credit.licenceFor(lang))) {
            check(text.any { value in it }) { "Missing $value on $scenario" }
        }
        if (scenario != Scenario.OTTAWA && scenario != Scenario.REPLACE_EN) check("No alerts reported" !in text)
    }
}

private suspend fun verifyWarningConflict(sample: WeatherState, render: suspend (WeatherController) -> Measurements) {
    val download = checkNotNull(sample.latest)
    val single = sample.warnings as WarningStatus.Active
    val language = single.selection.language
    val original = single.notices.single()
    var time = download.downloadedAt
    val expiry = time + 1.minutes
    val extra = original.copy(id = "123_fea1-953", headline = "Alerte de test", expiresAt = expiry)
    val both = single.copy(notices = listOf(original, extra))
    var reply = both
    val app = WeatherController({ Result.success(download.forecast) }, { time }, { reply },
        local = LocalWeather(DisplayFile()))
    app.select(single.selection)
    app.refresh()
    reply = single
    app.refresh()

    val failed = render(app).text
    check(original.headline in failed && extra.headline in failed && Labels.failedCheck[language] in failed &&
        Labels.noAlerts[language] !in failed) { "Missing warnings or failed check after equal-time conflict" }

    time = expiry
    app.ageWarnings(time)
    val remaining = render(app).text
    check(original.headline in remaining && extra.headline !in remaining && Labels.failedCheck[language] in remaining &&
        Labels.noAlerts[language] !in remaining) { "Incorrect warnings after individual expiry" }

    time = single.checkedAt + 10.minutes
    app.ageWarnings(time)
    val expired = render(app).text
    check(original.headline !in expired && extra.headline !in expired && Labels.failedCheck[language] !in expired &&
        Labels.oldAlerts[language] in expired && Labels.noAlerts[language] !in expired) { "Incorrect expired check" }
}

/** Driven by the native launcher. Use the same private-storage entry point as the app. */
@Composable
fun WeatherScreen(local: LocalWeather) {
    val session = remember(local) { WeatherSession(local) }
    DisposableEffect(session) { onDispose { session.close() } }
    WeatherScreen(session)
}

@Composable
private fun MeasureLayouts() {
    val cases = remember { listOf(360, 800, null).flatMap { width -> Scenario.entries.map { width to it } } }
    var index by remember { mutableIntStateOf(0) }
    val (width, scenario) = cases[index]
    key(index) {
        val file = remember { DisplayFile() }
        var prepared by remember { mutableStateOf<WeatherController?>(null) }
        var measured by remember { mutableStateOf(Measurements()) }
        BoxWithConstraints {
            val density = if (width == null) LocalDensity.current
                else Density(constraints.maxWidth.toFloat() / width, 1.5f)
            // Exercise the real disclosure focus targets with a keyboard on touch simulators.
            val platform = LocalInputModeManager.current
            val keyboard = remember(platform) {
                object : InputModeManager by platform {
                    override val inputMode = InputMode.Keyboard
                }
            }
            CompositionLocalProvider(LocalDensity provides density, LocalTextMeasurement provides measured::measure,
                LocalInputModeManager provides keyboard,
                LocalWarningLayoutCheck provides measured.warnings,
                LocalNoticeMeasurement provides measured::measureNotice,
                LocalDisclosureCheck provides measured::register, LocalRequestDetailsExpanded provides true) {
                prepared?.let { app ->
                    val session = remember(app) { WeatherSession(checkNotNull(app.local), app) }
                    DisposableEffect(session) { onDispose { session.close() } }
                    key(measured) { SessionContent(session) }
                }
            }
        }
        LaunchedEffect(Unit) {
            try {
                suspend fun render(app: WeatherController): Measurements {
                    // Re-measure even unchanged headlines and discard text from the previous state.
                    measured = Measurements()
                    prepared = app
                    withFrameNanos { }
                    withFrameNanos { }
                    delay(500)
                    measured.verifyFit(scenario)
                    return measured
                }
                val controller = scenario.prepare(file)
                val requests = file.weatherRequests
                val original = file.data
                val ui = render(controller)
                val state = controller.states.value
                state.latest?.let { report ->
                    val lang = scenario.language
                    val url = checkNotNull(report.forecast.credit.licenceFor(lang))
                    ui.verifyOutlook(scenario, report.forecast, controller.now())
                    val action = when (scenario) {
                        Scenario.FAILED, Scenario.STALE -> Labels.retryWeather
                        else -> Labels.refresh
                    }
                    check(action[lang] in ui.text && Labels.change[lang] in ui.text) { "Wrong weather action on $scenario" }
                    check(ui.text.any { it.startsWith(Labels.source[lang]) })
                    check(url !in ui.text && Labels.licence[lang] !in ui.text)
                    check(ui.text.none { it.startsWith(LocalLabels.received[lang]) })
                    ui.open(Labels.detailsLicence[lang])
                    check(Labels.hideDetails[lang] in ui.text && url in ui.text)
                    check(controller.states.value == state)
                }
                val active = state.warnings as? WarningStatus.Active
                if (active != null) {
                    val notice = active.notices.single()
                    check(notice.headline in ui.text && notice.text !in ui.text)
                    ui.warnings.openOriginal(state)
                    check(notice.text in ui.text)
                }
                check(file.data == original)
                check(file.weatherRequests == requests) { "Viewing details requested weather on $scenario" }
                ui.verifyFit(scenario)
                ui.verify(scenario, state)
                if (scenario == Scenario.VANCOUVER || scenario == Scenario.REPLACE_FR) {
                    exerciseBulletins(state) { app ->
                        val screen = render(app)
                        screen.open(Labels.detailsLicence[scenario.language])
                        screen.warnings
                    }
                    measured.verifyFit(scenario)
                }
                if (scenario == Scenario.MONTREAL) {
                    verifyWarningConflict(controller.states.value, ::render)
                    // Vancouver is already exercised in English and French by VANCOUVER and REPLACE_FR.
                    val english = scenario.controller(DisplayFile())
                    english.select(scenario.choice.copy(language = Language.EN))
                    english.refresh()
                    check(english.states.value.warnings is WarningStatus.Active)
                    val en = render(english)
                    en.warnings.openOriginal(english.states.value)
                    en.verifyFit(scenario)
                    en.verifySources(english.states.value)
                }
                scenario.exercise(controller, file, ui)
                check(requests == file.weatherRequests)
                val layout = if (width == null) "native" else "$width dp 150%"
                recordDisplay("PASS $layout $scenario")
                if (index < cases.lastIndex) index++ else recordDisplay("DISPLAY PASS ${cases.size}/${cases.size}")
            } catch (failure: Exception) {
                // Exception messages can contain remote URLs. Report only the case and failure type.
                recordDisplay("DISPLAY FAILED $width $scenario ${failure::class.simpleName}")
            }
        }
    }
}

@Composable
fun WeatherScreen(session: WeatherSession) {
    if (readyForLayouts(session) && startupChecked()) MeasureLayouts()
}

// The Android activity retains the same production session while this test transport stalls.
@Composable
internal expect fun readyForLayouts(session: WeatherSession): Boolean

internal object StartupRead {
    var calls = 0
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
}

// Keep the real private file and hold one replacement across Activity recreation.
fun localWeather(directory: String?): LocalWeather {
    val disk = PrivateWeatherFile(directory)
    return LocalWeather(object : LocalFile by disk {
        override suspend fun read(): String? {
            StartupRead.calls++
            StartupRead.started.complete(Unit)
            StartupRead.release.await()
            return disk.read()
        }

        override suspend fun replace(contents: String) {
            val replies = PendingRequest.current
            if (replies.holdWrite) {
                replies.writing.complete(Unit)
                replies.finishWrite.await()
            }
            disk.replace(contents)
        }

        override suspend fun erase() {
            val replies = PendingRequest.current
            if (replies.holdErase && ++replies.erases == 1) {
                replies.erasing.complete(Unit)
                replies.finishErase.await()
                error("Simulated deletion failure")
            }
            disk.erase()
        }
    })
}

internal class PendingRequest(var time: Instant, val holdWrite: Boolean = false) {
    companion object {
        var current = PendingRequest(Instant.parse("2026-12-27T15:37:50Z"))
    }
    var holdErase = false
    var erases = 0
    val erasing = CompletableDeferred<Unit>()
    val finishErase = CompletableDeferred<Unit>()
    val writing = CompletableDeferred<Unit>()
    val finishWrite = CompletableDeferred<Unit>()
    lateinit var warningJob: Job
    val forecastStarted = CompletableDeferred<Unit>()
    val warningStarted = CompletableDeferred<Unit>()
    val releaseForecast = CompletableDeferred<Unit>()
    val releaseWarnings = CompletableDeferred<Unit>()
    lateinit var forecastJob: Job
    var calls = 0
    var warningCalls = 0

    suspend fun reply(url: String): String {
        if (url.startsWith("$ALERT_ITEMS?")) {
            warningCalls++
            warningJob = currentCoroutineContext().job
            warningStarted.complete(Unit)
            releaseWarnings.await()
            return ecccSamples.getValue("montreal-alerts.json")
        }
        calls++
        forecastJob = currentCoroutineContext().job
        forecastStarted.complete(Unit)
        releaseForecast.await()
        return ecccSamples.getValue("qc-147.json")
    }
}

internal fun windowController(local: LocalWeather): WeatherController {
    val reader = EcccReader({ PendingRequest.current.reply(it) }, { PendingRequest.current.time })
    return WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
}
