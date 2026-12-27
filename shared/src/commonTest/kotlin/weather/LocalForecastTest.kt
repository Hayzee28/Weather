package weather

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.*
import kotlin.time.Instant

class LocalForecastTest {
    private fun site(code: String) = assertNotNull(canadianCatalogue.select(SiteId("ECCC", code)))
    private val torontoZone = Samples.ontario
    private val evening = Instant.parse("2026-12-28T02:00:00Z")
    private val sunday = Samples.ontarioForecast.copy(issuedAt = evening,
        periods = listOf(ForecastPeriod("Tonight", "Evening"), ForecastPeriod("Monday", "Day"),
            ForecastPeriod("Monday night", "Overnight"), ForecastPeriod("Tuesday", "Later")))

    @Test
    fun eveningForecastStartsWithTonightEvenIfTheDeviceIsAlreadyOnMonday() {
        assertEquals("2026-12-28", evening.toLocalDateTime(TimeZone.of("Asia/Tokyo")).date.toString())
        assertEquals("2026-12-27", torontoZone.localTime(evening).date.toString())
        assertEquals(listOf(sunday.periods.first()), sunday.localPeriods(torontoZone, evening))
    }

    @Test
    fun midnightChoosesNamedPeriodsWithoutRenamingTomorrowAsTonight() {
        val before = Instant.parse("2026-12-28T04:59:59Z")
        val midnight = Instant.parse("2026-12-28T05:00:00Z")
        assertEquals(listOf("Tonight"), sunday.localPeriods(torontoZone, before).map { it.label })
        assertEquals(sunday.periods.slice(1..2), sunday.localPeriods(torontoZone, midnight))
        assertTrue(sunday.copy(issuedAt = null).localPeriods(torontoZone, midnight).isEmpty())
        assertTrue(sunday.localPeriods(torontoZone, Instant.parse("2027-01-04T05:00:00Z")).isEmpty())
    }

    @Test
    fun frenchDayAndNightKeepTheirOriginalNamesAndAccents() {
        val area = site("s0000635")
        val forecast = readForecast(montrealFr, canadianCatalogue.route(area.id)!!, ecccSamples.getValue("qc-147.json"))
        assertEquals(listOf("Aujourd'hui", "Ce soir et cette nuit"),
            forecast.localPeriods(area, captureTime).map { it.label })
        assertEquals(listOf("Lundi", "Lundi soir et nuit"),
            forecast.localPeriods(area, Instant.parse("2026-12-28T05:00:00Z")).map { it.label })
        assertEquals(forecast.periods.drop(1).take(1),
            forecast.copy(periods = forecast.periods.drop(1)).localPeriods(area, captureTime))
    }

    @Test
    fun vancouverKeepsTheNewOffsetAcrossTheFormerRollback() {
        val area = site("s0000141")
        assertEquals("2026-03-08  ·  01:59 UTC-08:00", area.localStamp(Instant.parse("2026-03-08T09:59:00Z")))
        assertEquals("2026-03-08  ·  03:00 UTC-07:00", area.localStamp(Instant.parse("2026-03-08T10:00:00Z")))
        assertEquals("2026-12-27  ·  00:15 UTC-07:00", area.localStamp(Instant.parse("2026-12-27T07:15:00Z")))
    }

    @Test
    fun newfoundlandHalfHourCrossesMidnightBeforeOntario() {
        val area = site("s0000280")
        val midnight = Instant.parse("2026-12-28T03:30:00Z")
        assertEquals("2026-12-28  ·  00:00 UTC-03:30", area.localStamp(midnight))
        val forecast = sunday.copy(selection = Selection(area.id, Language.EN))
        assertEquals(sunday.periods.slice(1..2), forecast.localPeriods(area, midnight))
        assertEquals(listOf(sunday.periods.first()), sunday.localPeriods(torontoZone, midnight))
    }

    @Test
    fun springJumpAndRepeatedHourUseSiteRulesWhileReginaStaysOnStandardTime() {
        val regina = site("s0000788")
        val before = Instant.parse("2026-03-08T06:59:00Z")
        val after = Instant.parse("2026-03-08T07:00:00Z")
        assertEquals("2026-03-08  ·  01:59 UTC-05:00", torontoZone.localStamp(before))
        assertEquals("2026-03-08  ·  03:00 UTC-04:00", torontoZone.localStamp(after))
        assertEquals("2026-03-08  ·  00:59 UTC-06:00", regina.localStamp(before))
        assertEquals("2026-03-08  ·  01:00 UTC-06:00", regina.localStamp(after))
        assertEquals("2026-11-01  ·  01:30 UTC-04:00", torontoZone.localStamp(Instant.parse("2026-11-01T05:30:00Z")))
        assertEquals("2026-11-01  ·  01:30 UTC-05:00", torontoZone.localStamp(Instant.parse("2026-11-01T06:30:00Z")))
    }
}
