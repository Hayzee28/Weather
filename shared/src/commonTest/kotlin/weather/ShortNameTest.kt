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
}
