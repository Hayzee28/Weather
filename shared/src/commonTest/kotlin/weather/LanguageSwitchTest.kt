package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class LanguageSwitchTest {
    private val english = montrealFr.copy(language = Language.EN)
    private val file = MemoryFile()
    private var calls = 0
    private var time = captureTime
    private var forecast = ecccSamples.getValue("qc-147.json")
    private var alerts = ecccSamples.getValue("montreal-alerts.json")
    private var hold: suspend () -> Unit = {}

    private fun session(): WeatherController {
        val reader = EcccReader({ url ->
            calls++
            hold()
            if ("weather-alerts" in url) alerts else forecast
        }, { time })
        return WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = LocalWeather(file))
    }

    @Test fun roundTripWithAnInFlightRefreshAndAColdSingleLanguageRecord() = runTest {
        val app = session()
        app.select(english)
        app.refresh()
        val live = app.states.value
        assertNotNull(live.latest)
        assertIs<WarningStatus.Active>(live.warnings)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        hold = { if (calls == 4) started.complete(Unit); release.await() }
        val job = launch { app.refresh() }
        started.await()
        app.select(montrealFr)
        app.select(english)
        release.complete(Unit)
        job.join()
        assertEquals(live.latest, app.states.value.latest)
        assertEquals(live.warnings, app.states.value.warnings)
        assertEquals(4, calls)
        assertEquals(0, file.writes)

        app.refresh()
        app.remember()
        val cold = session()
        cold.restore()
        val saved = cold.states.value
        cold.select(montrealFr)
        assertNull(cold.states.value.latest)
        assertEquals(saved.latest, cold.states.value.displayed)
        assertTrue(cold.states.value.cached)
        cold.select(english)
        assertEquals(saved, cold.states.value)
        assertEquals(6, calls)
        assertEquals(1, file.writes)
    }
}
