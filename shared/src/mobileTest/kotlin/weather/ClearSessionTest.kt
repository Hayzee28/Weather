package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ClearSessionTest {
    @Test fun aRetainedWindowRejectsDuplicateTapsAndLateRepliesThenRemovesBothFilesOnRetry() = runTest {
        val fs = FileSystem.SYSTEM
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "weather-clear-${Random.nextLong()}"
        fs.createDirectory(path, mustCreate = true)
        val disk = PrivateWeatherFile(path.toString())
        val erasing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val responses = CompletableDeferred<Unit>()
        var erases = 0
        var calls = 0
        val local = LocalWeather(object : LocalFile by disk {
            override suspend fun erase() {
                if (++erases == 1) {
                    erasing.complete(Unit)
                    release.await()
                    error("Delayed erase failure")
                }
                disk.erase()
            }
        })
        lateinit var app: WeatherController
        val reader = EcccReader({ url ->
            calls++
            responses.await()
            ecccSamples.getValue(if ("weather-alerts" in url) "montreal-alerts.json" else "qc-147.json")
        }, { captureTime }) { app.attempted(it) }
        app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        try {
            app.select(montrealFr)
            app.remember()
            fs.write(path / "weather-v1.pending") { writeUtf8("interrupted") }
            session.requestWeather()
            runCurrent()
            assertNotNull(app.states.value.lastRequest)
            app.changeArea()
            app.editArea(AreaDraft(Language.FR, "Ottawa"))

            repeat(2) { session.clearLocalData(null) }
            erasing.await()
            val reattached = session.controller
            assertEquals(ClearStatus.Working(Language.FR), reattached.clearStatus.value)
            assertEquals(WeatherState(), reattached.states.value)
            assertNull(reattached.draft.value)
            assertEquals(2, fs.list(path).size)
            responses.complete(Unit)
            runCurrent()
            assertEquals(WeatherState(), reattached.states.value)

            release.complete(Unit)
            val failed = reattached.clearStatus.first { it is ClearStatus.Failed }
            assertEquals(ClearStatus.Failed(Language.FR), failed)
            session.clearLocalData(null) // A stale tap on the original button.
            runCurrent()
            assertEquals(1, erases)
            assertFalse(local.state.value.canSave)
            assertEquals(2, fs.list(path).size)
            repeat(2) { session.clearLocalData(failed) }
            val complete = reattached.clearStatus.first { it is ClearStatus.Complete }
            assertEquals(ClearStatus.Complete(Language.FR), complete)
            assertEquals(2, erases)
            assertEquals(StorageState(), local.state.value)
            assertTrue(fs.list(path).isEmpty())

            val cold = WeatherController(reader.fetchForecast, reader.now, local = localWeather(path.toString()))
            cold.restore()
            assertEquals(WeatherState(), cold.states.value)
            assertNull(cold.draft.value)
            assertNull(cold.clearStatus.value)
            assertEquals(2, calls)
        } finally {
            release.complete(Unit)
            responses.complete(Unit)
            session.close()
            fs.deleteRecursively(path)
        }
    }
}
