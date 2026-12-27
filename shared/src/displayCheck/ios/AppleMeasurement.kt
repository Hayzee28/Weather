package weather

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSHomeDirectory
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fputs

@OptIn(ExperimentalForeignApi::class)
internal actual fun recordDisplay(message: String) {
    val file = checkNotNull(fopen(NSHomeDirectory() + "/Documents/display.txt", "a"))
    fputs(message + "\n", file)
    fclose(file)
}

@androidx.compose.runtime.Composable
internal actual fun readyForLayouts(session: WeatherSession): Boolean = true
