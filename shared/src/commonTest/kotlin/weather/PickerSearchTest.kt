package weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PickerSearchTest {
    private fun rows(query: String) =
        assertIs<SearchResult.Matches>(canadianCatalogue.results(query)).entries

    @Test fun broadNamesAndCompleteCodesStillWork() {
        val saints = rows("saint")
        assertTrue(saints.size > 24)
        assertEquals(saints, rows("  SAINT- "))
        assertEquals("Montréal, QC", rows("s0000635").single().label(Language.EN))
    }

    @Test fun emptyInputIsDifferentFromNoMatches() {
        for (blank in listOf("", "   ", " ...?! ")) {
            assertIs<SearchResult.EmptyQuery>(canadianCatalogue.results(blank))
        }
        assertIs<SearchResult.NotListed>(canadianCatalogue.results("Atlantis"))
    }

    @Test fun partialCodesNarrowTheLocalListIncludingDisabledRows() {
        val all = canadianSites.flatMap { it.lines() }.map { it.substringBefore('|') }
        for (prefix in listOf("s0", "s00", "s000", "s0000", "s00006", "s000063", "s0000635")) {
            assertEquals(all.filter { it.startsWith(prefix) }, rows(prefix).map { it.id.code }, prefix)
        }
        assertEquals(rows("s000"), rows(" S-000 "))
        assertTrue(rows("s000").any { it.gap != null })
        assertTrue(rows("s").size < rows("s0").size)
        assertIs<SearchResult.NotListed>(canadianCatalogue.results("s00006350"))
    }
}
