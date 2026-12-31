package weather

import kotlin.test.*
import kotlin.time.Duration.Companion.days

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
            assertEquals(sample.periods.take(2), sample.localPeriods(area, captureTime))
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
}
