package weather

import kotlin.test.*
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.serialization.json.*

class OutlookTest {
    private val place = Samples.ontario
    private val sunday = Samples.downloaded
    private val report = Samples.ontarioForecast

    private fun forecast(vararg names: String) = report.copy(
        periods = names.mapIndexed { index, label -> ForecastPeriod(label, "Period $index") },
    )

    @Test fun originalCitySamplesKeepTheCompleteBilingualOutlookInOrder() {
        val expected = mapOf(
            Language.EN to listOf("Today", "Tonight", "Monday", "Monday night", "Tuesday", "Tuesday night",
                "Wednesday", "Wednesday night", "Thursday", "Thursday night", "Friday", "Friday night", "Saturday"),
            Language.FR to listOf("Aujourd'hui", "Ce soir et cette nuit", "Lundi", "Lundi soir et nuit",
                "Mardi", "Mardi soir et nuit", "Mercredi", "Mercredi soir et nuit", "Jeudi", "Jeudi soir et nuit",
                "Vendredi", "Vendredi soir et nuit", "Samedi"),
        )
        val sites = ecccSamples.getValue("cases.tsv").trimEnd().lines().drop(1).map { it.split('\t')[1] } +
            "s0000193" // Winnipeg has its own city reply alongside The Forks.
        for (site in sites) for (language in Language.entries) {
            val choice = Selection(SiteId("ECCC", site), language)
            val route = assertNotNull(canadianCatalogue.route(choice.site))
            val sample = readForecast(choice, route, ecccSamples.getValue("${route.itemId}.json"))
            assertEquals(expected.getValue(language), sample.periods.map { it.label })
            val area = assertNotNull(canadianCatalogue.select(choice.site))
            val outlook = sample.localOutlook(area, captureTime)
            assertEquals(sample.periods.take(2), outlook.current)
            assertEquals(sample.periods.drop(2), outlook.later)
        }
    }

    @Test fun shortAndTonightFirstReportsStillNeedACurrentPeriod() {
        val short = forecast("Tonight", "Monday")
        assertEquals(short.periods.take(1), short.localPeriods(place, sunday))
        assertEquals(short.periods.drop(1), short.localPeriods(place, sunday + 1.days))
        assertTrue(forecast("Tonight").acceptableAt(report.selection, sunday))
        assertFalse(forecast("Monday", "Monday night").acceptableAt(report.selection, sunday))
    }

    @Test fun aWeekOldReportNeverReturnsWhenItsWeekdayComesAroundAgain() {
        val sample = forecast("Today", "Tonight", "Monday", "Monday night", "Sunday")
        assertTrue(sample.localPeriods(place, sunday + 7.days).isEmpty())
        assertTrue(sample.localPeriods(place, sunday + 8.days).isEmpty())
    }

    @Test fun tonightFirstAndMissingDaysNeedNoPaddingOrTemperatureParsing() {
        val sample = forecast("Tonight", "Monday night", "Wednesday", "Saturday")
        assertEquals(sample.periods.drop(1), sample.localOutlook(place, sunday).later)
        assertEquals(sample.periods.drop(2), sample.localOutlook(place, sunday + 2.days).later)
        assertEquals(LocalOutlook(), sample.localOutlook(place, sunday + 7.days))
        assertEquals(LocalOutlook(), sample.copy(issuedAt = null).localOutlook(place, sunday))
        assertEquals(LocalOutlook(), sample.localOutlook(place, sunday - 1.days))
    }

    @Test fun repeatUnknownOrOutOfOrderLabelsCannotReappearAsANewDay() {
        val sample = forecast("Today", "Tonight", "Monday", "MONDAY", "Monday night", "Tuesday",
            "Monday night", "Some time", "Lundi", "Saturday", "Sunday", "Sunday night")
        val outlook = sample.localOutlook(place, sunday)
        assertEquals(sample.periods.take(2), outlook.current)
        assertEquals(sample.periods.slice(listOf(2, 4, 5, 9)), outlook.later)
        assertEquals(sample.periods.slice(listOf(2, 4)), sample.localOutlook(place, sunday + 1.days).current)
        val future = forecast("Monday", "Tuesday", "Sunday", "Sunday night")
        assertFalse(future.acceptableAt(report.selection, sunday))
        assertTrue(future.localPeriods(place, sunday).isEmpty())
        assertTrue(forecast("Tonight", "Later", "Next Sunday").localOutlook(place, sunday).later.isEmpty())
    }

    @Test fun midnightMovesPeriodsExactlyOnceAtTheSelectedSite() {
        val sample = forecast("Tonight", "Monday", "Monday night", "Tuesday")
        val at = Instant.parse("2026-12-28T03:30:00Z")
        val east = assertNotNull(canadianCatalogue.select(SiteId("ECCC", "s0000280")))
        val eastReport = sample.copy(selection = Selection(east.id, Language.EN))
        val eastView = eastReport.localOutlook(east, at)
        assertEquals(sample.periods.slice(1..2), eastView.current)
        assertEquals(sample.periods.takeLast(1), eastView.later)
        val westView = sample.localOutlook(place, at)
        assertEquals(sample.periods.take(1), westView.current)
        assertEquals(sample.periods.drop(1), westView.later)
        assertEquals(eastView, sample.localOutlook(place, Instant.parse("2026-12-28T05:00:00Z")))
    }

    @Test fun aSingleCurrentPeriodIsEnoughButOneFuturePeriodIsNot() {
        val feature = Json.parseToJsonElement(ecccSamples.getValue("qc-147.json")).jsonObject
        val data = feature.getValue("properties").jsonObject
        val group = data.getValue("forecastGroup").jsonObject
        val periods = group.getValue("forecasts").jsonArray
        val area = assertNotNull(canadianCatalogue.select(montrealFr.site))
        for (index in listOf(1, 2)) {
            val short = group.with("forecasts", JsonArray(listOf(periods[index])))
            val reply = feature.with("properties", data.with("forecastGroup", short))
            val sample = readForecast(montrealFr, canadianCatalogue.route(area.id)!!, reply.toString())
            assertEquals(index == 1, sample.acceptableAt(montrealFr, captureTime))
            assertEquals(index == 1, sample.localOutlook(area, captureTime).later.isEmpty())
        }
    }
}
