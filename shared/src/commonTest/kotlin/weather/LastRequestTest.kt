package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

class LastRequestTest {
    private val ottawa = Selection(SiteId("ECCC", "s0000430"), Language.EN)

    @Test fun lastAttemptWinsEvenWhenItFailsAndTheFirstRequestFinishesLater() = runTest {
        for (last in Purpose.entries) {
            val device = TestDevice()
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val startLast = CompletableDeferred<Unit>()
            val lastFailed = CompletableDeferred<Unit>()
            var calls = 0
            lateinit var app: WeatherController
            val reader = EcccReader({ url ->
                ++calls
                val purpose = if (url.startsWith("$ALERT_ITEMS?")) Purpose.WARNINGS else Purpose.FORECAST
                if (purpose == last) {
                    lastFailed.complete(Unit)
                    throw WeatherRequestException(WeatherError.TIMEOUT)
                }
                firstStarted.complete(Unit)
                releaseFirst.await()
                ecccSamples.getValue(if (purpose == Purpose.FORECAST) "qc-147.json" else "montreal-alerts.json")
            }, device.clock) { app.attempted(it) }
            app = WeatherController({
                if (last == Purpose.FORECAST) startLast.await()
                reader.fetchForecast(it)
            }, device.clock, {
                if (last == Purpose.WARNINGS) startLast.await()
                reader.fetchWarnings(it)
            })
            app.select(montrealFr)
            val refresh = launch { app.refresh() }
            firstStarted.await()
            assertNotEquals(last, assertNotNull(app.states.value.lastRequest).purpose)
            device.now += 1.minutes
            startLast.complete(Unit)
            lastFailed.await()
            val attempt = assertNotNull(app.states.value.lastRequest)
            assertEquals(last, attempt.purpose)
            assertEquals(device.now, attempt.attemptedAt)
            assertEquals(montrealFr, attempt.selection)
            assertEquals(last == Purpose.WARNINGS, "bbox=" in attempt.destination)
            releaseFirst.complete(Unit)
            refresh.join()
            val settled = app.states.value
            val progress = if (last == Purpose.WARNINGS) settled.warningProgress else settled.forecastProgress
            assertEquals(RequestProgress.FAILED, progress)
            assertTrue(settled.lastRequest == attempt)
            app.select(ottawa)
            assertEquals(ottawa, app.states.value.selection)
            assertTrue(app.states.value.lastRequest == attempt)
            assertEquals(2, calls)
        }
    }

    @Test fun summaryUsesTheRequestedPlaceClockAndDisplayChoiceInEitherInterface() {
        val attempt = RequestDetails("https://weather.example.invalid/forecast?f=json", montrealFr,
            Samples.downloaded, Purpose.FORECAST)
        val inEnglish = RequestSummary(attempt, ottawa.site, Language.EN)
        assertEquals("Earlier area · Montréal, QC", inEnglish.area)
        assertEquals("Forecast", inEnglish.purpose)
        assertTrue(inEnglish.host == "weather.example.invalid")
        assertEquals("2026-12-27  ·  10:28:52 UTC-05:00", inEnglish.localTime)
        assertTrue(inEnglish.siteCode == "ECCC s0000635")
        assertEquals("Français (fr)", inEnglish.displayLanguage)

        val inFrench = RequestSummary(attempt.copy(purpose = Purpose.WARNINGS), ottawa.site, Language.FR)
        assertEquals("Région précédente · Montréal, QC", inFrench.area)
        assertEquals("Alertes météo", inFrench.purpose)
        assertEquals("Région demandée · Montréal, QC", RequestSummary(attempt, montrealFr.site, Language.FR).area)
        assertEquals("Requested area · Montréal, QC", RequestSummary(attempt, null, Language.EN).area)
    }

    @Test fun buildingTheSummaryIsLocalAndLeavesNoRecordAfterRestartOrClear() = runTest {
        val file = MemoryFile()
        val clock = TestDevice().clock
        var calls = 0
        fun launchWindow(): WeatherController {
            lateinit var app: WeatherController
            val reader = EcccReader({ url ->
                calls++
                if (url.startsWith("$ALERT_ITEMS?")) throw WeatherRequestException(WeatherError.TIMEOUT)
                ecccSamples.getValue("qc-147.json")
            }, clock) { app.attempted(it) }
            app = WeatherController(reader.fetchForecast, clock, reader.fetchWarnings, local = LocalWeather(file))
            return app
        }

        val app = launchWindow()
        app.select(montrealFr)
        app.refresh()
        app.remember()
        val attempt = assertNotNull(app.states.value.lastRequest)
        assertTrue(attempt.toString() == "RequestDetails(redacted)")
        assertFalse(attempt.destination in app.states.value.toString())
        val stored = assertNotNull(file.contents)
        assertTrue(listOf("lastRequest", "attemptedAt", "destination", "purpose", "api.weather.gc.ca", "bbox=")
            .none { it in stored })
        assertEquals(1, file.writes)
        app.select(ottawa)
        for (language in Language.entries) {
            val summary = RequestSummary(attempt, app.states.value.selection?.site, language)
            assertTrue("Montréal, QC" in summary.area)
            assertTrue(summary.host == "api.weather.gc.ca")
        }
        assertEquals(2, calls)
        assertEquals(1, file.writes)
        val cold = launchWindow()
        cold.restore()
        assertEquals(montrealFr, cold.states.value.selection)
        assertNotNull(cold.states.value.latest)
        assertNull(cold.states.value.lastRequest)
        app.clear()
        assertNull(app.states.value.lastRequest)
        assertNull(file.contents)
        assertEquals(2, calls)
    }
}
