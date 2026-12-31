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

    @Test fun aNegativeWaitsForTheForecastWhileAnActiveNoticeCanAppearImmediately() = runTest {
        for (first in listOf("forecast", "active", "empty", "failed")) {
            val gate = CompletableDeferred<Unit>()
            val app = WeatherController({
                if (first != "forecast") gate.await()
                Result.success(report)
            }, device.clock, {
                when (first) {
                    "forecast" -> { gate.await(); active }
                    "active" -> active
                    "failed" -> WarningStatus.Unavailable
                    else -> WarningStatus.NoneReported(it, device.now)
                }
            })
            app.select(report.selection)
            val job = launch { app.refresh() }
            runCurrent()
            val partial = app.states.value
            assertEquals(if (first == "forecast") RequestProgress.SUCCEEDED else RequestProgress.PENDING,
                partial.forecastProgress)
            assertEquals(when (first) {
                "forecast" -> RequestProgress.PENDING
                "failed" -> RequestProgress.FAILED
                "empty" -> RequestProgress.VERIFYING
                else -> RequestProgress.SUCCEEDED
            }, partial.warningProgress)
            assertEquals(if (first == "active") active else WarningStatus.Unavailable, partial.warnings)
            gate.complete(Unit)
            job.join()
            assertEquals(RequestProgress.SUCCEEDED, app.states.value.forecastProgress)
            assertEquals(if (first == "failed") RequestProgress.FAILED else RequestProgress.SUCCEEDED,
                app.states.value.warningProgress)
            if (first == "empty") assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
        }
    }

    @Test fun localRecoveryDoesNotRetryWeatherOrCommitAnInProgressSearch() = runTest {
        val disk = MemoryFile()
        LocalWeather(disk).remember(SavedArea(Samples.novaScotiaForecast.selection))
        disk.failRead = true
        val local = LocalWeather(disk)
        var forecasts = 0
        var checks = 0
        val app = WeatherController({
            if (++forecasts == 1) throw WeatherRequestException(WeatherError.TIMEOUT)
            Result.success(report)
        }, device.clock, { if (++checks == 1) WarningStatus.Unavailable else active }, local = local)
        app.restore()
        val draft = AreaDraft(Language.EN, "Win")
        app.editArea(draft)
        disk.failRead = false
        app.restore()
        assertNull(app.states.value.selection)
        assertEquals(draft, app.draft.value)
        assertEquals(0, forecasts + checks)
        app.select(report.selection)
        app.refresh()
        disk.failSave = true
        app.remember()
        assertEquals(report.selection, local.state.value.failedSave)
        assertEquals(StorageProblem.SAVE, local.state.value.problem)
        assertEquals(WeatherError.TIMEOUT, app.states.value.error)
        disk.failSave = false
        app.remember()
        assertNull(local.state.value.problem)
        assertEquals(1, forecasts)
        assertEquals(1, checks)
        app.refresh()
        assertEquals(2, forecasts)
        assertEquals(2, checks)
        assertEquals(report, local.state.value.area?.latest?.forecast)
        assertEquals(active, app.states.value.warnings)
    }
}
