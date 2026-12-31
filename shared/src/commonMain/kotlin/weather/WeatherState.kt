package weather

import kotlinx.serialization.Serializable
import kotlin.time.Instant

enum class WeatherError { OFFLINE, TIMEOUT, PROVIDER, INVALID_RESPONSE, CORRUPT_STORAGE }
enum class RequestProgress {
    IDLE, PENDING, VERIFYING, SUCCEEDED, FAILED;

    internal fun settled() = if (this == PENDING || this == VERIFYING) IDLE else this
}

enum class Purpose { FORECAST, WARNINGS }

data class RequestDetails(
    val destination: String,
    val selection: Selection,
    val attemptedAt: Instant,
    val purpose: Purpose,
) {
    // A failed check can print its enclosing WeatherState to a public test log.
    override fun toString() = "RequestDetails(redacted)"
}

/** The only persistent payload. An absent value means session-only mode. */
@Serializable
data class SavedArea(val selection: Selection, val latest: Download? = null) {
    init { require(latest == null || latest.forecast.selection == selection) }
}

/** A failed attempt can update the error and attempt time without changing the last good report. */
data class WeatherState(
    val selection: Selection? = null,
    val latest: Download? = null,
    val lastAttemptAt: Instant? = null,
    val warnings: WarningStatus = WarningStatus.Unavailable,
    val loading: Boolean = false,
    val cached: Boolean = false,
    val error: WeatherError? = null,
    val lastRequest: RequestDetails? = null,
    internal val otherLanguage: Download? = null,
    val forecastProgress: RequestProgress = RequestProgress.IDLE,
    val warningProgress: RequestProgress = RequestProgress.IDLE,
) {
    // Keep latest strictly tied to the requested language, including for saves.
    internal val displayed: Download? get() = latest ?: otherLanguage

    init {
        require(latest == null || latest.forecast.selection == selection)
        if (otherLanguage != null) {
            require(selection != null && otherLanguage.forecast.selection == selection.copy(language = selection.language.other))
            require(latest == null || latest.downloadedAt == otherLanguage.downloadedAt)
        }
        require(!cached || displayed != null)
        when (warnings) {
            is WarningStatus.Active -> require(warnings.selection.site == selection?.site)
            is WarningStatus.NoneReported -> require(warnings.selection == selection && !cached)
            is WarningStatus.Outdated, WarningStatus.Unavailable -> Unit
        }
    }
}

// Pass only the functions a caller needs. No app, network or storage types cross this boundary.
typealias SearchPlaces = (query: String) -> List<Place>
typealias Now = () -> Instant
typealias FetchForecast = suspend (Selection) -> Result<Forecast>
typealias FetchWarnings = suspend (Selection) -> WarningStatus
typealias LoadArea = suspend () -> Result<SavedArea?>
typealias SaveArea = suspend (SavedArea) -> Unit
typealias ClearLocalData = suspend () -> Unit
