package weather

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.UIKit.UISceneDidEnterBackgroundNotification
import platform.UIKit.UIViewController
import kotlin.time.Instant

/**
 * Only the simulator audit target compiles this entry point. Freeze receipt time for the
 * dated ECCC responses. URL loading still goes through the mobile reader and Darwin client.
 */
@OptIn(ExperimentalForeignApi::class)
fun fixtureViewController(directory: () -> String?): UIViewController {
    val env = NSProcessInfo.processInfo.environment
    if (env["WEATHER_FIXTURE"] != "1") return mainViewController(directory)

    val timestamp = when (env["WEATHER_CASE"]) {
        "montreal" -> "2026-12-27T15:37:50Z"
        "stale" -> "2026-12-27T16:25:00Z"
        else -> "2026-12-27T16:12:12Z"
    }
    var clock = Instant.parse(timestamp)
    val local = LocalWeather(RetryingWeatherFile(directory))
    lateinit var controller: WeatherController
    val reader = mobileWeatherReader(now = { clock }, onRequest = { controller.attempted(it) })
    controller = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = local)
    return ComposeUIViewController {
        if (env["WEATHER_CASE"] == "resume") {
            // Change only the clock, leaving retirement of old warning evidence to the app.
            DisposableEffect(Unit) {
                val center = NSNotificationCenter.defaultCenter
                val token = center.addObserverForName(
                    UISceneDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue,
                ) { clock = Instant.parse("2026-12-27T16:25:00Z") }
                onDispose { center.removeObserver(token) }
            }
        }
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            controller.restore()
            ready = true
        }
        if (ready) {
            // Intercept the final URI only. Tapping the real licence button must resolve
            // the right language without launching a browser during offline verification.
            var opened by remember { mutableStateOf<String?>(null) }
            val browser = remember {
                object : UriHandler {
                    override fun openUri(uri: String) { opened = uri }
                }
            }
            CompositionLocalProvider(LocalUriHandler provides browser) { WeatherScreen(controller) }
            opened?.let { address ->
                AlertDialog(onDismissRequest = { opened = null },
                    text = { Text("Opened $address") },
                    confirmButton = { TextButton(onClick = { opened = null }) { Text("Dismiss") } })
            }
        }
    }
}
