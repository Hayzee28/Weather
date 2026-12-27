package weather

import kotlin.coroutines.cancellation.CancellationException

class WeatherRequestException(val error: WeatherError) : Exception(error.name)

internal fun interface WeatherTransport {
    suspend fun get(url: String): String
}

private const val COLLECTIONS = "https://api.weather.gc.ca/collections"
internal const val ALERT_ITEMS = "$COLLECTIONS/weather-alerts/items"
internal val EcccRoute.bbox get() = "$longitude,$latitude,$longitude,$latitude"

/** Stateless. Only an explicit operation against a selectable ID can start a request. */
class EcccReader internal constructor(
    private val transport: WeatherTransport,
    internal val now: Now,
    private val onRequest: (RequestDetails) -> Unit = {},
) {
    val fetchForecast: FetchForecast = { selection ->
        request(selection, Purpose.FORECAST) { route, body -> readForecast(selection, route, body) }
    }

    val fetchWarnings: FetchWarnings = { selection ->
        request(selection, Purpose.WARNINGS) { route, body ->
            readWarnings(selection, route, body, now())
        }.getOrElse { WarningStatus.Unavailable }
    }

    internal suspend fun <T> request(
        selection: Selection,
        purpose: Purpose,
        decode: (EcccRoute, String) -> T,
    ): Result<T> {
        val route = canadianCatalogue.route(selection.site)
            ?: return Result.failure(WeatherRequestException(WeatherError.INVALID_RESPONSE))
        // ECCC returns both languages. Neither free text nor a device point enters the URL.
        val url = when (purpose) {
            Purpose.FORECAST -> "$COLLECTIONS/citypageweather-realtime/items/${route.itemId}?f=json"
            Purpose.WARNINGS -> "$ALERT_ITEMS?bbox=${route.bbox}&limit=50&f=json"
        }
        onRequest(RequestDetails(url, selection, now(), purpose))
        val body = try {
            transport.get(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: WeatherRequestException) {
            return Result.failure(e)
        } catch (_: Exception) {
            return Result.failure(WeatherRequestException(WeatherError.OFFLINE))
        }
        return try {
            Result.success(decode(route, body))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Do not expose response bodies, platform exception messages or private history.
            Result.failure(WeatherRequestException(WeatherError.INVALID_RESPONSE))
        }
    }
}
