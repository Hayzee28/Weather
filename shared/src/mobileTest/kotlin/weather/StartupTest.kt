package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class StartupTest {
    private class Disk(val disk: MemoryFile = MemoryFile()) : LocalFile by disk {
        var reads = 0
        var erases = 0
        val release = CompletableDeferred<Unit>()
        override suspend fun read(): String? {
            reads++
            release.await()
            return disk.read()
        }
        override suspend fun erase() {
            erases++
            disk.erase()
        }
    }

    @Test fun noPickerOrCityIsReadyBeforeThePrivateReadCompletes() = runTest {
        val file = Disk()
        val device = TestDevice()
        val local = LocalWeather(file)
        val app = WeatherController(device.reader(), device.clock, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        val transitions = mutableListOf<Boolean>()
        val launch = launch {
            transitions += session.initialized
            session.open()
            transitions += session.initialized
        }
        runCurrent()
        assertEquals(1, file.reads)
        assertEquals(listOf(false), transitions)
        assertFalse(launch.isCompleted)
        assertNull(app.states.value.selection)
        file.release.complete(Unit)
        runCurrent()
        assertTrue(launch.isCompleted)
        assertEquals(listOf(false, true), transitions)
        assertEquals(WeatherState(), app.states.value)
        assertTrue(device.requests.isEmpty())
        assertEquals(0, file.disk.writes)
        assertEquals(0, file.erases)
        session.close()
    }
}
