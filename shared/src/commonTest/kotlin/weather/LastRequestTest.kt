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
}
