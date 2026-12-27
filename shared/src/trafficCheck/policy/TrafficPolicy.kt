package weather

private val allowedHeaders = mapOf(
    "accept" to "application/geo+json, application/json",
    "user-agent" to "Weather/1 (+https://github.com/Hayzee28/Weather)",
    "cache-control" to "no-cache",
    "host" to "api.weather.gc.ca",
    "connection" to "Keep-Alive",
    "accept-encoding" to "gzip",
    "accept-charset" to "UTF-8",
)

/** The traffic build and its offline tests share this gate. Never forward a rejected request. */
internal fun <T : Any> verifiedRequest(
    url: String, method: String, hasBody: Boolean, headers: Iterable<Pair<String, String>>,
    proceed: (String) -> T,
): T? {
    if (method != "GET" || hasBody) return null
    val purpose = when (url) {
        "https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json" -> "forecast"
        "https://api.weather.gc.ca/collections/weather-alerts/items?bbox=-73.55,45.51,-73.55,45.51&limit=50&f=json" -> "warnings"
        else -> return null
    }
    var revalidate = false
    for ((name, value) in headers) {
        val key = name.lowercase()
        if (allowedHeaders[key]?.equals(value, ignoreCase = true) != true) return null
        if (key == "cache-control") {
            if (revalidate) return null
            revalidate = true
        }
    }
    if (purpose == "warnings" && !revalidate) return null
    return proceed(purpose)
}
