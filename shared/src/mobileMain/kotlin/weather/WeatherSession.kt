package weather

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** One window owns the work. No Activity, composition or saved-instance bundle is retained. */
class WeatherSession internal constructor(
    val local: LocalWeather,
    internal val controller: WeatherController,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    constructor(local: LocalWeather) : this(local, windowController(local))

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    // A recreated view can stop waiting without cancelling or repeating the window's read.
    // Read errors resolve to the recovery screen. Only the user can initiate another attempt.
    private val startup = scope.async(start = CoroutineStart.LAZY) { controller.restore() }
    internal val initialized get() = startup.isCompleted && !startup.isCancelled

    internal suspend fun open() {
        startup.await()
        controller.ageWarnings(controller.now())
    }

    // On the UI dispatcher refresh marks itself busy before the next tap can be handled.
    internal fun requestWeather() {
        scope.launch { controller.refresh() }
    }

    // A recreated activity observes the pending erase instead of starting another one.
    internal fun clearLocalData(expected: ClearStatus?) {
        scope.launch {
            // A queued second tap must not silently retry an already failed removal.
            if (controller.clearStatus.value === expected) controller.clear()
        }
    }

    fun close() {
        scope.cancel()
    }
}
