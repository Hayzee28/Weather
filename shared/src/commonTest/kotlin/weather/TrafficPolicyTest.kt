package weather

import kotlin.test.*

class TrafficPolicyTest {
    private val warnings = "https://api.weather.gc.ca/collections/weather-alerts/items?bbox=-73.55,45.51,-73.55,45.51&limit=50&f=json"
    private val forecast = "https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json"
    private val normal = listOf("Host" to "api.weather.gc.ca")
    private val valid = normal + ("cAcHe-CoNtRoL" to "no-cache")

    @Test fun absentConflictingAndUnexpectedHeadersNeverReachTheTransport() {
        var calls = 0
        val wrong = "Cache-Control" to "max-age=60"
        for (headers in listOf(normal, normal + wrong, valid + wrong,
            valid + valid.last(), valid + ("X-Extra" to "value"))) {
            assertNull(verifiedRequest(warnings, "GET", false, headers) { calls++ })
        }
        assertNull(verifiedRequest(warnings, "POST", false, valid) { calls++ })
        assertNull(verifiedRequest(warnings, "GET", true, valid) { calls++ })
        assertNull(verifiedRequest(forecast + "&other=1", "GET", false, valid) { calls++ })
        assertEquals(0, calls)
    }

    @Test fun revalidationRequiredOnlyForWarnings() {
        val forwarded = mutableListOf<String>()
        verifiedRequest(warnings, "GET", false, valid) { forwarded.add(it) }
        verifiedRequest(forecast, "GET", false, normal) { forwarded.add(it) }
        assertEquals(listOf("warnings", "forecast"), forwarded)
    }
}
