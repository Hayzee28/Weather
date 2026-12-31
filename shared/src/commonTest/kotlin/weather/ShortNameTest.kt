package weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ShortNameTest {
    @Test
    fun eachQualifiedSiteMatchesItsShortAndOfficialNamesInBothLanguages() {
        val rows = canadianSites.flatMap { it.lines() }.map { it.split('|') }
        for ((language, column) in listOf(Language.EN to 2, Language.FR to 3)) {
            val qualified = rows.filter { " (" in it[column] && it[column].endsWith(')') }
            assertTrue(qualified.isNotEmpty(), language.code)
            for (fields in qualified) {
                val (code, region) = fields
                val full = fields[column]
                val short = full.substringBefore(" (")
                for (query in listOf(short, "$short, $region", "$full, $region")) {
                    val result = assertIs<SearchResult.Matches>(canadianCatalogue.results(query), query)
                    val hit = result.entries.single { it.id == SiteId("ECCC", code) }
                    assertEquals("$full, $region", hit.label(language), query)
                    assertEquals(fields[4].isEmpty(), hit.place != null, query)
                }
            }
        }
    }

    @Test
    fun shortNamesPreserveSpellingVariantsAndRejectOtherRegions() {
        for ((query, code) in listOf(
            "Mississauga, ON" to "s0000786", "Kitchener ON" to "s0000573",
            "Barrie, O.N." to "s0000415", "laval,qc" to "s0000712",
            "Saint Jerome, QC" to "s0000601", "SAINT-JÉRÔME QC" to "s0000601",
            "Grande-Valle\u0301e, QC" to "s0000319",
        )) assertEquals(code, canadianCatalogue.search(query).single().id.code, query)

        for (query in listOf("Mississauga, QC", "Mississauga, PE", "Amos AB", "Laval, ON")) {
            assertIs<SearchResult.NotListed>(canadianCatalogue.results(query), query)
        }
        val ekati = assertIs<SearchResult.Matches>(canadianCatalogue.results("Ekati, NT")).entries.single()
        assertEquals(CatalogueGap.NO_FORECAST, ekati.gap)
        assertTrue(canadianCatalogue.search("Ekati, NT").isEmpty())
    }

    @Test
    fun aliasesKeepEveryCandidateButRankOfficialNamesFirst() {
        val catalogue = PlaceCatalogue(listOf(
            "s9999991|ON|Bay (East)|Baie (Est)|NO_ITEM",
            "s9999992|NS|Bay (West)|Baie (Ouest)|NO_ITEM",
            "s9999993|ON|Bay|Baie|NO_ITEM",
        ))
        fun codes(query: String) = assertIs<SearchResult.Matches>(catalogue.results(query)).entries.map { it.id.code }
        for (name in listOf("Bay", "Baie")) {
            assertEquals(listOf("s9999993", "s9999991", "s9999992"), codes(name))
            assertEquals(listOf("s9999993", "s9999991"), codes("$name, ON"))
            assertEquals(listOf("s9999992"), codes("$name NS"))
        }
        assertEquals(listOf("s9999991"), codes("Bay (East), ON"))
        assertEquals(listOf("s9999992"), codes("s9999992"))
    }

    @Test
    fun onlyANonemptyTrailingQualifierCreatesAnAlias() {
        val catalogue = PlaceCatalogue(listOf(
            "s9999991|ON|Bay (East) Port|Baie (Est) Port|NO_ITEM",
            "s9999992|ON|Bay (East|Baie (Est|NO_ITEM",
            "s9999993|ON|Bay(Port)|Baie(Port)|NO_ITEM",
        ))
        assertIs<SearchResult.NotListed>(catalogue.results("Bay, ON"))
        assertIs<SearchResult.NotListed>(catalogue.results("Baie, ON"))
    }

    @Test
    fun choosingShortNameResultsSendsNoForecastOrWarningRequest() {
        val device = TestDevice()
        var checks = 0
        val controller = WeatherController(device.reader(), device.clock, {
            checks++
            WarningStatus.Unavailable
        })
        for (language in Language.entries) {
            for (query in listOf("Mississauga, ON", "Kitchener, ON", "Barrie, ON", "Laval, QC")) {
                val before = controller.states.value
                val row = canadianCatalogue.search(query).single()
                assertEquals(before, controller.states.value)
                val choice = Selection(row.id, language)
                controller.select(choice)
                assertEquals(choice, controller.states.value.selection)
            }
        }
        assertTrue(device.requests.isEmpty())
        assertEquals(0, checks)
    }
}
