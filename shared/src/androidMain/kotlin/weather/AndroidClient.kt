package weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

internal fun androidWeatherClient(
    beforeConnect: okhttp3.Interceptor? = null,
    audit: okhttp3.Interceptor? = null,
) = HttpClient(OkHttp) {
    weatherDefaults()
    engine {
        config {
            followRedirects(false)
            followSslRedirects(false)
            retryOnConnectionFailure(false)
            cache(null)
            if (beforeConnect != null) addInterceptor(beforeConnect)
            if (audit != null) addNetworkInterceptor(audit)
        }
    }
}
