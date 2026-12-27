package weather

import android.content.res.Configuration
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.minutes

/** Test build only. Keep the pending reply alive past Activity destruction. */
private object Rotation {
    var first: WeatherSession? = null
    var refresh: Job? = null
    var checked = false
    var done by mutableStateOf(false)
}

@Composable
internal actual fun readyForLayouts(session: WeatherSession): Boolean {
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(session, orientation) {
        try {
            val controller = session.controller
            if (Rotation.first == null) {
                if (orientation != Configuration.ORIENTATION_PORTRAIT) return@LaunchedEffect
                Rotation.first = session
                val ottawa = Selection(SiteId("ECCC", "s0000430"), Language.EN)
                controller.select(ottawa)
                controller.remember()
                controller.select(Selection(SiteId("ECCC", "s0000635"), Language.FR))
                check(PendingRequest.calls == 0 && PendingRequest.warningCalls == 0)
                Rotation.refresh = CoroutineScope(Dispatchers.Main.immediate).launch { controller.refresh() }
                PendingRequest.started.await()
                withTimeout(5000) { controller.states.first { it.warnings is WarningStatus.Active } }
                PendingRequest.time += 11.minutes
                Log.i("WeatherRotation", "PENDING")
            } else if (!Rotation.checked && orientation == Configuration.ORIENTATION_LANDSCAPE) {
                check(Rotation.first === session && controller.states.value.loading)
                check(controller.states.value.selection?.language == Language.FR)
                check(session.local.state.value.area?.selection?.site?.code == "s0000430")
                // Resume after the check lifetime. Rolling the clock back must not revive the notice.
                controller.ageWarnings(controller.now())
                check(controller.states.value.warnings is WarningStatus.Outdated)
                PendingRequest.time -= 11.minutes
                controller.ageWarnings(controller.now())
                check(controller.states.value.warnings is WarningStatus.Outdated)
                controller.clear()
                PendingRequest.release.complete(Unit)
                Rotation.refresh!!.join()
                check(controller.states.value == WeatherState() && session.local.state.value.area == null)
                check(PendingRequest.calls == 1 && PendingRequest.warningCalls == 1)
                Rotation.checked = true
                Log.i("WeatherRotation", "CLEARED")
            } else if (Rotation.checked && orientation == Configuration.ORIENTATION_PORTRAIT) {
                check(Rotation.first === session && controller.states.value == WeatherState())
                check(PendingRequest.calls == 1 && PendingRequest.warningCalls == 1)
                Rotation.done = true
                Log.i("WeatherRotation", "PASS one manual refresh, zero automatic requests, warning aged on resume, stale reply ignored")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("WeatherRotation", "FAILED ${failure.message}")
        }
    }
    return Rotation.done
}
