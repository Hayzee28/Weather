package weather

import android.util.Log

/** Exercise the regular Android transport on a disposable emulator. Never print a URL, ID or header. */
internal actual fun platformWeatherClient() = androidWeatherClient { chain ->
    val request = chain.request()
    verifiedRequest(request.url.toString(), request.method, request.body != null, request.headers) { purpose ->
        Log.i("WeatherPrivacy", "Verified $purpose")
        chain.proceed(request)
    } ?: run {
        Log.e("WeatherPrivacy", "Unexpected outbound request")
        throw java.io.IOException("Unexpected outbound request")
    }
}
