package weather

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock

internal expect fun platformWeatherClient(): HttpClient

internal fun HttpClientConfig<*>.weatherDefaults() {
    followRedirects = false
    install(HttpTimeout) { requestTimeoutMillis = 15_000 }
}

private object MobileWeatherTransport : WeatherTransport {
    private val client by lazy { platformWeatherClient() }

    override suspend fun get(url: String): String {
        val response = try {
            client.get(url) {
                header(HttpHeaders.Accept, "application/geo+json, application/json")
                header(HttpHeaders.UserAgent, "Weather/1 (+https://github.com/Hayzee28/Weather)")
                if (url.startsWith("$ALERT_ITEMS?")) header(HttpHeaders.CacheControl, "no-cache")
            }
        } catch (_: HttpRequestTimeoutException) {
            throw WeatherRequestException(WeatherError.TIMEOUT)
        } catch (_: ConnectTimeoutException) {
            throw WeatherRequestException(WeatherError.TIMEOUT)
        } catch (_: SocketTimeoutException) {
            throw WeatherRequestException(WeatherError.TIMEOUT)
        }
        if (response.status != HttpStatusCode.OK) throw WeatherRequestException(WeatherError.PROVIDER)
        if (url.startsWith("$ALERT_ITEMS?") && response.headers[HttpHeaders.Age]?.trim()?.let { it != "0" } == true) {
            throw WeatherRequestException(WeatherError.INVALID_RESPONSE)
        }
        return response.bodyAsText()
    }
}

fun mobileWeatherReader(
    now: Now = Clock.System::now,
    onRequest: (RequestDetails) -> Unit = {},
): EcccReader = EcccReader(MobileWeatherTransport, now, onRequest)
