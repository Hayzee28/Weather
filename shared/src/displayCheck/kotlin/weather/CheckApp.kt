package weather

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.delay
import kotlin.time.Instant

internal expect fun recordDisplay(message: String)

private enum class Scenario(val site: String, val language: Language, val city: String) {
    MONTREAL("s0000635", Language.FR, "qc-147"),
    VANCOUVER("s0000141", Language.EN, "bc-74"),
    OTTAWA("s0000430", Language.EN, "on-118"),
    STALE("s0000430", Language.EN, "on-118"),
    FAILED("s0000635", Language.FR, "qc-147");

    fun controller(): WeatherController {
        val time = when (this) {
            MONTREAL, FAILED -> "2026-12-27T15:37:50Z"
            STALE -> "2026-12-27T16:25:00Z"
            else -> "2026-12-27T16:12:12Z"
        }
        val reader = EcccReader({ url ->
            val sample = if ("weather-alerts" in url) when (this) {
                MONTREAL -> "montreal-alerts"
                VANCOUVER -> "vancouver-alerts"
                FAILED -> throw WeatherRequestException(WeatherError.TIMEOUT)
                else -> "ottawa-alerts"
            } else city
            ecccSamples.getValue("$sample.json")
        }, { Instant.parse(time) })
        return WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings).also {
            it.select(Selection(SiteId("ECCC", site), language))
        }
    }
}

private class Measurements {
    val text = mutableSetOf<String>()
    private val overflow = mutableSetOf<String>()

    fun measure(layout: TextLayoutResult) {
        val value = layout.layoutInput.text.text
        text.add(value)
        if (layout.hasVisualOverflow) overflow.add(value)
    }

    fun verify(scenario: Scenario, state: WeatherState) {
        check(overflow.isEmpty()) { "Text overflow: ${overflow.map { it.take(38) }}" }
        val forecast = checkNotNull(state.latest).forecast
        val expected = when (scenario) {
            Scenario.MONTREAL -> listOf("Montréal, QC", "2 °C", "Généralement nuageux", "10:00 UTC-05:00",
                "05:00 UTC-05:00", "Aujourd'hui", "Ce soir et cette nuit", "secteur de l'île de Montréal", "02:50 UTC-05:00",
                "18:50 UTC-05:00", "bulletin météorologique spécial")
            Scenario.VANCOUVER -> listOf("Vancouver, BC", "6.5 °C", "Cloudy", "08:14 UTC-07:00",
                "05:00 UTC-07:00", "coastal flooding warning", "Risk level · yellow",
                "Coastline of Metro Vancouver incl. Vancouver and Musqueam FN", "05:08 UTC-07:00", "21:08 UTC-07:00")
            Scenario.OTTAWA -> listOf("Ottawa, ON", "0.1 °C", "Partly Cloudy", "10:00 UTC-05:00",
                "05:00 UTC-05:00", "No alerts reported")
            Scenario.STALE -> listOf("Ottawa, ON", "Alert information is out of date")
            Scenario.FAILED -> listOf("Montréal, QC", "2 °C", "Généralement nuageux", "Alertes indisponibles")
        }
        val lang = forecast.selection.language
        val origin = if (lang == Language.FR) "Environnement et Changement climatique Canada" else ECCC
        for (value in expected + origin + checkNotNull(forecast.credit.licenceFor(lang))) {
            check(text.any { value in it }) { "Missing $value on $scenario" }
        }
        for (period in forecast.periods.take(2)) check(period.text in text && period.label in text)
        if (scenario == Scenario.MONTREAL || scenario == Scenario.VANCOUVER) {
            val notice = (state.warnings as WarningStatus.Active).notices.single()
            check(notice.text in text && notice.authority in text && notice.affectedArea in text)
        }
        if (scenario != Scenario.OTTAWA) check("No alerts reported" !in text)
    }
}

/** Driven by the native launcher. Use the same private-storage entry point as the app. */
@Composable
fun WeatherScreen(local: LocalWeather) {
    val cases = remember { listOf(360, 800, null).flatMap { width -> Scenario.entries.map { width to it } } }
    var index by remember { mutableIntStateOf(0) }
    val (width, scenario) = cases[index]
    key(index) {
        val controller = remember { scenario.controller() }
        val measured = remember { Measurements() }
        BoxWithConstraints {
            val density = if (width == null) LocalDensity.current
                else Density(constraints.maxWidth.toFloat() / width, 1.5f)
            CompositionLocalProvider(LocalDensity provides density, LocalTextMeasurement provides measured::measure) {
                WeatherScreen(controller)
            }
        }
        LaunchedEffect(Unit) {
            try {
                controller.refresh()
                // Wait for the loaded screen, then allow the last text layout pass to finish.
                withFrameNanos { }
                withFrameNanos { }
                delay(500)
                measured.verify(scenario, controller.states.value)
                val layout = if (width == null) "native" else "$width dp 150%"
                recordDisplay("PASS $layout $scenario")
                if (index < cases.lastIndex) index++ else recordDisplay("DISPLAY PASS ${cases.size}/${cases.size}")
            } catch (failure: Exception) {
                recordDisplay("DISPLAY FAILED $width $scenario ${failure.message}")
            }
        }
    }
}

@Composable
fun WeatherScreen(session: WeatherSession) = WeatherScreen(session.local)
