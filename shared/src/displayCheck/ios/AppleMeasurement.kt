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

/** The Swift display launcher injects separate creation and exclusion errors. */
@androidx.compose.runtime.Composable
internal actual fun readyForLayouts(session: WeatherSession): Boolean {
    val ready = androidx.compose.runtime.remember(session) { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(session) {
        try {
            val controller = session.controller
            repeat(2) {
                controller.restore()
                check(session.local.state.value.problem == StorageProblem.READ)
                check(!session.local.state.value.canSave)
            }
            controller.restore()
            check(session.local.state.value.problem == null)
            val choice = Selection(SiteId("ECCC", "s0000635"), Language.FR)
            controller.select(choice)
            controller.remember()
            check(session.local.state.value.area == SavedArea(choice))
            controller.clear()
            check(controller.clearStatus.value == ClearStatus.Complete(Language.FR))
            check(controller.states.value == WeatherState() && controller.draft.value == null)
            check(session.local.state.value == StorageState())
            ready.value = true
        } catch (failure: Exception) {
            recordDisplay("DISPLAY FAILED native private storage retry")
        }
    }
    return ready.value
}
