package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherSessionTest {
    private val report = Samples.ontarioForecast

    @Test fun aSecondTapCannotDuplicateEitherRequestInEitherOrder() = runTest {
        for (forecastFirst in listOf(false, true)) {
            val forecast = CompletableDeferred<Unit>()
            val warnings = CompletableDeferred<Unit>()
            var forecasts = 0
            var checks = 0
            val local = LocalWeather(MemoryFile())
            val app = WeatherController({
                forecasts++
                forecast.await()
                if (!forecastFirst) throw WeatherRequestException(WeatherError.TIMEOUT)
                Result.success(report)
            }, { Samples.downloaded }, {
                checks++
                warnings.await()
                WarningStatus.Active(it, Samples.downloaded,
                    listOf(Warning("1", "Agency", "Area", "Headline", "Text", Samples.observed, null)))
            }, local = local)
            val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
            app.select(report.selection)
            session.requestWeather()
            runCurrent()
            (if (forecastFirst) forecast else warnings).complete(Unit)
            runCurrent()
            assertTrue(app.states.value.loading)
            assertEquals(forecastFirst, app.states.value.latest != null)
            assertEquals(!forecastFirst, app.states.value.warnings is WarningStatus.Active)
            session.requestWeather()
            runCurrent()
            (if (forecastFirst) warnings else forecast).complete(Unit)
            runCurrent()
            assertFalse(app.states.value.loading)
            assertIs<WarningStatus.Active>(app.states.value.warnings)
            assertEquals(if (forecastFirst) null else WeatherError.TIMEOUT, app.states.value.error)
            assertEquals(1, forecasts)
            assertEquals(1, checks)
            session.close()
        }
    }

    @Test fun detachingDuringAnAtomicWriteKeepsOneReceiptAndOneSavedCopy() = runTest {
        val disk = MemoryFile()
        val release = CompletableDeferred<Unit>()
        val local = LocalWeather(object : LocalFile by disk {
            override suspend fun replace(contents: String) {
                if (disk.writes > 0) release.await()
                disk.replace(contents)
            }
        })
        val device = TestDevice()
        val app = WeatherController(device.reader(report), device.clock, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        app.select(report.selection)
        app.remember()
        session.requestWeather()
        runCurrent()
        val shown = assertNotNull(app.states.value.latest)
        assertTrue(app.states.value.loading)
        val reattached = session.controller
        session.requestWeather()
        runCurrent()
        release.complete(Unit)
        runCurrent()
        assertFalse(reattached.states.value.loading)
        assertSame(shown, reattached.states.value.latest)
        assertEquals(shown, LocalWeather(disk).restore()?.latest)
        assertEquals(2, disk.writes)
        assertEquals(listOf(report.selection), device.requests)
        session.close()
    }

    @Test fun endOfWindowCancelsBothPendingRequestsAndPreventsRestart() = runTest {
        var started = 0
        var cancelled = 0
        suspend fun pending(): Nothing {
            started++
            try { awaitCancellation() } finally { cancelled++ }
        }
        val local = LocalWeather(MemoryFile())
        val app = WeatherController({ pending() }, { Samples.downloaded }, { pending() }, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        app.select(report.selection)
        session.requestWeather()
        runCurrent()
        session.close()
        session.requestWeather()
        runCurrent()
        assertEquals(2, started)
        assertEquals(2, cancelled)
        assertFalse(app.states.value.loading)
        assertNull(app.states.value.latest)
    }

    @Test fun actionNamesDistinguishNetworkProgressFromLocalRecoveryInBothLanguages() {
        val state = WeatherState(selection = report.selection)
        val pending = state.copy(loading = true, forecastProgress = RequestProgress.PENDING,
            warningProgress = RequestProgress.FAILED)
        assertEquals(Labels.loading, pending.weatherAction())
        assertEquals(Labels.checking, pending.copy(forecastProgress = RequestProgress.FAILED,
            warningProgress = RequestProgress.PENDING).weatherAction())
        assertEquals(Labels.retryWeather, state.copy(warningProgress = RequestProgress.FAILED).weatherAction())
        assertEquals(Labels.retryWeather, state.copy(error = WeatherError.TIMEOUT).weatherAction())
        val labels = listOf(Labels.retryWeather, Labels.retryRead, Labels.retrySave, Labels.retryReplace, Labels.retryClear)
        for (language in Language.entries) {
            assertEquals(labels.size, labels.map { it[language] }.toSet().size)
            assertTrue(labels.all { it[language].isNotBlank() && it.en != it.fr })
        }
    }
}
