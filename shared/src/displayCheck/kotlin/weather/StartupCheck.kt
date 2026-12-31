package weather

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.*
import kotlin.time.Instant

/** Exercise the production entry point on both mobile hosts, with no network or real file access. */
private class StartupCheck(private val failFirst: Boolean = true) : LocalFile {
    val choice = Selection(SiteId("ECCC", "s0000635"), Language.FR)
    var reads = 0
    var requests = 0
    var changes = 0
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val local = LocalWeather(this)
    private val time = Instant.parse("2026-12-27T15:37:50Z")
    val session = WeatherSession(local, WeatherController(
        { requests++; error("Unexpected request") }, { time },
        { requests++; error("Unexpected request") }, local = local,
    ))

    override suspend fun read(): String {
        reads++
        if (failFirst && reads == 1) {
            started.complete(Unit)
            release.await()
            error("Unavailable")
        }
        return """{"version":1,"area":{"selection":{"site":{"source":"ECCC","code":"s0000635"},"language":"FR"}}}"""
    }

    override suspend fun replace(contents: String) { changes++ }
    override suspend fun erase() { changes++ }
}

@Composable
internal fun startupChecked(): Boolean {
    var pass by remember { mutableIntStateOf(0) }
    if (pass == 2) return fastRestoreChecked()
    val probe = remember { StartupCheck() }
    val retry = remember { CompletableDeferred<Unit>() }
    val french = remember { CompletableDeferred<Unit>() }
    val focused = remember { CompletableDeferred<Unit>() }
    DisposableEffect(probe) { onDispose { probe.session.close() } }
    key(pass) {
        val opening = remember { CompletableDeferred<Unit>() }
        CompositionLocalProvider(LocalTextMeasurement provides { result ->
            when (result.layoutInput.text.text) {
                openingLabel.en, openingLabel.fr -> opening.complete(Unit)
                Labels.retryRead.en -> retry.complete(Unit)
                Labels.request.fr -> french.complete(Unit)
                else -> Unit
            }
        }) {
            val ratio = if (pass == 0) 3f / 4f else 4f / 3f
            Box(Modifier.aspectRatio(ratio).onFocusChanged { if (it.hasFocus) focused.complete(Unit) }.focusGroup()) {
                OpenWeather(probe.session)
            }
        }
        LaunchedEffect(pass) {
            try {
                withTimeout(10_000) {
                    opening.await()
                    probe.started.await()
                    check(!retry.isCompleted && !french.isCompleted && !focused.isCompleted)
                    if (pass == 0) {
                        pass++ // Reattach a fresh composition to the same pending window.
                    } else {
                        probe.release.complete(Unit)
                        retry.await()
                        focused.await()
                        check(probe.reads == 1 && !probe.local.state.value.canSave)
                        probe.session.controller.restore()
                        french.await()
                        check(probe.session.controller.states.value.selection == probe.choice)
                        check(probe.reads == 2 && probe.requests == 0 && probe.changes == 0)
                        pass++
                    }
                }
            } catch (_: TimeoutCancellationException) {
                recordDisplay("DISPLAY FAILED startup handoff timeout")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                recordDisplay("DISPLAY FAILED startup handoff")
            }
        }
    }
    return false
}

/** A second, fresh window must go straight to the recovered city without exposing the picker. */
@Composable
private fun fastRestoreChecked(): Boolean {
    var complete by remember { mutableStateOf(false) }
    if (complete) return true
    val probe = remember { StartupCheck(failFirst = false) }
    val restored = remember { CompletableDeferred<Unit>() }
    val picker = remember { CompletableDeferred<Unit>() }
    DisposableEffect(probe) { onDispose { probe.session.close() } }
    CompositionLocalProvider(LocalTextMeasurement provides { result ->
        when (result.layoutInput.text.text) {
            Labels.request.fr -> restored.complete(Unit)
            Labels.choose.en, Labels.choose.fr -> picker.complete(Unit)
            else -> Unit
        }
    }) { OpenWeather(probe.session) }
    LaunchedEffect(probe) {
        try {
            withTimeout(10_000) { restored.await() }
            check(!picker.isCompleted && probe.session.controller.states.value.selection == probe.choice)
            check(probe.reads == 1 && probe.requests == 0 && probe.changes == 0)
            complete = true
        } catch (_: TimeoutCancellationException) {
            recordDisplay("DISPLAY FAILED immediate restore timeout")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            recordDisplay("DISPLAY FAILED immediate restore")
        }
    }
    return false
}
