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

internal fun Place.localStamp(time: Instant, seconds: Boolean = false): String {
    val local = localTime(time)
    val clock = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    val offset = zoneAt(time).offsetAt(time).toString().removeSuffix("Z")
    val detail = if (seconds) ":${local.second.toString().padStart(2, '0')}" else ""
    return "${local.date}  ·  $clock$detail UTC$offset"
}

internal fun Conditions.reading(language: Language): String? {
    val value = temperatureCelsius ?: return null
    val number = if (value == 0.0) "0" else value.toString().removeSuffix(".0")
    return (if (language == Language.FR) number.replace('.', ',') else number) + " °C"
}

// Only one language and no warning evidence may reach the private file.
private fun Forecast.receivedAt(receipt: Instant) =
    Download(copy(warningHints = emptyList(), alternate = null), receipt)

internal fun WarningStatus.forSelection(choice: Selection): WarningStatus = when (this) {
    is WarningStatus.Active -> if (selection == choice ||
        alternate.map { it.id } != notices.map { it.id }) this
        else copy(selection = choice, notices = alternate, alternate = notices)
    is WarningStatus.NoneReported -> copy(selection = choice)
    else -> this
}

internal data class AreaDraft(val language: Language, val query: String = "")

internal sealed interface ClearStatus {
    val language: Language
    data class Working(override val language: Language) : ClearStatus
    data class Complete(override val language: Language) : ClearStatus
    // A fast retry can fail before observers see Working. Each failure needs a new button identity.
    class Failed(override val language: Language) : ClearStatus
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

    private val search = MutableStateFlow<AreaDraft?>(null)
    val draft = search.asStateFlow()

    fun changeArea() {
        val current = state.selection ?: return
        if (!clearing) search.value = AreaDraft(current.language)
    }

    fun editArea(draft: AreaDraft) {
        if (clearing || (search.value == null && state.selection != null)) return
        if (removal.value is ClearStatus.Complete) removal.value = null
        search.value = draft
    }

    fun cancelArea() {
        search.value = null
        ageWarnings(now())
    }

    private var revision = 0L
    private val removal = MutableStateFlow<ClearStatus?>(null)
    val clearStatus = removal.asStateFlow()
    private val clearing get() = removal.value is ClearStatus.Working
    private var lastWarningCheck: WarningCheck? = null

    suspend fun restore() {
        val ticket = revision
        val saved = local?.restore() ?: return
        if (ticket != revision || clearing) return
        if (state.selection == null && search.value == null) select(saved.selection)
        else reconcileSaved(saved)
    }

    private fun reconcileSaved(saved: SavedArea, explicit: Boolean = false) {
        if (clearing || state.selection != saved.selection) return
        val recovered = saved.latest ?: return
        val shown = if (explicit) state.latest else state.displayed
        // A live response always wins, including after a device clock correction.
        if (shown != null && (!state.cached || shown.downloadedAt >= recovered.downloadedAt)) return
        state = state.copy(latest = recovered, otherLanguage = null, cached = true,
            warnings = state.warnings.takeUnless { it is WarningStatus.NoneReported } ?: WarningStatus.Unavailable)
    }

    suspend fun remember(offer: SaveOffer? = local?.state?.value?.saveOffer(state)) {
        val storage = local ?: return
        if (offer == null || search.value != null || offer != storage.state.value.saveOffer(state)) return
        storage.remember(offer.target)
        storage.state.value.area?.let(::reconcileSaved)
    }

    fun chooseSaved(choice: Selection) {
        // A stale tap cannot reinstate an erased or replaced slot.
        val saved = local?.state?.value?.area?.takeIf { it.selection == choice } ?: return
        select(choice)
        if (state.latest == null) reconcileSaved(saved, explicit = true)
    }

    fun select(selection: Selection?) {
        if (clearing) return
        if (selection != null && canadianCatalogue.select(selection.site) == null) return
        if (removal.value is ClearStatus.Complete) removal.value = null
        search.value = null
        if (selection == state.selection) {
            ageWarnings(now())
            return
        }
        revision++
        val report = local?.state?.value?.area?.takeIf { it.selection == selection }?.latest
        if (selection != null && selection.site == state.selection?.site) {
            // The user superseded the old request, not the evidence already accepted for this site.
            ageWarnings(now())
            lastWarningCheck?.selectLanguage(selection)
            val useSaved = state.displayed == null && report != null
            state = state.copy(selection = selection, loading = false,
                forecastProgress = state.forecastProgress.settled(), warningProgress = state.warningProgress.settled(),
                latest = if (useSaved) report else state.otherLanguage,
                otherLanguage = state.latest, cached = useSaved || state.cached,
                warnings = state.warnings.forSelection(selection))
            return
        }
        lastWarningCheck = null
        state = WeatherState(selection = selection, latest = report, cached = report != null,
            lastRequest = state.lastRequest)
    }

    fun attempted(details: RequestDetails) {
        if (state.loading && details.selection == state.selection) state = state.copy(lastRequest = details)
    }

