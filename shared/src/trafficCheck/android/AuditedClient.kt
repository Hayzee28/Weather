package weather

import android.util.Log

/** Exercise the regular Android transport on a disposable emulator. Never print a URL, ID or header. */
internal actual fun platformWeatherClient() = androidWeatherClient { chain ->
    val request = chain.request()
    val approved = when (request.url.toString()) {
        "https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json" -> "forecast"
        "https://api.weather.gc.ca/collections/weather-alerts/items?bbox=-73.55,45.51,-73.55,45.51&limit=50&f=json" -> "warnings"
        else -> null
    }
    val allowed = mapOf(
        "accept" to "application/geo+json, application/json",
        "user-agent" to "Weather/1 (+https://github.com/Hayzee28/Weather)",
        "cache-control" to "no-cache",
        "host" to "api.weather.gc.ca",
        "connection" to "Keep-Alive",
        "accept-encoding" to "gzip",
        "accept-charset" to "UTF-8",
    )
    val expected = approved != null && request.method == "GET" && request.body == null &&
        request.headers.all { (name, value) -> allowed[name.lowercase()]?.equals(value, ignoreCase = true) == true }
    if (!expected) {
        Log.e("WeatherPrivacy", "Unexpected outbound request")
        throw java.io.IOException("Unexpected outbound request")
    }
    Log.i("WeatherPrivacy", "Verified $approved")
    chain.proceed(request)
}
