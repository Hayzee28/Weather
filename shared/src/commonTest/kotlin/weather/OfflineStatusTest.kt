package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

class OfflineStatusTest {
    private val disk = MemoryFile()
    private val device = TestDevice()
    private val report = Samples.ontarioForecast
    private val choice = report.selection

    private suspend fun open(file: LocalFile = disk) = WeatherController(
        device.reader(report, Samples.novaScotiaForecast), device.clock, local = LocalWeather(file)
    ).apply { restore() }

    @Test fun recoveringTheSameAreaCanStillLeaveADifferentForecastOnDisk() = runTest {
        for (withReport in listOf(false, true)) {
            val old = SavedArea(choice, if (withReport) Download(report, device.now) else null)
            LocalWeather(disk).remember(old)
            disk.failRead = true
            val app = open()
            val slot = checkNotNull(app.local).state
            assertEquals(StorageProblem.READ, slot.value.problem)
            assertEquals(OfflineStatus.UNKNOWN, slot.value.offlineStatus(app.states.value))
            app.select(choice)
            device.now += 1.minutes
            app.refresh()
            val live = assertNotNull(app.states.value.latest)
            val writes = disk.writes
            val calls = device.requests.size
            app.remember()
            disk.failRead = false
            app.restore()
            assertEquals(old, slot.value.area)
            assertEquals(if (withReport) OfflineStatus.DIFFERENT else OfflineStatus.AREA_ONLY,
                slot.value.offlineStatus(app.states.value))
            assertEquals(old.latest, open().states.value.latest)
            assertEquals(live, app.states.value.latest)
            assertNotEquals(old.latest, live)
            assertEquals(writes, disk.writes)
            app.remember()
            assertEquals(live, open().states.value.latest)
            assertEquals(OfflineStatus.CURRENT, slot.value.offlineStatus(app.states.value))
            assertEquals(writes + 1, disk.writes)
            assertEquals(calls, device.requests.size)
        }
    }

    @Test fun failedReplacementKeepsTheSavedCityAndItsReceipt() = runTest {
        val app = open()
        app.select(choice)
        app.remember()
        assertTrue(device.requests.isEmpty())
        assertEquals(SavedArea(choice), open().local!!.state.value.area)
        app.refresh()
        val saved = SavedArea(choice, assertNotNull(app.states.value.latest))
        assertEquals(saved, open().local!!.state.value.area)
        app.select(Samples.novaScotiaForecast.selection)
        disk.failSave = true
        app.remember()
        val slot = checkNotNull(app.local).state.value
        assertEquals(StorageProblem.SAVE, slot.problem)
        assertEquals(saved, slot.area)
        assertEquals(OfflineStatus.OTHER_SELECTION, slot.offlineStatus(app.states.value))
        assertEquals("Windsor, ON · English", saved.selection.savedLabel(Language.FR))
        assertEquals("Windsor, NS · Français", Samples.novaScotiaForecast.selection.savedLabel(Language.EN))
        assertEquals(saved, open().local!!.state.value.area)
        assertEquals(Samples.novaScotiaForecast.selection, app.states.value.selection)
    }

    @Test fun pendingDownloadBecomesAvailableOnlyAfterTheFileChanges() = runTest {
        val writing = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val slow = object : LocalFile by disk {
            override suspend fun replace(contents: String) {
                writing.complete(Unit)
                finish.await()
                disk.replace(contents)
            }
        }
        LocalWeather(disk).remember(SavedArea(choice))
        val app = open(slow)
        val update = launch { app.refresh() }
        writing.await()
        val live = assertNotNull(app.states.value.latest)
        assertNull(open().states.value.latest)
        val slot = checkNotNull(app.local).state
        assertEquals(SavedArea(choice), slot.value.area)
        assertEquals(OfflineStatus.AREA_ONLY, slot.value.offlineStatus(app.states.value))
        finish.complete(Unit)
        update.join()
        assertEquals(live, slot.value.area?.latest)
        assertEquals(live, open().states.value.latest)
    }

    @Test fun equalityIncludesForecastContentsAndHandlesClockCorrections() {
        val shown = Download(report, device.now)
        val state = WeatherState(selection = choice, latest = shown)
        assertEquals(OfflineStatus.SESSION, StorageState().offlineStatus(state))
        assertEquals(OfflineStatus.UNKNOWN, StorageState(problem = StorageProblem.ERASE).offlineStatus(state))
        assertEquals(OfflineStatus.UNKNOWN, StorageState(problem = StorageProblem.CORRUPT).offlineStatus(state))
        for (stored in listOf(shown.copy(downloadedAt = device.now + 1.minutes),
            shown.copy(forecast = report.copy(conditions = null)))) {
            val slot = StorageState(SavedArea(choice, stored))
            assertEquals(OfflineStatus.DIFFERENT, slot.offlineStatus(state))
        }
        val saved = StorageState(SavedArea(choice, shown.copy()))
        assertEquals(OfflineStatus.CURRENT, saved.offlineStatus(state.copy(cached = true)))
        val fallback = WeatherState(selection = choice.copy(language = Language.FR), otherLanguage = shown)
        assertEquals(OfflineStatus.CURRENT, saved.offlineStatus(fallback))
        for (status in OfflineStatus.entries) assertNotEquals(status.label.en, status.label.fr)
    }
}