    suspend fun clear(erase: ClearLocalData = { local?.erase() }) {
        if (clearing) return
        // The notice is transient. It does not restore the erased language preference.
        val language = (removal.value as? ClearStatus.Failed)?.language
            ?: search.value?.language ?: state.selection?.language ?: Language.EN
        removal.value = ClearStatus.Working(language)
        // Invalidate both operations before suspending in the storage adapter.
        revision++
        lastWarningCheck = null
        search.value = null
        state = WeatherState()
        var erased = false
        try {
            erase()
            erased = local?.state?.value?.problem != StorageProblem.ERASE
        } finally {
            removal.value = if (erased) ClearStatus.Complete(language) else ClearStatus.Failed(language)
        }
    }

    // Retire expired evidence in state so a backward clock adjustment cannot revive it.
    fun ageWarnings(at: Instant) {
        val next = state.warnings.currentAt(at)
        lastWarningCheck?.age(at)
        if (next != state.warnings) state = state.copy(warnings = next)
    }

    private fun acceptWarnings(result: WarningStatus, report: Forecast? = null) {
        val time = now()
        val prior = state.warnings.currentAt(time) as? WarningStatus.Active
        val checked = when (result) {
            is WarningStatus.Active -> result.checkedAt.takeIf { result.selection == state.selection }
            is WarningStatus.NoneReported -> result.checkedAt.takeIf { result.selection == state.selection }
            is WarningStatus.Outdated -> result.lastCheckedAt
            WarningStatus.Unavailable -> null
        }
        val last = lastWarningCheck
        last?.age(time)
        val cityConflict = result is WarningStatus.NoneReported && listOfNotNull(report, report?.alternate).any { source ->
            source.warningHints.any { it.updated > result.checkedAt && it.expires > time }
        }
        val current = result.currentAt(time)
        val accepted = when {
            checked == null || current == WarningStatus.Unavailable || (last != null && checked < last.checkedAt) ->
                prior?.copy(checkFailed = true) ?: (current as? WarningStatus.Outdated ?: WarningStatus.Unavailable)
            last != null && checked == last.checkedAt -> last.reconcile(current)
            cityConflict || (current is WarningStatus.Outdated && prior != null) ->
                prior?.copy(checkFailed = true) ?: WarningStatus.Unavailable
            else -> {
                lastWarningCheck = WarningCheck(checked, current, time)
                current
            }
        }
        // A newer cancellation retires the old alert even if the forecast failed. Only show
        // a negative with a fresh, consistent forecast. Keep its evidence while it is hidden.
        val visible = if (accepted is WarningStatus.NoneReported && (report == null || cityConflict))
            WarningStatus.Unavailable else accepted
        val verified = visible is WarningStatus.NoneReported ||
            (visible is WarningStatus.Active && !visible.checkFailed)
        state = state.copy(warnings = visible.forSelection(checkNotNull(state.selection)),
            warningProgress = if (verified) RequestProgress.SUCCEEDED else RequestProgress.FAILED)
    }

    suspend fun refresh() {
        val selection = state.selection ?: return
        if (state.loading) return
        val ticket = ++revision
        ageWarnings(now())
        state = state.copy(lastAttemptAt = now(), loading = true, error = null,
            forecastProgress = RequestProgress.PENDING, warningProgress = RequestProgress.PENDING,
            warnings = state.warnings.takeUnless { it is WarningStatus.NoneReported } ?: WarningStatus.Unavailable)
        try {
            // Only publish a negative after both responses agree for this request.
            var pendingNone: WarningStatus.NoneReported? = null
            var acceptedReport: Forecast? = null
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
                    val receipt = now()
                    if (report != null && report.acceptableAt(selection, receipt)) {
                        val other = selection.copy(language = selection.language.other)
                        val alternate = report.alternate?.takeIf { it.acceptableAt(other, receipt) }
                        val download = report.receivedAt(receipt)
                        acceptedReport = report
                        state = state.copy(latest = download, otherLanguage = alternate?.receivedAt(receipt),
                            forecastProgress = RequestProgress.SUCCEEDED, cached = false)
                        pendingNone?.let { acceptWarnings(it, report) }
                        local?.cache(download)
                        local?.state?.value?.area?.takeIf { it.latest === download }?.let(::reconcileSaved)
                        if (ticket == revision) onAccepted(download)
                    } else {
                        val error = (result.exceptionOrNull() as? WeatherRequestException)?.error
                        state = state.copy(error = error ?: WeatherError.INVALID_RESPONSE,
                            forecastProgress = RequestProgress.FAILED, cached = state.displayed != null)
                        pendingNone?.let { acceptWarnings(it) }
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
                    if (result is WarningStatus.NoneReported && state.forecastProgress == RequestProgress.PENDING) {
                        pendingNone = result
                        state = state.copy(warningProgress = RequestProgress.VERIFYING)
                    } else acceptWarnings(result, acceptedReport)
                }
            }
        } finally {
            if (ticket == revision) state = state.copy(loading = false,
                forecastProgress = state.forecastProgress.settled(), warningProgress = state.warningProgress.settled())
        }
    }
}
