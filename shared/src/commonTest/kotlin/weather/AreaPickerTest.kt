package weather

import kotlinx.coroutines.test.runTest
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
            app.select(null)
            assertNull(app.states.value.latest)
            assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
            assertEquals(2, calls)
            assertEquals(disk, file.contents)
            assertEquals(if (save) 1 else 0, file.writes)
        }
    }
}
