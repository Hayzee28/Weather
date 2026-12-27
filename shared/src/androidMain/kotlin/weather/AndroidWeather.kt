package weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

internal actual fun platformWeatherClient() = HttpClient(OkHttp) {
    weatherDefaults()
    engine {
        config {
            followRedirects(false)
            followSslRedirects(false)
            retryOnConnectionFailure(false)
            cache(null)
        }
    }
}
