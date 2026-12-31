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
    enum class Round { BOTH, WRITE, CLEAR }
    var round = Round.BOTH
    var first: WeatherSession? = null
    var activity: Int? = null
    var done by mutableStateOf(false)
}

private suspend fun awaitTap(app: WeatherController) {
    val replies = PendingRequest.current
    check(replies.calls == 0 && replies.warningCalls == 0)
    Log.i("WeatherRotation", "READY_${Rotation.round}")
    replies.forecastStarted.await()
    replies.warningStarted.await()
    when (Rotation.round) {
        Rotation.Round.BOTH -> check(app.states.value.latest == null)
        Rotation.Round.WRITE -> {
            replies.releaseWarnings.complete(Unit)
            replies.releaseForecast.complete(Unit)
            replies.writing.await()
        }
        Rotation.Round.CLEAR -> {
            replies.releaseWarnings.complete(Unit)
            replies.warningJob.join()
            check(app.states.value.warnings is WarningStatus.Active)
            replies.time += 11.minutes
        }
    }
    check(app.states.value.loading)
    Log.i("WeatherRotation", "PENDING_${Rotation.round}")
}

private suspend fun finishRound(session: WeatherSession) {
    val replies = PendingRequest.current
    val app = session.controller
    when (Rotation.round) {
        Rotation.Round.BOTH -> {
            check(session.local.state.value.area?.selection?.site?.code == "s0000430")
            replies.releaseWarnings.complete(Unit)
        }
        Rotation.Round.WRITE -> replies.finishWrite.complete(Unit)
        Rotation.Round.CLEAR -> {
            app.ageWarnings(app.now())
            check(app.states.value.warnings is WarningStatus.Outdated)
            replies.time -= 11.minutes
            app.ageWarnings(app.now())
            check(app.states.value.warnings is WarningStatus.Outdated)
            // Clear an unfinished French search while the original request is still pending.
            app.changeArea()
            app.editArea(AreaDraft(Language.FR, "Ottawa"))
            check(app.draft.value?.query == "Ottawa")
            replies.holdErase = true
            Log.i("WeatherRotation", "READY_ERASE")
            replies.erasing.await()
            replies.releaseForecast.complete(Unit)
            replies.forecastJob.join()
            check(app.states.value == WeatherState() && session.local.state.value.area != null)
            Log.i("WeatherRotation", "PENDING_ERASE")
            return
        }
    }
    val result = withTimeout(5000) { app.states.first { !it.loading } }
    check(result.latest?.downloadedAt == replies.time && result.error == null)
    check(result.warnings is WarningStatus.Active && replies.calls == 1 && replies.warningCalls == 1)
    Log.i("WeatherRotation", "SETTLED_${Rotation.round} forecast=1 warnings=1 report=true alert=true")
    if (Rotation.round == Rotation.Round.BOTH) {
        app.remember()
        Rotation.round = Rotation.Round.WRITE
    } else {
        check(session.local.state.value.area?.latest == result.latest)
        Rotation.round = Rotation.Round.CLEAR
    }
    PendingRequest.current = PendingRequest(replies.time + 1.minutes, Rotation.round == Rotation.Round.WRITE)
    awaitTap(app)
}

private suspend fun verifyErase(session: WeatherSession, orientation: Int) {
    val replies = PendingRequest.current
    val app = session.controller
    check(app.clearStatus.value == ClearStatus.Working(Language.FR))
    check(app.states.value == WeatherState() && app.draft.value == null)
    check(replies.erases == 1 && replies.calls == 1 && replies.warningCalls == 1)
    if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Log.i("WeatherRotation", "LANDSCAPE_ERASE")
        return
    }
    replies.finishErase.complete(Unit)
    val failure = app.clearStatus.first { it is ClearStatus.Failed }
    check(failure is ClearStatus.Failed && failure.language == Language.FR && !session.local.state.value.canSave)
    Log.i("WeatherRotation", "RETRY_ERASE")
    val complete = app.clearStatus.first { it is ClearStatus.Complete }
    check(complete == ClearStatus.Complete(Language.FR) && replies.erases == 2)
    check(app.states.value == WeatherState() && session.local.state.value == StorageState())
    replies.holdErase = false
    Rotation.done = true
    Log.i("WeatherRotation", "ERASE_PASS one retry, expired warning and late reply retired")
}

@Composable
internal actual fun readyForLayouts(session: WeatherSession): Boolean {
    if (!startupRotationChecked(session)) return false
    val orientation = LocalConfiguration.current.orientation
    val activity = System.identityHashCode(LocalContext.current)
    val controller = session.controller
    if (!Rotation.done) SessionContent(session)
    LaunchedEffect(session, orientation) {
        val replies = PendingRequest.current
        try {
            check(activity != Rotation.activity)
            Rotation.activity = activity
            if (Rotation.first == null) {
                check(orientation == Configuration.ORIENTATION_PORTRAIT)
                Rotation.first = session
                controller.select(Selection(SiteId("ECCC", "s0000430"), Language.EN))
                controller.remember()
                controller.select(Selection(SiteId("ECCC", "s0000635"), Language.FR))
                awaitTap(controller)
            } else {
                check(Rotation.first === session)
                if (replies.holdErase) {
                    verifyErase(session, orientation)
                    return@LaunchedEffect
                }
                val state = controller.states.value
                Log.i("WeatherRotation", "forecast=${replies.calls} warnings=${replies.warningCalls} " +
                    "loading=${state.loading} report=${state.latest != null} alert=${state.warnings is WarningStatus.Active}")
                check(state.loading && state.selection?.language == Language.FR)
                check(replies.calls == 1 && replies.warningCalls == 1)
                if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    if (Rotation.round == Rotation.Round.BOTH) {
                        replies.releaseForecast.complete(Unit)
                        withTimeout(5000) { controller.states.first { it.latest != null } }
                    }
                    Log.i("WeatherRotation", "LANDSCAPE_${Rotation.round}")
                } else finishRound(session)
            }
        } catch (failure: TimeoutCancellationException) {
            Log.e("WeatherRotation", "FAILED waiting for response")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("WeatherRotation", "FAILED ${failure.message}")
        }
    }
    return if (Rotation.done) recoveryChecked() else false
}
