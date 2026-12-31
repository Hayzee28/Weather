package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshProgressTest {
    private val report = Samples.ontarioForecast
    private val device = TestDevice()
    private val active = WarningStatus.Active(report.selection, device.now, listOf(
        Warning("123", "Agency", "Area", "Headline", "Bulletin", Samples.observed, null),
    ))

    @Test fun eitherEndpointCanFailFirstWithoutRemovingPreviousEvidence() = runTest {
        for (alertsFirst in listOf(false, true)) {
            val disk = MemoryFile().apply { failRead = true }
            val local = LocalWeather(disk)
            val weather = CompletableDeferred<Unit>()
            val warnings = CompletableDeferred<Unit>()
            var delay = false
            val app = WeatherController({
                if (delay) {
                    weather.await()
                    throw WeatherRequestException(WeatherError.TIMEOUT)
                }
                Result.success(report)
            }, device.clock, {
                if (delay) { warnings.await(); WarningStatus.Unavailable } else active
            }, local = local)
            app.restore()
            app.select(report.selection)
            app.refresh()
            val original = app.states.value.latest
            delay = true
            val retry = launch { app.refresh() }
            runCurrent()
            assertTrue(app.states.value.loading)
            assertEquals(RequestProgress.PENDING, app.states.value.forecastProgress)
            assertEquals(RequestProgress.PENDING, app.states.value.warningProgress)
            (if (alertsFirst) warnings else weather).complete(Unit)
            runCurrent()
            val partial = app.states.value
            assertTrue(partial.loading)
            assertEquals(if (alertsFirst) RequestProgress.FAILED else RequestProgress.PENDING, partial.warningProgress)
            assertEquals(if (alertsFirst) RequestProgress.PENDING else RequestProgress.FAILED, partial.forecastProgress)
            assertEquals(if (alertsFirst) null else WeatherError.TIMEOUT, partial.error)
            assertEquals(active.copy(checkFailed = alertsFirst), partial.warnings)
            assertSame(original, partial.latest)
            assertEquals(StorageProblem.READ, local.state.value.problem)
            (if (alertsFirst) weather else warnings).complete(Unit)
            retry.join()
            val failed = app.states.value
            assertFalse(failed.loading)
            assertEquals(RequestProgress.FAILED, failed.forecastProgress)
            assertEquals(RequestProgress.FAILED, failed.warningProgress)
            assertEquals(WeatherError.TIMEOUT, failed.error)
            assertEquals(active.copy(checkFailed = true), failed.warnings)
            assertSame(original, failed.latest)
        }
    }
}
