package weather

import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ObservationTest {
    @Test fun montrealObservationSurvivesAnEightDayOfflineRestart() = runTest {
        val device = TestDevice(captureTime)
        val file = MemoryFile()
        val sample = readForecast(montrealFr, canadianCatalogue.route(montrealFr.site)!!,
            ecccSamples.getValue("qc-147.json"))
        val place = canadianCatalogue.select(montrealFr.site)!!
        fun launch() = WeatherController(device.reader(sample), device.clock, local = LocalWeather(file))
        val app = launch()
        app.select(montrealFr)
        app.refresh()
        app.remember()
        val report = assertNotNull(app.states.value.latest)
        val conditions = assertNotNull(report.forecast.conditions)
        assertEquals("2 °C", conditions.reading(Language.FR))
        assertEquals("2026-12-27  ·  10:00 UTC-05:00", place.localStamp(assertNotNull(conditions.observedAt)))
        assertEquals("37 min", conditions.observationAge(device.now, Language.FR))
        assertTrue(report.forecast.localPeriods(place, device.now).isNotEmpty())

        device.now += 8.days
        val cold = launch().apply { restore() }.states.value
        assertTrue(cold.cached)
        assertEquals(report, cold.latest)
        assertEquals("8 j 0 h", cold.latest?.forecast?.conditions.observationAge(device.now, Language.FR))
        assertNull(cold.lastAttemptAt)
        assertTrue(report.forecast.localPeriods(place, device.now).isEmpty())
        assertEquals(listOf(montrealFr), device.requests)
    }

    @Test fun newReceiptCannotSupplyAMissingTimeOrRedateAnOldOrFutureObservation() = runTest {
        val sample = Samples.ontarioForecast
        val device = TestDevice()
        val attempt = device.now
        val receipt = attempt + 2.minutes
        for (observed in listOf(Samples.observed, attempt - 3.days, null, receipt + 1.hours)) {
            device.now = attempt
            val forecast = sample.copy(conditions = Conditions(observed, 0.0, null))
            val app = WeatherController({
                device.now = receipt
                Result.success(forecast)
            }, device.clock)
            app.select(sample.selection)
            app.refresh()
            val state = app.states.value
            val report = assertNotNull(state.latest)
            assertEquals(observed, report.forecast.conditions?.observedAt)
            assertEquals(Instant.parse("2026-12-27T10:00:00Z"), report.forecast.issuedAt)
            assertEquals(attempt, state.lastAttemptAt)
            assertEquals(receipt, report.downloadedAt)
            assertEquals("< 1 min", report.ageText(device.now, Language.EN))
            device.now -= 1.hours
            assertContains(report.ageText(device.now, Language.EN), "clock")
            assertEquals(state, app.states.value)
        }
    }

    @Test fun unknownTimeFutureTimeAndMissingReadingsStayDistinctFromZero() {
        val now = Samples.observed
        val missing: Conditions? = null
        val untimed = Conditions(null, -2.5, null)
        val future = Conditions(now + 1.minutes, 0.0, null)
        assertNull(missing?.reading(Language.EN))
        assertNull(Conditions(now, null, null).reading(Language.FR))
        assertEquals("Unknown", missing.observationAge(now, Language.EN))
        assertEquals("Inconnu", untimed.observationAge(now, Language.FR))
        assertEquals("-2,5 °C", untimed.reading(Language.FR))
        assertEquals("-2.5 °C", untimed.reading(Language.EN))
        assertEquals("0 °C", future.reading(Language.FR))
        assertEquals("Unknown (future time)", future.observationAge(now, Language.EN))
        assertEquals("Inconnu (heure future)", future.observationAge(now, Language.FR))
        assertEquals("< 1 min", future.observationAge(now + 1.minutes, Language.EN))
        assertEquals("1 h 0 min", future.observationAge(now + 61.minutes, Language.EN))
        assertEquals("3 d 2 h", future.observationAge(now + 3.days + 2.hours + 1.minutes, Language.EN))
    }

    @Test fun failedRefreshAndClockCorrectionsRetainTheOriginalReading() = runTest {
        val device = TestDevice()
        val sample = Samples.ontarioForecast
        var result = Result.success(sample)
        val app = WeatherController({ result }, device.clock)
        app.select(sample.selection)
        app.refresh()
        val good = assertNotNull(app.states.value.latest)
        device.now += 45.minutes
        result = Result.failure(WeatherRequestException(WeatherError.OFFLINE))
        app.refresh()
        val retained = app.states.value
        assertEquals(WeatherError.OFFLINE, retained.error)
        assertTrue(retained.cached)
        assertEquals(good, retained.latest)
        assertEquals(device.now, retained.lastAttemptAt)
        assertEquals("45 min", good.ageText(device.now, Language.EN))
        val reading = good.forecast.conditions
        assertEquals("1 h 13 min", reading.observationAge(device.now, Language.EN))
        device.now = Samples.observed - 1.minutes
        assertEquals("Unknown (future time)", reading.observationAge(device.now, Language.EN))
        device.now = Samples.observed + 2.minutes
        assertEquals("2 min", reading.observationAge(device.now, Language.EN))
        assertContains(good.ageText(device.now, Language.EN), "clock")
        assertEquals(retained, app.states.value)
    }
}
