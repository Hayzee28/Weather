package weather

import android.content.res.Configuration
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

/** Stop the Android display build at the real file read until the same window has rotated twice. */
private object StartupRotation {
    var session: WeatherSession? = null
    var activity: Int? = null
    var landscape = false
    var done by mutableStateOf(false)
}

@Composable
internal fun startupRotationChecked(session: WeatherSession): Boolean {
    if (StartupRotation.done) return true
    val orientation = LocalConfiguration.current.orientation
    val activity = System.identityHashCode(LocalContext.current)
    val opening = remember { CompletableDeferred<Unit>() }
    val picker = remember { CompletableDeferred<Unit>() }
    CompositionLocalProvider(LocalTextMeasurement provides { result ->
        when (result.layoutInput.text.text) {
            openingLabel.en, openingLabel.fr -> opening.complete(Unit)
            Labels.choose.en, Labels.choose.fr -> picker.complete(Unit)
            else -> Unit
        }
    }) {
        OpenWeather(session)
    }
    LaunchedEffect(session, orientation) {
        try {
            val probe = PendingRequest.current
            check(activity != StartupRotation.activity)
            StartupRotation.activity = activity
            opening.await()
            StartupRead.started.await()
            check(!picker.isCompleted && !session.initialized && StartupRead.calls == 1)
            if (StartupRotation.session == null) {
                check(orientation == Configuration.ORIENTATION_PORTRAIT)
                StartupRotation.session = session
                Log.i("WeatherRotation", "OPEN_PENDING")
            } else {
                check(StartupRotation.session === session)
                if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    StartupRotation.landscape = true
                    Log.i("WeatherRotation", "OPEN_LANDSCAPE")
                } else {
                    check(StartupRotation.landscape)
                    StartupRead.release.complete(Unit)
                    picker.await()
                    check(session.initialized && session.local.state.value == StorageState())
                    check(session.controller.states.value == WeatherState())
                    check(StartupRead.calls == 1 && probe.calls == 0 && probe.warningCalls == 0)
                    StartupRotation.done = true
                    Log.i("WeatherRotation", "OPEN_PASS one read and no requests")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Log.e("WeatherRotation", "FAILED initial read across rotation")
        }
    }
    return false
}
