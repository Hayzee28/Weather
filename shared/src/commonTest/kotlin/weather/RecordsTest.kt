package weather

import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RecordsTest {
    private val on = Samples.ontarioForecast
    private val ns = Samples.novaScotiaForecast
    private val report = Download(on, Samples.downloaded)

    @Test
    fun sameNameAndLanguageKeepDifferentResults() {
        val lookup = mapOf(on.selection.site to on, ns.selection.site to ns)
        assertEquals(Samples.ontario.names, Samples.novaScotia.names)
        assertEquals(2, lookup.size)
        assertEquals(2.8, lookup[SiteId("ECCC", "s0000646")]?.conditions?.temperatureCelsius)
        assertEquals(6.1, lookup[SiteId("ECCC", "s0000438")]?.conditions?.temperatureCelsius)
        assertNotEquals(on.selection, ns.selection.copy(language = on.selection.language))
        assertNotEquals(on.selection.site, on.selection.site.copy(source = "another"))
    }

    @Test
    fun localTimeComesFromTheSite() {
        assertEquals(10, Samples.ontario.localTime(Samples.observed).hour)
        assertEquals(11, Samples.novaScotia.localTime(Samples.observed).hour)
        assertFailsWith<IllegalArgumentException> { Samples.ontario.copy(zone = TimeZone.UTC) }
    }

    @Test
    fun missingReadingsAreNotZero() {
        val known = Conditions(null, 0.0, null)
        assertEquals(0.0, known.temperatureCelsius)
        assertNull(known.copy(temperatureCelsius = null).temperatureCelsius)
        assertNull(known.observedAt)
        assertNull(ns.conditions?.description)
        assertNull(ns.copy(conditions = null).conditions)
        assertEquals("Ce soir et cette nuit", ns.periods.single().label)
        assertEquals(Samples.credit, on.credit)
    }

    @Test
    fun attemptCannotChangeTheOriginalTimes() {
        val device = TestDevice()
        val initial = WeatherState(on.selection, report, device.clock())
        device.now += 15.minutes
        val retry = initial.copy(lastAttemptAt = device.clock(), error = WeatherError.TIMEOUT)
        val retained = assertNotNull(retry.latest)
        assertEquals(Instant.parse("2026-12-27T15:00:00Z"), retained.forecast.conditions?.observedAt)
        assertEquals(Instant.parse("2026-12-27T10:00:00Z"), retained.forecast.issuedAt)
        assertEquals(Instant.parse("2026-12-27T15:28:52Z"), retained.downloadedAt)
        assertEquals(Instant.parse("2026-12-27T15:43:52Z"), retry.lastAttemptAt)
    }

    @Test
    fun savedAndDisplayedReportsMustMatchTheSelection() {
        assertEquals(report, SavedArea(on.selection, report).latest)
        for (other in listOf(ns.selection, on.selection.copy(language = Language.FR))) {
            assertFailsWith<IllegalArgumentException> { SavedArea(other, report) }
            assertFailsWith<IllegalArgumentException> { WeatherState(other, report) }
        }
        assertNull(WeatherState().selection)
    }

    @Test
    fun noWarningClaimFromMissingCachedOrMismatchedData() {
        val none = WarningStatus.NoneReported(on.selection, Samples.downloaded)
        assertEquals(WarningStatus.Unavailable, WeatherState().warnings)
        assertEquals(none, WeatherState(on.selection, report, warnings = none).warnings)
        assertFailsWith<IllegalArgumentException> { WeatherState(ns.selection, warnings = none) }
        assertFailsWith<IllegalArgumentException> { WeatherState(on.selection, report, warnings = none, cached = true) }
        assertFailsWith<IllegalArgumentException> { WarningStatus.Active(on.selection, Samples.downloaded, emptyList()) }
    }
}
