package weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURLSessionConfiguration

/** The normal and acceptance apps build the same transport and private session. */
@OptIn(ExperimentalForeignApi::class)
internal fun appleWeatherClient(configure: NSURLSessionConfiguration.() -> Unit = {}) = HttpClient(Darwin) {
    weatherDefaults()
    engine {
        configureSession {
            setURLCache(null)
            setURLCredentialStorage(null)
            setHTTPCookieStorage(null)
            configure()
        }
    }
}
