package weather

import android.content.res.Configuration
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.minutes

/** Only the emulator taps the button. This fixture controls replies, never the refresh lifetime. */
private object Rotation {
    var first: WeatherSession? = null
    var activity: Int? = null
    var done by mutableStateOf(false)
}

@Composable
internal actual fun readyForLayouts(session: WeatherSession): Boolean {
    val orientation = LocalConfiguration.current.orientation
    val activity = System.identityHashCode(LocalContext.current)
    val controller = session.controller
    if (!Rotation.done) WeatherScreen(controller)
    LaunchedEffect(session, orientation) {
        val replies = PendingRequest
        try {
            check(activity != Rotation.activity)
            Rotation.activity = activity
            if (Rotation.first == null) {
                check(orientation == Configuration.ORIENTATION_PORTRAIT)
                Rotation.first = session
                controller.select(Selection(SiteId("ECCC", "s0000430"), Language.EN))
                controller.remember()
                controller.select(Selection(SiteId("ECCC", "s0000635"), Language.FR))
                check(replies.calls == 0 && replies.warningCalls == 0)
                Log.i("WeatherRotation", "READY")
                replies.forecastStarted.await()
                replies.warningStarted.await()
                check(controller.states.value.loading)
                Log.i("WeatherRotation", "PENDING")
            } else {
                check(Rotation.first === session)
                val state = controller.states.value
                Log.i("WeatherRotation", "forecast=${replies.calls} warnings=${replies.warningCalls} " +
                    "loading=${state.loading} report=${state.latest != null} alert=${state.warnings is WarningStatus.Active}")
                check(state.loading && state.selection?.language == Language.FR)
                check(session.local.state.value.area?.selection?.site?.code == "s0000430")
                check(replies.calls == 1 && replies.warningCalls == 1)
                if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    replies.releaseWarnings.complete(Unit)
                    withTimeout(5000) { controller.states.first { it.warnings is WarningStatus.Active } }
                    replies.time += 11.minutes
                    Log.i("WeatherRotation", "WARNING_FIRST")
                } else {
                    controller.ageWarnings(controller.now())
                    check(controller.states.value.warnings is WarningStatus.Outdated)
                    replies.time -= 11.minutes
                    controller.ageWarnings(controller.now())
                    check(controller.states.value.warnings is WarningStatus.Outdated)
                    controller.clear()
                    replies.releaseForecast.complete(Unit)
                    replies.forecastJob.join()
                    check(controller.states.value == WeatherState() && session.local.state.value.area == null)
                    Rotation.done = true
                    Log.i("WeatherRotation", "PASS one attempt per endpoint, expired warning and late reply retired")
                }
            }
        } catch (failure: TimeoutCancellationException) {
            Log.e("WeatherRotation", "FAILED waiting for response")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("WeatherRotation", "FAILED ${failure.message}")
        }
    }
    return Rotation.done
}
