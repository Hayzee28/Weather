package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class RefreshTest {
    private val first = Samples.ontarioForecast
    private val second = Samples.novaScotiaForecast

    @Test
    fun doubleTapThenSwitchAndReplyInReverseOrder() = runTest {
        val device = TestDevice()
        val pending = CompletableDeferred<Unit>()
        val accepted = mutableListOf<Download>()
        val checks = mutableListOf<Selection>()
        val controller = WeatherController({ selection ->
            device.requests.add(selection)
            if (selection == first.selection) pending.await()
            Result.success(if (selection == first.selection) first else second)
        }, device.clock, { selection ->
            checks.add(selection)
            if (selection == first.selection) pending.await()
            WarningStatus.NoneReported(selection, device.now)
        }, { accepted.add(it) })

        controller.select(first.selection)
        val slow = launch { controller.refresh() }
        runCurrent()
        assertTrue(controller.states.value.loading)
        controller.refresh()
        assertEquals(listOf(first.selection), device.requests)
        assertEquals(device.requests, checks)

        controller.select(second.selection)
        controller.refresh()
        val latest = controller.states.value
        assertEquals(second, latest.latest?.forecast)
        assertEquals(WarningStatus.NoneReported(second.selection, device.now), latest.warnings)
        pending.complete(Unit)
        slow.join()
        assertEquals(latest, controller.states.value)
        assertEquals(listOf(second), accepted.map { it.forecast })
    }

    @Test
    fun returningToSameSiteAndLanguageCannotReviveTheOldRequest() = runTest {
        val device = TestDevice()
        val delayed = CompletableDeferred<Forecast>()
        var calls = 0
        val controller = WeatherController({ Result.success(if (++calls == 1) delayed.await() else first) }, device.clock)
        controller.select(first.selection)
        val slow = launch { controller.refresh() }
        runCurrent()
        controller.select(first.selection.copy(language = Language.FR))
        controller.select(first.selection)
        controller.refresh()
        delayed.complete(first.copy(conditions = null))
        slow.join()
        assertEquals(first, controller.states.value.latest?.forecast)
    }

    @Test
    fun forecastArrivesWhileWarningCheckIsStillPendingAndCanFail() = runTest {
        val device = TestDevice()
        val release = CompletableDeferred<Unit>()
        val controller = WeatherController(device.reader(first), device.clock, {
            release.await()
            throw WeatherRequestException(WeatherError.TIMEOUT)
        })
        controller.select(first.selection)
        val job = launch { controller.refresh() }
        runCurrent()
        assertEquals(first, controller.states.value.latest?.forecast)
        assertTrue(controller.states.value.loading)
        release.complete(Unit)
        job.join()
        assertEquals(WarningStatus.Unavailable, controller.states.value.warnings)
        assertNull(controller.states.value.error)
        assertFalse(controller.states.value.loading)
    }

    @Test
    fun mismatchedReplyKeepsGoodDataAndOlderIssueRetainsSourceTime() = runTest {
        val device = TestDevice()
        var response = first
        val controller = WeatherController({ Result.success(response) }, device.clock,
            { WarningStatus.NoneReported(second.selection, device.now) })
        controller.select(first.selection)
        controller.refresh()
        val original = controller.states.value.latest
        device.now += 1.minutes
        response = second
        controller.refresh()
        val failed = controller.states.value
        assertEquals(WeatherError.INVALID_RESPONSE, failed.error)
        assertEquals(WarningStatus.Unavailable, failed.warnings)
        assertSame(original, failed.latest)
        assertEquals(device.now, failed.lastAttemptAt)

        device.now += 1.minutes
        response = first.copy(issuedAt = first.issuedAt!! - 1.hours)
        controller.refresh()
        val next = assertNotNull(controller.states.value.latest)
        assertEquals(response.issuedAt, next.forecast.issuedAt)
        assertEquals(device.now, next.downloadedAt)
        assertNull(controller.states.value.error)
    }

    @Test
    fun resetInvalidatesBeforeErasingAndLateResultsCannotBeSaved() = runTest {
        val device = TestDevice()
        val pending = CompletableDeferred<Unit>()
        val controller = WeatherController({ pending.await(); Result.success(first) }, device.clock, {
            pending.await()
            WarningStatus.NoneReported(it, device.now)
        }, { device.save(SavedArea(first.selection, it)) })
        controller.select(first.selection)
        val slow = launch { controller.refresh() }
        runCurrent()
        controller.attempted(RequestDetails("https://api.weather.gc.ca", first.selection, device.now, Purpose.FORECAST))
        assertNotNull(controller.states.value.lastRequest)
        controller.clear {
            assertEquals(WeatherState(), controller.states.value)
            pending.complete(Unit)
            slow.join()
            assertNull(device.saved)
            device.clear()
        }
        assertEquals(WeatherState(), controller.states.value)
        assertNull(device.saved)
    }
}
