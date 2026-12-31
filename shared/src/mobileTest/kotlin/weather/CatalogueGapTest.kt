package weather

import kotlin.test.*

class CatalogueGapTest {
    @Test
    fun eachGapExplainsItsOwnLimitationInBothLanguages() {
        val expected = mapOf(
            CatalogueGap.NO_INDEX_POINT to Bilingual("location", "position"),
            CatalogueGap.NO_ITEM to Bilingual("verified link", "lien vérifié"),
            CatalogueGap.AMBIGUOUS to Bilingual("more than one report", "plusieurs bulletins"),
            CatalogueGap.STALE_ITEM to Bilingual("too old", "trop ancien"),
            CatalogueGap.NO_FORECAST to Bilingual("no usable forecast", "pas de prévisions utilisables"),
            CatalogueGap.NO_ZONE to Bilingual("time zone", "fuseau horaire"),
        )
        assertEquals(CatalogueGap.entries.toSet(), expected.keys)
        // Include reasons absent from the current public snapshot.
        val fixture = PlaceCatalogue(CatalogueGap.entries.mapIndexed { index, gap ->
            "s999999$index|ON|Example $index|Exemple $index|${gap.name}"
        })
        for (language in Language.entries) {
            val labels = mutableSetOf<String>()
            for ((index, gap) in CatalogueGap.entries.withIndex()) {
                val entry = assertIs<SearchResult.Matches>(fixture.results("s999999$index")).entries.single()
                assertNull(entry.place)
                assertEquals(gap, entry.gap)
                val reason = Labels.unavailable(assertNotNull(entry.gap))[language]
                assertTrue(expected.getValue(gap)[language] in reason.lowercase(), "$gap $language")
                assertTrue(labels.add(reason), "$gap $language")
            }
            assertFalse(Labels.notFound[language] in labels)
        }
        assertIs<SearchResult.NotListed>(canadianCatalogue.results("Atlantis"))
    }
}
