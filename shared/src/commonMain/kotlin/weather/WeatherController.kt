package weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.offsetAt
import kotlin.time.Instant

internal fun Place.label(language: Language) = "${names[language]}, $provinceOrTerritory"

internal fun Place.localStamp(time: Instant): String {
    val local = localTime(time)
    val clock = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    val offset = zoneAt(time).offsetAt(time).toString().removeSuffix("Z")
    return "${local.date}  ·  $clock UTC$offset"
}

internal fun Conditions.reading(language: Language): String? {
    val value = temperatureCelsius ?: return null
    val number = if (value == 0.0) "0" else value.toString().removeSuffix(".0")
    return (if (language == Language.FR) number.replace('.', ',') else number) + " °C"
}

/** Confined to the UI dispatcher. Editing search text never calls the reader. */
internal class WeatherController(
    private val forecast: FetchForecast,
    internal val now: Now,
    private val warnings: FetchWarnings = { WarningStatus.Unavailable },
    private val onAccepted: suspend (Download) -> Unit = {},
    internal val local: LocalWeather? = null,
) {
    private val model = MutableStateFlow(WeatherState())
    val states = model.asStateFlow()
    private var state: WeatherState
        get() = model.value
        set(value) { model.value = value }

    private var revision = 0L
    private var clearing = false

    suspend fun restore() {
        val ticket = revision
        val saved = local?.restore() ?: return
        if (ticket == revision && state.selection == null) select(saved.selection)
    }

    suspend fun remember() {
        val choice = state.selection ?: return
        local?.remember(SavedArea(choice, state.latest))
    }

    fun select(selection: Selection?) {
        if (clearing) return
        if (selection != null && canadianCatalogue.select(selection.site) == null) return
        if (selection == state.selection) return
        revision++
        val report = local?.state?.value?.area?.takeIf { it.selection == selection }?.latest
        state = WeatherState(selection = selection, latest = report, cached = report != null,
            lastRequest = state.lastRequest)
    }

    fun attempted(details: RequestDetails) {
        if (state.loading && details.selection == state.selection) state = state.copy(lastRequest = details)
    }

    suspend fun clear(erase: ClearLocalData = { local?.erase() }) {
        if (clearing) return
        clearing = true
        // Invalidate both operations before suspending in the storage adapter.
        revision++
        state = WeatherState()
        try {
            erase()
        } finally {
            clearing = false
        }
    }

    suspend fun refresh() {
        val selection = state.selection ?: return
        if (state.loading) return
        val ticket = ++revision
        state = state.copy(lastAttemptAt = now(), loading = true, error = null)
        try {
            // A warning check may finish before a cached forecast has been replaced.
            var pendingNone: WarningStatus.NoneReported? = null
            coroutineScope {
                launch {
                    if (ticket != revision) return@launch
                    val result = try {
                        forecast(selection)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Result.failure(failure)
                    }
                    currentCoroutineContext().ensureActive()
                    if (ticket != revision) return@launch
                    val report = result.getOrNull()
                    if (report != null && report.usableFor(selection)) {
                        val download = Download(report, now())
                        state = state.copy(latest = download, cached = false,
                            warnings = pendingNone?.currentAt(now()) ?: state.warnings)
                        local?.cache(download)
                        if (ticket == revision) onAccepted(download)
                    } else {
                        val error = (result.exceptionOrNull() as? WeatherRequestException)?.error
                        val warnings = state.warnings
                        state = state.copy(error = error ?: WeatherError.INVALID_RESPONSE,
                            cached = state.latest != null,
                            warnings = if (warnings is WarningStatus.NoneReported && state.latest != null)
                                WarningStatus.Unavailable else warnings)
                    }
                }
                launch {
                    if (ticket != revision) return@launch
                    val result = try {
                        warnings(selection)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        WarningStatus.Unavailable
                    }
                    currentCoroutineContext().ensureActive()
                    if (ticket != revision) return@launch
                    if (result is WarningStatus.NoneReported && result.selection == selection && state.cached) {
                        pendingNone = result
                    }
                    val matches = when (result) {
                        is WarningStatus.Active -> result.selection == selection
                        is WarningStatus.NoneReported -> result.selection == selection && !state.cached
                        else -> true
                    }
                    state = state.copy(warnings = if (matches) result.currentAt(now()) else WarningStatus.Unavailable)
                }
            }
        } finally {
            if (ticket == revision) state = state.copy(loading = false)
        }
    }
}
