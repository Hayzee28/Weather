package weather

import kotlinx.serialization.Serializable
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Stable catalogue identity. A provider's request alias can change independently. */
@Serializable
data class SiteId(val source: String, val code: String) {
    init {
        require(source.isNotBlank() && code.isNotBlank())
    }
}

/** The catalogue supplies a verified IANA zone for each supported forecast site. */
data class Place(
    val id: SiteId,
    val provinceOrTerritory: String,
    val names: Bilingual,
    val zone: TimeZone,
) {
    init {
        require(provinceOrTerritory.matches(Regex("[A-Z]{2}")))
        require(names.en.isNotBlank() && names.fr.isNotBlank())
        require(zone.id.startsWith("America/")) { "Expected a Canadian IANA time zone" }
    }

    fun localTime(instant: Instant): LocalDateTime = instant.toLocalDateTime(zoneAt(instant))
}

@Serializable
data class Selection(val site: SiteId, val language: Language)

@Serializable
data class Conditions(
    val observedAt: Instant?,
    val temperatureCelsius: Double?,
    val description: String?,
)

/** Original wording in the selected language. The provider may start with tonight. */
@Serializable
data class ForecastPeriod(val label: String, val text: String)

@Serializable
data class Credit(val originator: String, val licenceUrl: String)

@Serializable
data class Forecast(
    val selection: Selection,
    val conditions: Conditions?,
    val issuedAt: Instant?,
    val periods: List<ForecastPeriod>,
    val credit: Credit,
    @kotlinx.serialization.Transient val warningHints: List<WarningHint> = emptyList(),
    @kotlinx.serialization.Transient internal val alternate: Forecast? = null,
)

/** City data can contradict an older empty point query. Never persist these hints. */
data class WarningHint(val event: String, val updated: Instant, val expires: Instant)

/** Stamped only when the reader has accepted a response. Retain this time on disk. */
@Serializable
data class Download(val forecast: Forecast, val downloadedAt: Instant)

data class Warning(
    val id: String,
    val authority: String,
    val affectedArea: String,
    val headline: String,
    val text: String,
    val issuedAt: Instant?,
    val expiresAt: Instant?,
    val riskLevel: String? = null,
    val language: Language? = null,
)

/** Event and feature ID, plus the times of the bulletin that ended the warning. */
data class WarningCancellation(val id: String, val issuedAt: Instant, val expiresAt: Instant)

/** Only a fresh, verified check can establish that no warnings were reported. */
sealed interface WarningStatus {
    data object Unavailable : WarningStatus
    data class Outdated(val lastCheckedAt: Instant?) : WarningStatus
    data class NoneReported(
        val selection: Selection,
        val checkedAt: Instant,
        val validUntil: Instant? = null,
        val cancellations: Set<WarningCancellation> = emptySet(),
    ) : WarningStatus
    data class Active(
        val selection: Selection,
        val checkedAt: Instant,
        val notices: List<Warning>,
        val checkFailed: Boolean = false,
        val cancellations: Set<WarningCancellation> = emptySet(),
        internal val alternate: List<Warning> = emptyList(),
    ) : WarningStatus {
        init { require(notices.isNotEmpty()) }
    }
}
