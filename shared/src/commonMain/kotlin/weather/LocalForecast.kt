package weather

import kotlinx.datetime.daysUntil
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// IANA 2026b. Older OS images still schedule an autumn rollback for America/Vancouver.
// Detect that obsolete rule at a fixed date so updated systems keep using their own database.
private val lastPacificChange = Instant.parse("2026-03-08T10:00:00Z")
private val winter2026 = Instant.parse("2026-12-01T00:00:00Z")

internal fun Place.zoneAt(instant: Instant): TimeZone =
    if (zone.id == "America/Vancouver" && instant >= lastPacificChange &&
        zone.offsetAt(winter2026).totalSeconds == -8 * 3600
    ) TimeZone.of("UTC-07:00") else zone

private val weekdays = listOf(
    Bilingual("monday", "lundi"), Bilingual("tuesday", "mardi"),
    Bilingual("wednesday", "mercredi"), Bilingual("thursday", "jeudi"),
    Bilingual("friday", "vendredi"), Bilingual("saturday", "samedi"),
    Bilingual("sunday", "dimanche"),
)

/** Relative names belong to the issue date at the site. Preserve source order and wording. */
internal fun Forecast.localPeriods(place: Place, now: Instant): List<ForecastPeriod> {
    require(place.id == selection.site)
    val issued = issuedAt?.let { place.localTime(it).date } ?: return emptyList()
    val today = place.localTime(now).date
    val age = issued.daysUntil(today)
    // ECCC's seven-day outlook can contain the same weekday again after a week.
    if (age !in 0..6) return emptyList()
    val language = selection.language
    val weekday = weekdays[today.dayOfWeek.ordinal][language]
    val night = if (language == Language.EN) "$weekday night" else "$weekday soir et nuit"
    val relative = when (language) {
        Language.EN -> setOf("today", "this morning", "this afternoon", "tonight", "this evening and tonight")
        Language.FR -> setOf("aujourd'hui", "ce matin", "cet après-midi", "ce soir et cette nuit", "cette nuit")
    }
    return periods.filter {
        val label = it.label.trim().lowercase().replace('’', '\'')
        label == weekday || label == night || (age == 0 && label in relative)
    }
}

/** Validate at receipt, never against the date on which someone reopens the cache. */
internal fun Forecast.acceptableAt(choice: Selection, receipt: Instant): Boolean {
    if (!usableFor(choice)) return false
    val issued = issuedAt ?: return false
    // Allow scheduled products published ahead of their issue time, never a day-old outlook.
    if (issued > receipt + 1.hours || receipt - issued >= 24.hours) return false
    val place = canadianCatalogue.select(choice.site) ?: return false
    return localPeriods(place, receipt).isNotEmpty()
}
