package weather

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    internal var initialized = false

    // On the UI dispatcher refresh marks itself busy before the next tap can be handled.
    internal fun requestWeather() {
        scope.launch { controller.refresh() }
    }

    fun close() {
        scope.cancel()
    }
}
