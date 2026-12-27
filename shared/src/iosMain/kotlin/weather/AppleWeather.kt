package weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi

@OptIn(ExperimentalForeignApi::class)
internal actual fun platformWeatherClient() = HttpClient(Darwin) {
    weatherDefaults()
    engine {
        configureSession {
            setURLCache(null)
            setURLCredentialStorage(null)
            setHTTPCookieStorage(null)
        }
    }
}
