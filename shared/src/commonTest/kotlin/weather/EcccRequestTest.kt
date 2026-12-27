package weather

import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class EcccRequestTest {
    private val montreal = Selection(SiteId("ECCC", "s0000635"), Language.FR)
    private val time = Instant.parse("2026-12-27T15:37:50Z")

    @Test
    fun onlyExplicitRequestsUseTheSelectedArea() = runTest {
        val calls = mutableListOf<String>()
        val details = mutableListOf<RequestDetails>()
        var clock = time
        val reader = EcccReader({ calls.add(it); "reply" }, { clock }, { details.add(it) })
        for (query in listOf("W", "Wi", "Win", "Windsor")) canadianCatalogue.search(query)
        val novaScotia = canadianCatalogue.search("Windsor NS").single()
        val next = Selection(novaScotia.id, Language.EN)
        assertTrue(calls.isEmpty())
        assertTrue(details.isEmpty())

        reader.request(montreal, Purpose.FORECAST) { _, body -> body }.getOrThrow()
        clock += 1.minutes
        reader.request(next, Purpose.FORECAST) { _, body -> body }.getOrThrow()
        reader.request(montreal, Purpose.WARNINGS) { _, body -> body }.getOrThrow()
        assertEquals(listOf(
            "https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json",
            "https://api.weather.gc.ca/collections/citypageweather-realtime/items/ns-15?f=json",
            "https://api.weather.gc.ca/collections/weather-alerts/items?bbox=-73.55,45.51,-73.55,45.51&limit=50&f=json",
        ), calls)
        assertEquals(listOf(
            RequestDetails(calls[0], montreal, time, Purpose.FORECAST),
            RequestDetails(calls[1], next, clock, Purpose.FORECAST),
            RequestDetails(calls[2], montreal, clock, Purpose.WARNINGS),
        ), details)
    }

    @Test
    fun unavailableUnknownAndForeignIdsCannotSend() = runTest {
        val reader = EcccReader({ fail("unexpected network") }, { time }, { fail("unexpected attempt") })
        for (id in listOf(SiteId("ECCC", "s0000140"), SiteId("ECCC", "../other"), SiteId("other", "s0000635"))) {
            val result = reader.request(montreal.copy(site = id), Purpose.FORECAST) { _, _ -> Unit }
            assertEquals(WeatherError.INVALID_RESPONSE, assertIs<WeatherRequestException>(result.exceptionOrNull()).error)
        }
    }

    @Test
    fun errorsStayTypedAndCancellationPropagates() = runTest {
        for (error in listOf(WeatherError.PROVIDER, WeatherError.TIMEOUT, WeatherError.OFFLINE)) {
            val reader = EcccReader({ throw WeatherRequestException(error) }, { time })
            val result = reader.request(montreal, Purpose.FORECAST) { _, _ -> fail("failed request decoded") }
            assertEquals(error, assertIs<WeatherRequestException>(result.exceptionOrNull()).error)
        }
        val cancelled = EcccReader({ throw CancellationException() }, { time })
        assertFailsWith<CancellationException> {
            cancelled.request(montreal, Purpose.FORECAST) { _, _ -> Unit }
        }
    }
}
