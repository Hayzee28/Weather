package weather

import kotlinx.datetime.daysUntil
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// tzdb 2026f and the December ECCC offsets. Some mobile and JS databases still
// roll these four zones back in November. Leave updated rules and historical dates alone.
private val winter2026 = Instant.parse("2026-12-01T00:00:00Z")
private val oldWinterRules = mapOf(
    "America/Vancouver" to (Instant.parse("2026-03-08T10:00:00Z") to -8),
    "America/Edmonton" to (Instant.parse("2026-03-08T09:00:00Z") to -7),
    "America/Yellowknife" to (Instant.parse("2026-03-08T09:00:00Z") to -7),
    "America/Winnipeg" to (Instant.parse("2026-03-08T08:00:00Z") to -6),
)

internal fun Place.zoneAt(instant: Instant): TimeZone {
    val (changed, oldHours) = oldWinterRules[zone.id] ?: return zone
    if (instant < changed || zone.offsetAt(winter2026).totalSeconds != oldHours * 3600) return zone
    return TimeZone.of("UTC-0${-oldHours - 1}:00")
}

private val weekdays = listOf(
    Bilingual("monday", "lundi"), Bilingual("tuesday", "mardi"),
    Bilingual("wednesday", "mercredi"), Bilingual("thursday", "jeudi"),
    Bilingual("friday", "vendredi"), Bilingual("saturday", "samedi"),
    Bilingual("sunday", "dimanche"),
)

internal data class LocalOutlook(
    val current: List<ForecastPeriod> = emptyList(),
    val later: List<ForecastPeriod> = emptyList(),
)

// Each recognized label has one position in the issue week. The issue weekday as a
// named period could also mean next week, so only relative labels establish day zero.
private fun periodSlots(language: Language, issueWeekday: Int) = buildMap<String, Int> {
    val french = language == Language.FR
    val day = if (french) listOf("aujourd'hui", "ce matin", "cet après-midi")
        else listOf("today", "this morning", "this afternoon")
    val night = if (french) listOf("ce soir et cette nuit", "cette nuit")
        else listOf("tonight", "this evening and tonight")
    day.forEach { put(it, 0) }
    night.forEach { put(it, 1) }
    for (offset in 1 until weekdays.size) {
        val name = weekdays[(issueWeekday + offset) % weekdays.size][language]
        put(name, offset * 2)
        put(if (french) "$name soir et nuit" else "$name night", offset * 2 + 1)
    }
}

/** Split once at local midnight. Both views retain the provider's original labels and text. */
internal fun Forecast.localOutlook(place: Place, now: Instant): LocalOutlook {
    require(place.id == selection.site)
    val issued = issuedAt?.let { place.localTime(it).date } ?: return LocalOutlook()
    val age = issued.daysUntil(place.localTime(now).date)
    if (age !in weekdays.indices) return LocalOutlook()
    val slots = periodSlots(selection.language, issued.dayOfWeek.ordinal)
    val current = mutableListOf<ForecastPeriod>()
    val later = mutableListOf<ForecastPeriod>()
    val seen = mutableSetOf<String>()
    var previous = -1
    for (period in periods) {
        val label = period.label.trim().lowercase().replace('’', '\'')
        val slot = slots[label] ?: continue
        // Never roll a repeated day into another week or revive an expired period.
        // Morning and afternoon can both belong to the same daytime slot.
        if (slot < previous || !seen.add(label)) continue
        previous = slot
        val day = slot / 2
        if (day == age) current.add(period)
        if (day > age) later.add(period)
    }
    return LocalOutlook(current, later)
}

internal fun Forecast.localPeriods(place: Place, now: Instant) = localOutlook(place, now).current

/** Validate at receipt, never against the date on which someone reopens the cache. */
internal fun Forecast.acceptableAt(choice: Selection, receipt: Instant): Boolean {
    if (!usableFor(choice)) return false
    val issued = issuedAt ?: return false
    // Allow scheduled products published ahead of their issue time, never a day-old outlook.
    if (issued > receipt + 1.hours || receipt - issued >= 24.hours) return false
    val place = canadianCatalogue.select(choice.site) ?: return false
    return localPeriods(place, receipt).isNotEmpty()
}
