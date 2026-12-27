package weather

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.*

class PrivateWeatherFileTest {
    @Test fun restartWithRealStorageAndOriginalProviderData() = runTest {
        val fs = FileSystem.SYSTEM
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "weather-app-${Random.nextLong()}"
        fs.createDirectory(path, mustCreate = true)
        try {
            var calls = 0
            val reader = EcccReader({ calls++; ecccSamples.getValue("qc-147.json") }, { captureTime })
            suspend fun start() = WeatherController(reader.fetchForecast, reader.now,
                local = localWeather(path.toString())).apply { restore() }
            val app = start()
            app.select(montrealFr)
            app.refresh()
            assertTrue(fs.list(path).isEmpty())
            assertEquals(WeatherState(), start().states.value)
            app.remember()
            val cold = start()
            assertTrue(cold.states.value.cached)
            assertEquals(app.states.value.latest, cold.states.value.latest)
            assertEquals(1, calls)
            cold.select(Samples.ontarioForecast.selection)
            cold.remember()
            val replaced = start()
            assertEquals(WeatherState(selection = Samples.ontarioForecast.selection), replaced.states.value)
            fs.write(path / "weather-v1.pending") { writeUtf8("interrupted") }
            replaced.clear()
            assertTrue(fs.list(path).isEmpty())
            assertEquals(WeatherState(), start().states.value)
        } finally {
            fs.deleteRecursively(path)
        }
    }

    @Test fun reopenRealFileAfterReplacementAndDeletion() = runTest {
        val fs = FileSystem.SYSTEM
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "weather-test-${Random.nextLong()}"
        fs.createDirectory(path, mustCreate = true)
        try {
            val slot = PrivateWeatherFile(path.toString())
            assertNull(slot.read())
            slot.replace("first")
            slot.replace("Montréal · 0 °C")
            assertEquals("Montréal · 0 °C", PrivateWeatherFile(path.toString()).read())
            assertEquals(1, fs.list(path).size)
            slot.erase()
            assertTrue(fs.list(path).isEmpty())
            assertNull(PrivateWeatherFile(path.toString()).read())
        } finally {
            fs.deleteRecursively(path)
        }
    }
}
