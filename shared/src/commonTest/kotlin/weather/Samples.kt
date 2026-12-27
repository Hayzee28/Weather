package weather

import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/** ECCC City Page snapshot, 2026-12-27. See docs/foundation.md for the two site mappings. */
object Samples {
    private val names = Bilingual("Windsor", "Windsor")
    val ontario = Place(SiteId("ECCC", "s0000646"), "ON", names, TimeZone.of("America/Toronto"))
    val novaScotia = Place(SiteId("ECCC", "s0000438"), "NS", names, TimeZone.of("America/Halifax"))
    val credit = Credit("Environment and Climate Change Canada", "https://eccc-msc.github.io/open-data/en/licence/")
    val observed = Instant.parse("2026-12-27T15:00:00Z")
    val downloaded = Instant.parse("2026-12-27T15:28:52Z")

    val ontarioForecast = Forecast(
        Selection(ontario.id, Language.EN),
        Conditions(observed, 2.8, "Mostly Cloudy"),
        Instant.parse("2026-12-27T10:00:00Z"),
        listOf(ForecastPeriod("Tonight", "Mainly cloudy. 40 percent chance of rain showers or flurries this evening. " +
            "Wind north 20 km/h becoming light after midnight. Low plus 1.")),
        credit,
    )
    val novaScotiaForecast = Forecast(
        Selection(novaScotia.id, Language.FR),
        Conditions(observed, 6.1, null),
        Instant.parse("2026-12-27T15:00:00Z"),
        listOf(ForecastPeriod("Ce soir et cette nuit", "Partiellement nuageux. Nappes de brouillard se formant " +
            "vers minuit. Minimum zéro sauf plus 4 dans certain secteurs le long de la côte.")),
        credit,
    )
}

/** Replace the clock, transport and single local slot without contacting a provider. */
class TestDevice(var now: Instant = Samples.downloaded) {
    val clock: Now = { now }
    val requests = mutableListOf<Selection>()
    fun reader(vararg forecasts: Forecast): FetchForecast = { selection ->
        requests += selection
        runCatching { forecasts.single { it.selection == selection } }
    }

    var saved: SavedArea? = null
    val load: LoadArea = { Result.success(saved) }
    val save: SaveArea = { saved = it }
    val clear: ClearLocalData = { saved = null }
}
