package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class EraseTest {
    private val file = MemoryFile()
    private val device = TestDevice()
    private val report = Samples.ontarioForecast
    private fun app(storage: LocalFile = file) =
        WeatherController(device.reader(report), device.clock, local = LocalWeather(storage))

    @Test fun readerDetailsAreEphemeralAndEraseAlsoWorksAfterRestart() = runTest {
        lateinit var controller: WeatherController
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, device.clock) { controller.attempted(it) }
        controller = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = LocalWeather(file))
        controller.select(montrealFr)
        controller.remember()
        assertNull(controller.states.value.lastRequest)
        controller.refresh()
        val details = assertNotNull(controller.states.value.lastRequest)
        assertEquals(montrealFr, details.selection)
        assertEquals(device.now, details.attemptedAt)
        assertEquals(Purpose.WARNINGS, details.purpose)
        assertTrue(details.destination.startsWith("https://api.weather.gc.ca/collections/weather-alerts/items?"))
        assertFalse(file.contents!!.contains("api.weather.gc.ca"))
        assertFalse(file.contents!!.contains("lastRequest"))
        val reboot = app().apply { restore() }
        assertNotNull(reboot.states.value.latest)
        assertNull(reboot.states.value.lastRequest)
        reboot.clear()
        assertNull(file.contents)
        assertEquals(WeatherState(), app().apply { restore() }.states.value)
    }

    @Test fun resetDuringBothRequestsRejectsLateSuccessEvenAfterReselecting() = runTest {
        val pending = CompletableDeferred<Unit>()
        lateinit var controller: WeatherController
        val reader = EcccReader({ pending.await(); ecccSamples.getValue("qc-147.json") }, device.clock) {
            controller.attempted(it)
        }
        controller = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = LocalWeather(file))
        controller.select(montrealFr)
        controller.remember()
        val job = launch { controller.refresh() }
        runCurrent()
        assertNotNull(controller.states.value.lastRequest)
        controller.clear()
        assertEquals(WeatherState(), controller.states.value)
        assertNull(file.contents)
        controller.select(montrealFr)
        pending.complete(Unit)
        job.join()
        assertEquals(WeatherState(selection = montrealFr), controller.states.value)
        assertNull(file.contents)
        assertNull(controller.local!!.state.value.area)
    }

    @Test fun pendingWriteFinishesBeforeEraseEvenIfTheScreenCloses() = runTest {
        val pending = CompletableDeferred<Unit>()
        val slow = object : LocalFile by file {
            override suspend fun replace(contents: String) {
                if (file.writes > 0) pending.await()
                file.replace(contents)
            }
        }
        val controller = app(slow)
        controller.select(report.selection)
        controller.remember()
        val fetch = launch { controller.refresh() }
        runCurrent()
        assertNotNull(controller.states.value.latest)
        val erase = launch { controller.clear() }
        runCurrent()
        assertEquals(WeatherState(), controller.states.value)
        erase.cancel()
        pending.complete(Unit)
        fetch.join()
        erase.join()
        assertNull(file.contents)
        assertNull(controller.local!!.state.value.area)
    }

    @Test fun slowFrenchEraseSeparatesAnEmptyViewFromAnEmptyFile() = runTest {
        for (fail in listOf(false, true)) {
            val disk = MemoryFile().apply { failErase = fail }
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val controller = app(object : LocalFile by disk {
                override suspend fun erase() {
                    started.complete(Unit)
                    release.await()
                    disk.erase()
                }
            })
            controller.select(montrealFr)
            controller.remember()
            val original = assertNotNull(disk.contents)
            assertEquals(Language.FR, controller.states.value.selection?.language)
            val erase = launch { controller.clear() }
            started.await()

            assertEquals(ClearStatus.Working(Language.FR), controller.clearStatus.value)
            assertNull(controller.draft.value)
            assertEquals(WeatherState(), controller.states.value)
            assertEquals(SavedArea(montrealFr), controller.local!!.state.value.area)
            assertEquals(original, disk.contents)
            controller.editArea(AreaDraft(Language.EN, "Windsor"))
            controller.select(report.selection)
            assertNull(controller.draft.value)
            assertNull(controller.states.value.selection)

            release.complete(Unit)
            erase.join()
            val outcome = controller.clearStatus.value
            if (fail) assertEquals(Language.FR, assertIs<ClearStatus.Failed>(outcome).language)
            else assertEquals(ClearStatus.Complete(Language.FR), outcome)
            assertEquals(if (fail) original else null, disk.contents)
            assertEquals(if (fail) StorageProblem.ERASE else null, controller.local.state.value.problem)
            assertEquals(!fail, controller.local.state.value.canSave)
            controller.select(report.selection)
            assertEquals(report.selection, controller.states.value.selection)
            assertEquals(if (fail) outcome else null, controller.clearStatus.value)
            assertTrue(device.requests.isEmpty())
        }
    }

    @Test fun retrySpeaksTheLanguageOfTheInitiatingSearchUntilRemovalIsConfirmed() = runTest {
        val controller = app()
        controller.select(report.selection)
        controller.remember()
        val original = assertNotNull(file.contents)
        controller.changeArea()
        controller.editArea(AreaDraft(Language.FR, "Montréal"))
        file.failErase = true
        controller.clear()
        assertEquals(Language.FR, assertIs<ClearStatus.Failed>(controller.clearStatus.value).language)
        assertNull(controller.draft.value)
        assertEquals(WeatherState(), controller.states.value)
        controller.select(montrealFr)
        controller.remember()
        assertEquals(original, file.contents)
        file.failErase = false
        controller.clear()
        assertEquals(ClearStatus.Complete(Language.FR), controller.clearStatus.value)
        assertNull(file.contents)
        assertEquals(WeatherState(), controller.states.value)
        controller.editArea(AreaDraft(Language.EN, "Windsor"))
        assertNull(controller.clearStatus.value)
        assertTrue(device.requests.isEmpty())
    }

    @Test fun failureToEraseIsVisibleAndRetryable() = runTest {
        val controller = app()
        controller.select(report.selection)
        controller.remember()
        file.failErase = true
        controller.clear()
        assertEquals(StorageProblem.ERASE, controller.local!!.state.value.problem)
        assertNotNull(file.contents)
        file.failErase = false
        controller.clear()
        assertEquals(StorageState(), controller.local!!.state.value)
        assertNull(file.contents)
    }

    @Test fun warningsThatArriveFirstWaitForTheNewForecast() = runTest {
        app().apply { select(report.selection); remember(); refresh() }
        val pending = CompletableDeferred<Unit>()
        val controller = WeatherController({ pending.await(); Result.success(report) }, device.clock,
            { WarningStatus.NoneReported(it, device.now) }, local = LocalWeather(file))
        controller.restore()
        val job = launch { controller.refresh() }
        runCurrent()
        assertTrue(controller.states.value.cached)
        assertEquals(WarningStatus.Unavailable, controller.states.value.warnings)
        pending.complete(Unit)
        job.join()
        assertIs<WarningStatus.NoneReported>(controller.states.value.warnings)
    }

    @Test fun finishingAWriteReconcilesOnlyTheMatchingCachedSelection() = runTest {
        for (other in listOf(false, true)) {
            val disk = MemoryFile()
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val slow = object : LocalFile by disk {
                override suspend fun replace(contents: String) {
                    if (disk.writes == 1) {
                        entered.complete(Unit)
                        release.await()
                    }
                    disk.replace(contents)
                }
            }
            val controller = app(slow)
            controller.select(report.selection)
            controller.refresh()
            controller.remember()
            device.now += 1.minutes
            val job = launch { controller.refresh() }
            entered.await()
            controller.select(null)
            val choice = if (other) report.selection.copy(language = Language.FR) else report.selection
            controller.select(choice)
            release.complete(Unit)
            job.join()
            val stored = assertNotNull(LocalWeather(disk).restore()?.latest)
            assertEquals(device.now, stored.downloadedAt)
            assertEquals(choice, controller.states.value.selection)
            assertEquals(if (other) null else stored, controller.states.value.latest)
        }
    }

    @Test fun delayedReplacementCannotUndoANewerRefreshOrResurrectFailedWrites() = runTest {
        for (mode in listOf("switch", "refresh", "failure")) {
            val disk = MemoryFile()
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val slow = object : LocalFile by disk {
                override suspend fun replace(contents: String) {
                    if (disk.writes == 1) {
                        entered.complete(Unit)
                        release.await()
                    }
                    disk.replace(contents)
                }
            }
            val controller = app(slow)
            controller.select(report.selection)
            controller.refresh()
            controller.remember()
            val original = controller.states.value.latest
            device.now += 1.minutes
            val pending = launch { controller.refresh() }
            entered.await()
            controller.select(null)
            controller.select(report.selection)
            device.now += 1.minutes
            val next = launch {
                when (mode) {
                    "refresh" -> controller.refresh()
                    "switch" -> controller.select(montrealFr)
                    "failure" -> disk.failSave = true
                }
            }
            runCurrent()
            release.complete(Unit)
            pending.join()
            next.join()
            val stored = LocalWeather(disk).restore()?.latest
            when (mode) {
                "switch" -> {
                    assertEquals(montrealFr, controller.states.value.selection)
                    assertNull(controller.states.value.latest)
                    assertEquals(device.now - 1.minutes, stored?.downloadedAt)
                }
                "refresh" -> {
                    assertEquals(device.now, stored?.downloadedAt)
                    assertEquals(stored, controller.states.value.latest)
                }
                "failure" -> {
                    assertEquals(original, stored)
                    assertEquals(original, controller.states.value.latest)
                    assertEquals(StorageProblem.SAVE, controller.local!!.state.value.problem)
                }
            }
        }
    }
}
