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

    private val report = Samples.novaScotiaForecast
    private val saved = SavedArea(report.selection, Download(report, Samples.downloaded))

    private suspend fun seeded() = Disk().also { LocalWeather(it.disk).remember(saved) }

    @Test fun recreatingTheViewMidReadReusesTheSameLaunchAndRecoversFrench() = runTest {
        val file = seeded()
        val original = file.disk.contents
        val local = LocalWeather(file)
        var requests = 0
        val app = WeatherController({ requests++; error("Unexpected forecast") }, { Samples.downloaded },
            { requests++; error("Unexpected warning check") }, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        val first = launch { session.open() }
        runCurrent()
        assertEquals(1, file.reads)
        first.cancel()
        val second = launch { session.open() }
        runCurrent()
        assertFalse(session.initialized)
        assertNull(app.states.value.selection)
        file.release.complete(Unit)
        runCurrent()
        assertTrue(second.isCompleted)
        assertTrue(session.initialized)
        assertTrue(app.states.value.cached)
        assertEquals(saved.selection, app.states.value.selection)
        assertEquals(saved.latest, app.states.value.latest)
        app.changeArea()
        session.open()
        assertEquals(AreaDraft(Language.FR), app.draft.value)
        assertEquals(1, file.reads)
        assertEquals(1, file.disk.writes)
        assertEquals(original, file.disk.contents)
        assertEquals(0, file.erases)
        assertEquals(0, requests)
        session.close()
    }

    @Test fun immediateSuccessOrDamageRoutesToTheVerifiedContentOnly() = runTest {
        val original = assertNotNull(seeded().disk.contents)
        for ((raw, expected) in listOf(original to saved,
            original.replace(report.periods.first().label, "") to SavedArea(saved.selection), "{" to null)) {
            val file = Disk(MemoryFile(raw))
            file.release.complete(Unit)
            val device = TestDevice()
            val local = LocalWeather(file)
            val app = WeatherController(device.reader(), device.clock, local = local)
            val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
            val start = testScheduler.currentTime
            session.open()
            assertEquals(start, testScheduler.currentTime)
            assertTrue(session.initialized)
            assertEquals(expected?.selection, app.states.value.selection)
            assertEquals(expected?.latest, app.states.value.latest)
            assertEquals(if (raw == original) null else StorageProblem.CORRUPT, local.state.value.problem)
            assertEquals(1, file.reads)
            assertEquals(raw, file.disk.contents)
            assertEquals(0, file.disk.writes)
            assertEquals(0, file.erases)
            assertTrue(device.requests.isEmpty())
            session.close()
        }
    }

    @Test fun delayedFailureStaysProtectedUntilAnExplicitReadRetry() = runTest {
        val file = seeded()
        file.disk.failRead = true
        val device = TestDevice()
        val local = LocalWeather(file)
        val app = WeatherController(device.reader(), device.clock, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        launch { session.open() }
        runCurrent()
        assertFalse(session.initialized)
        file.release.complete(Unit)
        runCurrent()
        assertTrue(session.initialized)
        assertEquals(StorageProblem.READ, local.state.value.problem)
        assertFalse(local.state.value.canSave)
        file.disk.failRead = false
        session.open()
        assertNull(app.states.value.selection)
        assertEquals(1, file.reads)
        app.restore()
        assertEquals(2, file.reads)
        assertEquals(saved, local.state.value.area)
        assertEquals(saved.latest, app.states.value.latest)
        assertTrue(local.state.value.canSave)
        assertTrue(device.requests.isEmpty())
        assertEquals(1, file.disk.writes)
        assertEquals(0, file.erases)
        session.close()
    }

    @Test fun closingTheWindowCancelsThePendingRead() = runTest {
        val file = seeded()
        val device = TestDevice()
        val local = LocalWeather(file)
        val app = WeatherController(device.reader(), device.clock, local = local)
        val session = WeatherSession(local, app, StandardTestDispatcher(testScheduler))
        val pending = launch { session.open() }
        runCurrent()
        session.close()
        file.release.complete(Unit)
        runCurrent()
        assertTrue(pending.isCancelled)
        assertFalse(session.initialized)
        assertNull(app.states.value.selection)
        assertEquals(StorageState(), local.state.value)
        assertEquals(1, file.reads)
        assertEquals(1, file.disk.writes)
        assertTrue(device.requests.isEmpty())
    }
}
