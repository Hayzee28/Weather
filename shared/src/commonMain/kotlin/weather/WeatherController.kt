package weather

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.offsetAt
import kotlin.time.Instant

internal fun Place.label(language: Language) = "${names[language]}, $provinceOrTerritory"

internal fun Place.localStamp(time: Instant): String {
    val local = localTime(time)
    val clock = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    val offset = zone.offsetAt(time).toString().removeSuffix("Z")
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
) {
    private val model = MutableStateFlow(WeatherState())
    val states = model.asStateFlow()
    private var state: WeatherState
        get() = model.value
        set(value) { model.value = value }

    private var revision = 0L

    fun select(selection: Selection?) {
        if (selection != null && canadianCatalogue.select(selection.site) == null) return
        if (selection == state.selection) return
        revision++
        state = WeatherState(selection = selection, lastRequest = state.lastRequest)
    }

    suspend fun refresh() {
        val selection = state.selection ?: return
        if (state.loading) return
        val ticket = ++revision
        state = state.copy(lastAttemptAt = now(), loading = true, error = null)
        try {
            val result = forecast(selection)
            if (ticket != revision) return
            val report = result.getOrNull()
            state = if (report != null && report.selection == selection) {
                state.copy(latest = Download(report, now()), cached = false)
            } else {
                val error = (result.exceptionOrNull() as? WeatherRequestException)?.error
                state.copy(error = error ?: WeatherError.INVALID_RESPONSE)
            }
        } finally {
            if (ticket == revision) state = state.copy(loading = false)
        }
    }
}
