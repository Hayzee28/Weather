package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.minutes
import kotlin.test.*

class AreaPickerTest {
    @Test fun changeAreaFromTemporaryAndSavedReports() = runTest {
        for (save in listOf(false, true)) {
            val file = MemoryFile()
            var calls = 0
            val reader = EcccReader({ url ->
                calls++
                ecccSamples.getValue(if ("weather-alerts" in url) "montreal-alerts.json" else "qc-147.json")
            }, { captureTime })
            val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = LocalWeather(file))
            app.select(montrealFr)
            app.refresh()
            if (save) app.remember()
            val original = app.states.value
            assertEquals(montrealFr, original.selection)
            assertEquals(captureTime, original.latest?.downloadedAt)
            assertIs<WarningStatus.Active>(original.warnings)
            val disk = file.contents
            app.changeArea()
            app.editArea(AreaDraft(Language.EN, "Ottawa"))
            assertEquals(original, app.states.value)
            app.cancelArea()
            assertNull(app.draft.value)
            assertEquals(original, app.states.value)
            assertEquals(2, calls)
            assertEquals(disk, file.contents)
            assertEquals(if (save) 1 else 0, file.writes)
        }
    }

    @Test fun aPendingRequestCanFinishInThePickerAndExpiredWarningsStayExpired() = runTest {
        var time = captureTime
        val pending = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        var calls = 0
        val reader = EcccReader({ url ->
            if (++calls == 2) started.complete(Unit)
            pending.await()
            ecccSamples.getValue(if ("weather-alerts" in url) "montreal-alerts.json" else "qc-147.json")
        }, { time })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        val job = launch { app.refresh() }
        started.await()
        app.changeArea()
        app.cancelArea()
        assertTrue(app.states.value.loading)
        app.changeArea()
        pending.complete(Unit)
        job.join()
        val original = app.states.value.latest
        assertNotNull(original)
        assertIs<WarningStatus.Active>(app.states.value.warnings)
        time += 11.minutes
        app.cancelArea()
        time = captureTime
        app.ageWarnings(time)
        assertIs<WarningStatus.Outdated>(app.states.value.warnings)
        assertSame(original, app.states.value.latest)
        assertEquals(2, calls)
    }

    @Test fun sameAreaReturnsLiveWhileAnotherSavedSiteInvalidatesLateWork() = runTest {
        val file = MemoryFile()
        val device = TestDevice()
        val saved = Samples.novaScotiaForecast
        val other = Samples.ontarioForecast
        val pending = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val app = WeatherController({ choice ->
            if (device.requests.size == 2) {
                started.complete(Unit)
                pending.await()
            }
            device.reader(saved, other)(choice)
        }, device.clock, local = LocalWeather(file))
        app.select(saved.selection)
        app.refresh()
        app.remember()
        val disk = file.contents
        app.changeArea()
        app.chooseSaved(saved.selection)
        assertFalse(app.states.value.cached)
        assertNull(app.draft.value)
        app.select(other.selection)
        app.refresh()
        val previous = app.states.value
        app.changeArea()
        app.select(other.selection)
        assertEquals(previous, app.states.value)
        val job = launch { app.refresh() }
        started.await()
        app.changeArea()
        app.chooseSaved(saved.selection)
        val recovered = app.states.value
        assertTrue(recovered.cached)
        assertEquals(saved, recovered.latest?.forecast)
        pending.complete(Unit)
        job.join()
        assertEquals(recovered, app.states.value)
        assertEquals(disk, file.contents)
        assertEquals(1, file.writes)
        assertEquals(3, device.requests.size)
        app.changeArea()
        app.editArea(AreaDraft(Language.EN, "Windsor"))
        app.clear()
        app.cancelArea()
        app.chooseSaved(saved.selection)
        assertEquals(WeatherState(), app.states.value)
        assertNull(app.draft.value)
        assertNull(file.contents)
    }
}
