package weather

import kotlinx.coroutines.test.runTest
import kotlin.test.*

internal class MemoryFile(var contents: String? = null) : LocalFile {
    var writes = 0
    var failSave = false
    var failErase = false
    var failRead = false
    override suspend fun read(): String? {
        check(!failRead)
        return contents
    }
    override suspend fun replace(contents: String) {
        check(!failSave)
        this.contents = contents
        writes++
    }
    override suspend fun erase() {
        check(!failErase)
        contents = null
    }
}

class LocalWeatherTest {
    private val file = MemoryFile()
    private val device = TestDevice()
    private val on = Samples.ontarioForecast.selection
    private val ns = Samples.novaScotiaForecast.selection
    private suspend fun reopen() = WeatherController(device.reader(), device.clock,
        local = LocalWeather(file)).apply { restore() }

    @Test fun unrememberedPlaceDisappears() = runTest {
        val app = reopen()
        app.select(on)
        assertNotEquals(app.states.value.selection, app.local!!.state.value.area?.selection)
        assertNull(reopen().states.value.selection)
        assertEquals(0, file.writes)
        assertNull(file.contents)
    }

    @Test fun onlyAnotherExplicitSaveReplacesThePreviousChoice() = runTest {
        val app = reopen()
        app.select(on)
        app.remember()
        app.select(ns)
        assertNotEquals(app.states.value.selection, app.local!!.state.value.area?.selection)
        assertEquals(on, reopen().states.value.selection)
        app.remember()
        assertEquals(ns, reopen().states.value.selection)
        assertEquals(2, file.writes)
        assertFalse(file.contents!!.contains(on.site.code))
    }

    @Test fun languageAndSourceArePartOfTheChoice() = runTest {
        val app = reopen()
        app.select(on)
        app.remember()
        app.select(on.copy(language = Language.FR))
        assertNotEquals(app.states.value.selection, app.local!!.state.value.area?.selection)
        assertFailsWith<IllegalArgumentException> { app.local!!.remember(SavedArea(on.copy(site = on.site.copy(source = "other")))) }
        assertEquals(on, reopen().states.value.selection)
    }

    @Test fun failedSaveKeepsOriginalChoiceAndReportsFailure() = runTest {
        val app = reopen()
        app.select(on)
        app.remember()
        file.failSave = true
        app.select(ns)
        app.remember()
        assertEquals(StorageProblem.SAVE, app.local!!.state.value.problem)
        assertEquals(on, reopen().states.value.selection)
        assertNotEquals(app.states.value.selection, app.local!!.state.value.area?.selection)
    }
}
