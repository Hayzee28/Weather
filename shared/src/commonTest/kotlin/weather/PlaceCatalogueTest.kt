package weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal data class NationalCase(
    val name: String,
    val region: String,
    val code: String,
    val item: String,
    val zone: String,
    val publicZone: String,
    val pageTemperature: Double,
    val responseId: String,
    val responseTemperature: Double,
)

class PlaceCatalogueTest {
    private val catalogue = canadianCatalogue
    private val search: SearchPlaces = catalogue.search
    private fun id(code: String) = SiteId("ECCC", code)

    @Test
    fun oneIndependentSamplePerJurisdiction() {
        val replies = canadianCases.associate { it.responseId to it.responseTemperature }
        assertEquals(13, canadianCases.map { it.region }.toSet().size)
        for (case in canadianCases) {
            val place = search(case.name).single { it.provinceOrTerritory == case.region && it.names.en == case.name }
            assertEquals(id(case.code), place.id)
            assertEquals(case.zone, place.zone.id)
            val route = assertNotNull(catalogue.route(place.id))
            assertEquals(case.item, route.itemId)
            assertEquals(case.publicZone, route.publicZone)
            assertEquals(case.pageTemperature, replies[route.itemId])
        }
    }

    @Test
    fun everyIndexedCodeAndBothNamesRoundTrip() {
        val routes = mutableSetOf<String>()
        for (chunk in canadianSites) {
            for (row in chunk.lines()) {
                val fields = row.split('|')
                val site = id(fields[0])
                val entry = assertNotNull(catalogue.entry(site))
                assertEquals(fields[1], entry.provinceOrTerritory)
                for (language in Language.entries) {
                    val label = entry.label(language)
                    assertEquals("${entry.names[language]}, ${fields[1]}", label)
                    val results = assertIs<SearchResult.Matches>(catalogue.results(label))
                    assertTrue(results.entries.any { it.id == site }, label)
                }
                if (fields[4].isEmpty()) {
                    val place = assertNotNull(catalogue.select(site))
                    assertEquals(site, place.id)
                    assertEquals(place, search(site.code).single())
                    assertNull(entry.gap)
                    val route = assertNotNull(catalogue.route(site))
                    assertTrue(routes.add(route.itemId), route.itemId)
                    assertEquals(fields[6], route.itemId)
                } else {
                    assertEquals(fields[4], entry.gap?.name)
                    assertNull(catalogue.select(site))
                    assertNull(catalogue.route(site))
                    assertTrue(search(site.code).isEmpty())
                }
            }
        }
    }

    @Test
    fun accentsPunctuationAndBilingualNames() {
        for ((query, code) in listOf(
            "  MONTREAL  " to "s0000635", "Montre\u0301al" to "s0000635",
            "Trois Rivieres" to "s0000346", "St Johns" to "s0000280",
            "Whati" to "s0000249", "Lutselke" to "s0000443", "Deline" to "s0000423",
            "Contrecoeur" to "s0000144", "The Forks" to "s0000472", "La Fourche" to "s0000472",
        )) assertEquals(id(code), search(query).first().id, query)
        val forks = assertNotNull(catalogue.entry(id("s0000472")))
        assertEquals("Lieu historique national du Canada de La Fourche, MB", forks.label(Language.FR))
        assertEquals("Montréal, QC", catalogue.entry(id("s0000635"))?.label(Language.EN))
    }

    @Test
    fun duplicatesRemainDistinctAndExactNamesRankFirst() {
        val windsors = search("Windsor")
        assertEquals(setOf("ON", "NS"), windsors.take(2).map { it.provinceOrTerritory }.toSet())
        assertEquals(id("s0000646"), search("Windsor, ON").single().id)
        assertEquals(id("s0000438"), search("Windsor NS").single().id)
        assertEquals("mb-36", catalogue.route(id("s0000472"))?.itemId)
        assertEquals("mb-38", catalogue.route(id("s0000193"))?.itemId)
        assertNull(catalogue.select(SiteId("other", "s0000193")))
    }

    @Test
    fun unsupportedQueriesAndUnverifiedForecastsHaveNoFallback() {
        assertIs<SearchResult.EmptyQuery>(catalogue.results("  "))
        assertIs<SearchResult.NotListed>(catalogue.results("Atlantis"))
        assertNull(catalogue.select(id("unknown")))
        val highway = assertIs<SearchResult.Matches>(catalogue.results("Coquihalla Highway")).entries.first()
        assertEquals("BC", highway.provinceOrTerritory)
        assertEquals(CatalogueGap.NO_INDEX_POINT, highway.gap)
        assertNull(highway.place)
        val unavailable = PlaceCatalogue(listOf("s9999998|ON|Example Bay|Baie Exemple|NO_ITEM"))
        assertEquals(CatalogueGap.NO_ITEM, unavailable.entry(id("s9999998"))?.gap)
        assertTrue(unavailable.search("Example Bay").isEmpty())
    }

    @Test
    fun anotherAreaOnlyNeedsData() {
        val extended = PlaceCatalogue(canadianSites +
            "s9999999|ON|Example Bay|Baie Exemple||America/Toronto|on-example|-80.0|45.0|test")
        val site = id("s9999999")
        val hit = assertIs<SearchResult.Matches>(extended.results("baie exemple")).entries.single()
        assertEquals("Example Bay, ON", hit.label(Language.EN))
        assertEquals(extended.select(site), extended.search("Example Bay").single())
        assertEquals("on-example", extended.route(site)?.itemId)
        assertNull(catalogue.select(site))
    }
}
