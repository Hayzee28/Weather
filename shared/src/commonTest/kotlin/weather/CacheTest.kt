package weather

import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class CacheTest {
    private val file = MemoryFile()
    private val device = TestDevice()
    private val on = Samples.ontarioForecast
    private val ns = Samples.novaScotiaForecast
    private suspend fun launchApp(fetch: FetchForecast = device.reader(on, ns)) =
        WeatherController(fetch, device.clock, local = LocalWeather(file)).apply { restore() }

    @Test fun choiceAloneDoesNotInventAReportOrContactTheProvider() = runTest {
        val app = launchApp()
        assertEquals(WeatherState(), app.states.value)
        app.select(on.selection)
        app.remember()
        assertEquals(WeatherState(selection = on.selection), launchApp().states.value)
        assertTrue(device.requests.isEmpty())
    }

    @Test fun offlineRestartPreservesSourceAndReceiptTimesWithoutAnAttemptOrWarnings() = runTest {
        val app = launchApp()
        app.select(ns.selection)
        app.refresh()
        assertNull(file.contents)
        app.remember()
        device.now += 75.minutes
        val resumed = launchApp().states.value
        assertTrue(resumed.cached)
        val download = assertNotNull(resumed.latest)
        assertEquals(Download(ns, Samples.downloaded), download)
        assertEquals("1 h 15 min", download.ageText(device.now, Language.FR))
        assertNull(resumed.lastAttemptAt)
        assertNull(resumed.lastRequest)
        assertEquals(WarningStatus.Unavailable, resumed.warnings)
        assertEquals(listOf(ns.selection), device.requests)
    }

    @Test fun newDownloadReplacesOneSlotAndASwitchDoesNotLeakIt() = runTest {
        val next = on.copy(conditions = Conditions(null, 0.0, null))
        val replies = listOf(on, next, ns).iterator()
        val app = launchApp { Result.success(replies.next()) }
        app.select(on.selection)
        app.remember()
        app.refresh()
        device.now += 2.hours
        app.refresh()
        val replacement = Download(next, device.now)
        assertEquals(replacement, launchApp().states.value.latest)
        app.select(on.selection.copy(language = Language.FR))
        assertNull(app.states.value.latest)
        app.select(ns.selection)
        assertNull(app.states.value.latest)
        app.refresh()
        assertEquals(replacement, launchApp().states.value.latest)
        app.remember()
        assertEquals(Download(ns, device.now), launchApp().states.value.latest)
        assertFalse(file.contents!!.contains(on.selection.site.code))
        app.select(on.selection)
        assertNull(app.states.value.latest)
    }

    @Test fun failedRefreshCannotChangeAgeOrResaveAnOlderReport() = runTest {
        val app = launchApp()
        app.select(on.selection)
        app.remember()
        app.refresh()
        val raw = file.contents
        device.now += 26.hours
        val cold = launchApp { Result.failure(WeatherRequestException(WeatherError.OFFLINE)) }
        cold.refresh()
        val state = cold.states.value
        assertEquals(device.now, state.lastAttemptAt)
        assertEquals(WeatherError.OFFLINE, state.error)
        assertTrue(state.cached)
        assertEquals(Download(on, Samples.downloaded), state.latest)
        assertEquals("26 h 0 min", state.latest!!.ageText(device.now, Language.EN))
        assertEquals(raw, file.contents)
    }

    @Test fun aFailedRefreshNeverPairsAnOldReportWithAnAllClear() = runTest {
        var reply = Result.success(on)
        val app = WeatherController({ reply }, device.clock, { WarningStatus.NoneReported(it, device.now) },
            local = LocalWeather(file))
        app.select(on.selection)
        app.refresh()
        assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
        reply = Result.failure(WeatherRequestException(WeatherError.PROVIDER))
        app.refresh()
        assertTrue(app.states.value.cached)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
    }

    @Test fun clockMovingBackwardsDoesNotImplyFreshness() {
        val data = Download(ns, device.now)
        assertEquals("< 1 min", data.ageText(device.now, Language.FR))
        assertContains(data.ageText(device.now - 1.minutes, Language.EN), "clock")
        assertContains(data.ageText(device.now - 1.minutes, Language.FR), "horloge")
    }

    @Test fun partialFutureOnlyReportCannotDisplaceTodaysWeather() = runTest {
        for ((choice, sample) in listOf(montrealFr to "qc-147", Selection(SiteId("ECCC", "s0000280"),
            Language.EN) to "nl-24")) {
            val report = readForecast(choice, canadianCatalogue.route(choice.site)!!,
                ecccSamples.getValue("$sample.json"))
            val store = LocalWeather(MemoryFile())
            var next = report
            var accepted = 0
            val app = WeatherController({ Result.success(next) }, { captureTime },
                { WarningStatus.NoneReported(it, captureTime) }, { accepted++ }, store)
            app.select(choice)
            app.refresh()
            app.remember()
            val good = assertNotNull(app.states.value.latest)
            next = report.copy(periods = report.periods.drop(2))
            app.refresh()
            assertEquals(WeatherError.INVALID_RESPONSE, app.states.value.error)
            assertEquals(good, app.states.value.latest)
            assertEquals(good, store.state.value.area?.latest)
            assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
            assertEquals(1, accepted)
            app.clear()
            app.select(choice)
            app.refresh()
            assertNull(app.states.value.latest)
            assertEquals(1, accepted)
        }
    }

    @Test fun issueWindowAppliesAtReceiptWhileExistingOfflineDataMayAge() = runTest {
        val monday = on.copy(periods = on.periods + ForecastPeriod("Monday", "Day"))
        val issue = assertNotNull(monday.issuedAt)
        assertTrue(monday.acceptableAt(on.selection, issue - 1.hours))
        assertFalse(monday.acceptableAt(on.selection, issue - 61.minutes))
        assertTrue(monday.acceptableAt(on.selection, issue + 24.hours - 1.minutes))
        assertFalse(monday.acceptableAt(on.selection, issue + 24.hours))
        val app = launchApp()
        app.select(on.selection)
        app.refresh()
        app.remember()
        val before = file.contents
        device.now += (8 * 24).hours
        app.refresh()
        assertEquals(WeatherError.INVALID_RESPONSE, app.states.value.error)
        assertEquals(before, file.contents)
        assertEquals(Samples.downloaded, launchApp().states.value.latest?.downloadedAt)
        app.clear()
        app.select(on.selection)
        app.refresh()
        assertNull(app.states.value.latest)
    }
}
