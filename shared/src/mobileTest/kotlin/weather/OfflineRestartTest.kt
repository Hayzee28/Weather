package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

class OfflineRestartTest {
    @Test fun realPrivateSlotReopensOnlyTheLastConfirmedReceiptThroughReadAndWriteFailures() = runTest {
        val fs = FileSystem.SYSTEM
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "weather-offline-${Random.nextLong()}"
        fs.createDirectory(path, mustCreate = true)
        try {
            val device = TestDevice()
            val report = Samples.ontarioForecast
            val disk = PrivateWeatherFile(path.toString())
            suspend fun launchOffline(file: LocalFile = PrivateWeatherFile(path.toString())) =
                WeatherController(device.reader(report), device.clock, local = LocalWeather(file)).apply { restore() }
            suspend fun checkRestart(expected: SavedArea?) {
                val calls = device.requests.size
                val cold = launchOffline()
                assertEquals(expected?.selection, cold.states.value.selection)
                assertEquals(expected?.latest, cold.states.value.latest)
                assertEquals(expected?.latest != null, cold.states.value.cached)
                assertEquals(expected, cold.local!!.state.value.area)
                assertEquals(calls, device.requests.size)
            }
            val seed = launchOffline()
            seed.select(report.selection)
            checkRestart(null)
            seed.remember()
            checkRestart(SavedArea(report.selection))
            assertTrue(device.requests.isEmpty())
            seed.refresh()
            val original = assertNotNull(seed.local!!.state.value.area)
            checkRestart(original)

            var readable = false
            var writable = false
            var attempts = 0
            val entered = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val delayed = object : LocalFile by disk {
                override suspend fun read(): String? {
                    check(readable)
                    entered.complete(Unit)
                    finish.await()
                    return disk.read()
                }
                override suspend fun replace(contents: String) {
                    attempts++
                    check(writable)
                    disk.replace(contents)
                }
            }
            val app = launchOffline(delayed)
            val slot = checkNotNull(app.local).state
            app.select(report.selection)
            device.now += 1.minutes
            app.refresh()
            readable = true
            val recovery = launch { app.restore() }
            entered.await()
            assertEquals(OfflineStatus.UNKNOWN, slot.value.offlineStatus(app.states.value))
            app.remember()
            assertEquals(0, attempts)
            checkRestart(original)
            finish.complete(Unit)
            recovery.join()
            assertEquals(0, attempts)
            assertEquals(OfflineStatus.EARLIER, slot.value.offlineStatus(app.states.value))
            app.remember()
            assertEquals(StorageProblem.SAVE, slot.value.problem)
            checkRestart(original)
            writable = true
            app.remember()
            val accepted = SavedArea(report.selection, Download(report, device.now))
            assertEquals(OfflineStatus.CURRENT, slot.value.offlineStatus(app.states.value))
            checkRestart(accepted)
            app.select(montrealFr)
            assertEquals(OfflineStatus.OTHER_SELECTION, slot.value.offlineStatus(app.states.value))
            checkRestart(accepted)
            assertEquals(montrealFr, app.states.value.selection)
            assertEquals(2, attempts)
            assertEquals(2, device.requests.size)
            assertEquals(listOf(path / "weather-v1.json"), fs.list(path))
        } finally {
            fs.deleteRecursively(path)
        }
    }
}
