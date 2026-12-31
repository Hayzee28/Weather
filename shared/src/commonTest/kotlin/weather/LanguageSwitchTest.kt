package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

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

    @Test fun sameResponsePreservesAllTimesAndOnlyTheExplicitLanguageIsSaved() = runTest {
        val app = session()
        app.select(english)
        app.refresh()
        val original = app.states.value
        val first = assertNotNull(original.latest)
        val warning = assertIs<WarningStatus.Active>(original.warnings)
        time += 1.minutes
        app.select(montrealFr)
        val french = assertNotNull(app.states.value.latest)
        assertEquals(montrealFr, french.forecast.selection)
        assertEquals("Généralement nuageux", french.forecast.conditions?.description)
        assertEquals(first.downloadedAt, french.downloadedAt)
        assertEquals(first.forecast.issuedAt, french.forecast.issuedAt)
        assertEquals(first.forecast.conditions?.observedAt, french.forecast.conditions?.observedAt)
        val translated = assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertEquals("bulletin météorologique spécial", translated.notices.single().headline)
        assertEquals(warning.checkedAt, translated.checkedAt)
        assertEquals(warning.notices.single().issuedAt, translated.notices.single().issuedAt)
        assertEquals(warning.notices.single().expiresAt, translated.notices.single().expiresAt)
        assertEquals(0, file.writes)
        app.remember()
        app.select(english)
        assertEquals(original, app.states.value)
        assertEquals(1, file.writes)
        val raw = assertNotNull(file.contents)
        for (absent in listOf("Mostly Cloudy", "alternate", "warningHints", warning.notices.single().id,
            "special weather statement", "bulletin météorologique spécial")) assertFalse(absent in raw)
        val cold = session()
        cold.restore()
        assertEquals(french, cold.states.value.latest)
        assertNull(cold.states.value.otherLanguage)
        assertEquals(WarningStatus.Unavailable, cold.states.value.warnings)
        assertEquals(2, calls)
    }

    @Test fun malformedAlternateTextKeepsTheOriginalAndCannotRenewAnExpiredNotice() = runTest {
        val feature = Json.parseToJsonElement(forecast).jsonObject
        val data = feature.getValue("properties").jsonObject
        val names = data.getValue("name").jsonObject.with("fr", JsonPrimitive("Wrong city"))
        forecast = feature.with("properties", data.with("name", names)).toString()
        alerts = alerts.replace("alert_text_fr", "missing_fr")
        val app = session()
        app.select(english)
        app.refresh()
        val original = app.states.value
        val first = assertNotNull(original.latest)
        assertIs<WarningStatus.Active>(original.warnings)
        app.select(montrealFr)
        val fallback = app.states.value
        assertSame(first, fallback.displayed)
        assertEquals(original.warnings, fallback.warnings)
        app.remember()
        assertEquals(0, file.writes)
        time += 11.minutes
        app.select(english)
        time = captureTime
        app.select(montrealFr)
        assertIs<WarningStatus.Outdated>(app.states.value.warnings)
        app.select(Samples.ontarioForecast.selection)
        assertNull(app.states.value.displayed)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        app.clear()
        assertEquals(WeatherState(), app.states.value)
        assertEquals(2, calls)
    }

    @Test fun laterChoiceWinsEvenWhenOldBilingualRepliesArriveLast() = runTest {
        val app = session()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        hold = { if (calls == 2) started.complete(Unit); release.await() }
        app.select(english)
        val old = launch { app.refresh() }
        started.await()
        app.select(montrealFr)
        hold = {}
        app.refresh()
        val french = app.states.value
        assertEquals(montrealFr, french.latest?.forecast?.selection)
        time += 1.minutes
        release.complete(Unit)
        old.join()
        assertEquals(french, app.states.value)
        app.select(english)
        assertEquals(captureTime, app.states.value.latest?.downloadedAt)
        assertEquals(4, calls)
        app.clear()
        app.select(montrealFr)
        assertNull(app.states.value.displayed)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        assertEquals(0, file.writes)
    }

    @Test fun explicitlyOpeningASavedLanguageCanReplaceAFallbackForTheSameSite() = runTest {
        val app = session()
        app.select(english)
        app.refresh()
        app.remember()
        val original = app.states.value.latest
        app.select(montrealFr)
        forecast = forecast.replace("Mostly Cloudy", "")
        time += 1.minutes
        app.refresh()
        app.select(english)
        assertEquals(montrealFr, app.states.value.displayed?.forecast?.selection)
        app.changeArea()
        app.chooseSaved(english)
        assertTrue(app.states.value.cached)
        assertEquals(original, app.states.value.latest)
        assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertEquals(1, file.writes)
        assertEquals(4, calls)
    }
}
