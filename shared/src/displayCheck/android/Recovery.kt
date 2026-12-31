package weather

import android.util.Log
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.time.Instant

/** Each failure happens once. Only the real buttons can initiate or retry these operations. */
private class RecoveryFile : LocalFile {
    var reads = 0
    var writes = 0
    var forecasts = 0
    var warnings = 0

    override suspend fun read(): String? {
        check(++reads > 1)
        return null
    }

    override suspend fun replace(contents: String) {
        check(listOf("api.weather.gc.ca", "lastRequest", "attemptedAt", "destination", "purpose").none { it in contents })
        check(++writes > 1)
    }

    override suspend fun erase() = Unit

    fun session(): WeatherSession {
        val local = LocalWeather(this)
        lateinit var app: WeatherController
        val reader = EcccReader({ url ->
            val alert = url.startsWith("$ALERT_ITEMS?")
            val count = if (alert) ++warnings else ++forecasts
            if (count == 1) throw WeatherRequestException(WeatherError.TIMEOUT)
            ecccSamples.getValue(if (alert) "montreal-alerts.json" else "qc-147.json")
        }, { Instant.parse("2026-12-27T15:37:50Z") }, { app.attempted(it) })
        app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
        return WeatherSession(local, app)
    }
}

@Composable
internal fun recoveryChecked(): Boolean {
    val file = remember { RecoveryFile() }
    val session = remember { file.session() }
    var done by remember { mutableStateOf(false) }
    DisposableEffect(session) { onDispose { session.close() } }
    if (!done) SessionContent(session)
    LaunchedEffect(session) {
        val app = session.controller
        val storage = session.local.state
        try {
            app.restore()
            check(storage.value.problem == StorageProblem.READ)
            app.select(Selection(SiteId("ECCC", "s0000635"), Language.EN))
            Log.i("WeatherRotation", "RECOVERY_READY")
            app.states.first { !it.loading && it.error == WeatherError.TIMEOUT }
            check(file.forecasts == 1 && file.warnings == 1)
            val attempt = checkNotNull(app.states.value.lastRequest)
            Log.i("WeatherRotation", "RETRY_READ")
            storage.first { it.problem == null }
            check(app.states.value.lastRequest == attempt && file.forecasts == 1 && file.warnings == 1)
            check(file.reads == 2 && file.writes == 0)
            Log.i("WeatherRotation", "INSPECT_PASS no extra requests or writes")
            Log.i("WeatherRotation", "ATTEMPT_SAVE")
            storage.first { it.problem == StorageProblem.SAVE }
            check(app.states.value.error == WeatherError.TIMEOUT)
            Log.i("WeatherRotation", "RETRY_SAVE")
            storage.first { it.area?.selection == app.states.value.selection && it.problem == null }
            check(file.writes == 2 && file.forecasts == 1 && file.warnings == 1)
            Log.i("WeatherRotation", "RETRY_WEATHER")
            val settled = app.states.first { !it.loading && it.latest != null }
            check(settled.error == null && settled.warnings is WarningStatus.Active)
            check(file.forecasts == 2 && file.warnings == 2 && file.writes == 3)
            check(storage.value.area?.latest == settled.latest)
            done = true
            Log.i("WeatherRotation", "RECOVERY_PASS local retries offline, one extra pair for retry weather")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("WeatherRotation", "FAILED recovery ${failure::class.simpleName}")
        }
    }
    return done
}
