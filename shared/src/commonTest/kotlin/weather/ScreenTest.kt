package weather

import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ScreenTest {
    @Test
    fun choosingAResultAndChangingLanguageStayOfflineUntilRequested() = runTest {
        val device = TestDevice()
        val controller = WeatherController(device.reader(Samples.ontarioForecast), device.clock)
        controller.refresh()
        controller.select(Selection(SiteId("ECCC", "s0000140"), Language.EN))
        assertNull(controller.states.value.selection)
        val matches = assertIs<SearchResult.Matches>(canadianCatalogue.results("Windsor"))
        val area = matches.entries.single { it.id == Samples.ontario.id }
        controller.select(Selection(area.id, Language.EN))
        assertTrue(device.requests.isEmpty())
        controller.refresh()
        val accepted = controller.states.value
        assertEquals(Samples.ontarioForecast, accepted.latest?.forecast)
        assertEquals("Windsor, ON", area.label(Language.EN))
        controller.select(Selection(area.id, Language.FR))
        assertEquals(Language.FR, controller.states.value.selection?.language)
        assertSame(accepted.latest, controller.states.value.displayed)
        assertEquals(Language.EN, controller.states.value.displayed?.forecast?.selection?.language)
        controller.select(Selection(area.id, Language.EN))
        assertEquals(accepted, controller.states.value)
        assertEquals(listOf(Samples.ontarioForecast.selection), device.requests)
    }

    @Test
    fun originalMontrealReadingAndSourceAreIdenticalOnEachTarget() = runTest {
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
        val controller = WeatherController(reader.fetchForecast, reader.now)
        controller.select(montrealFr)
        controller.refresh()
        val report = assertNotNull(controller.states.value.latest).forecast
        val place = assertNotNull(canadianCatalogue.select(report.selection.site))
        assertEquals("Montréal, QC", place.label(Language.FR))
        val observation = assertNotNull(report.conditions)
        assertEquals("2 °C", observation.reading(Language.FR))
        assertEquals("Généralement nuageux", observation.description)
        assertEquals("2026-12-27  ·  10:00 UTC-05:00", place.localStamp(assertNotNull(observation.observedAt)))
        assertEquals(Samples.credit, report.credit)
    }

    @Test
    fun renderZeroNegativeAndUnknownReadingsDistinctly() {
        fun temp(value: Double?) = Conditions(null, value, null)
        assertNull(temp(null).reading(Language.FR))
        assertEquals("-12,7 °C", temp(-12.7).reading(Language.FR))
        assertEquals("-12.7 °C", temp(-12.7).reading(Language.EN))
        assertEquals("0 °C", temp(0.0).reading(Language.EN))
    }
}
