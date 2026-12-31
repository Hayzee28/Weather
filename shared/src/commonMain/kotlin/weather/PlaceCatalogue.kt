package weather

import kotlinx.datetime.TimeZone

/** Batch D localizes these reasons. An unavailable row never yields a Selection. */
enum class CatalogueGap { NO_INDEX_POINT, NO_ITEM, AMBIGUOUS, STALE_ITEM, NO_FORECAST, NO_ZONE }

class CatalogueEntry internal constructor(
    val id: SiteId,
    val provinceOrTerritory: String,
    val names: Bilingual,
    val place: Place?,
    val gap: CatalogueGap?,
) {
    fun label(language: Language): String = "${names[language]}, $provinceOrTerritory"
}

sealed interface SearchResult {
    data object EmptyQuery : SearchResult
    data object NotListed : SearchResult
    data class Matches(val entries: List<CatalogueEntry>) : SearchResult
}

/** Public forecast point, never device coordinates. The reader verifies alert geometry separately. */
internal data class EcccRoute(
    val itemId: String,
    val longitude: Double,
    val latitude: Double,
    val publicZone: String?,
)

val canadianCatalogue by lazy { PlaceCatalogue(canadianSites) }

class PlaceCatalogue internal constructor(chunks: List<String>) {
    private val routes = mutableMapOf<SiteId, EcccRoute>()
    private val byId = mutableMapOf<SiteId, CatalogueEntry>()
    private val index: List<IndexedEntry>

    init {
        val zones = mutableMapOf<String, TimeZone>()
        index = chunks.flatMap { chunk ->
            chunk.lines().map { line ->
                val fields = line.split('|')
                val id = SiteId("ECCC", fields[0])
                val region = fields[1]
                val names = Bilingual(fields[2], fields[3])
                val gap = fields[4].takeIf { it.isNotEmpty() }?.let { CatalogueGap.valueOf(it) }
                val place = if (gap == null) {
                    val zone = zones.getOrPut(fields[5]) { TimeZone.of(fields[5]) }
                    routes[id] = EcccRoute(fields[6], fields[7].toDouble(), fields[8].toDouble(),
                        fields[9].ifEmpty { null })
                    Place(id, region, names, zone)
                } else null
                val entry = CatalogueEntry(id, region, names, place, gap)
                require(byId.put(id, entry) == null) { "Repeated site $id" }
                IndexedEntry(entry, fold(names.en), fold(names.fr))
            }
        }
    }

    private val regions = index.mapTo(mutableSetOf()) { it.province }

    fun entry(id: SiteId): CatalogueEntry? = byId[id]
    fun select(id: SiteId): Place? = entry(id)?.place
    internal fun route(id: SiteId): EcccRoute? = routes[id]

    /** CP2 interface for controls which accept selectable records only. */
    val search: SearchPlaces = { query ->
        (results(query) as? SearchResult.Matches)?.entries.orEmpty().mapNotNull { it.place }
    }

    /** Includes indexed sites with no verified forecast. Never selects a place implicitly. */
    fun results(query: String): SearchResult {
        val key = fold(query)
        if (key.isEmpty()) return SearchResult.EmptyQuery
        // Preserve an explicit region before punctuation disappears. Otherwise
        // "Mississauga, PE" also matches the first letters of "Peel" in Ontario.
        val region = regionSuffix.find(query.trimEnd())?.groupValues?.get(1)
            ?.let(::fold)?.takeIf { key.length > 2 && it in regions }
        val matches = index.mapNotNull { row ->
            if (region != null && row.province != region) return@mapNotNull null
            val rank = row.rank(key) ?: return@mapNotNull null
            rank to row.entry
        }.sortedBy { it.first }.map { it.second }
        return if (matches.isEmpty()) SearchResult.NotListed else SearchResult.Matches(matches)
    }

    private class IndexedEntry(val entry: CatalogueEntry, val en: String, val fr: String) {
        val province = entry.provinceOrTerritory.lowercase()
        // The bare short name is already a prefix of the official name.
        private val enShortWithRegion = shortName(entry.names.en)?.plus(province)
        private val frShortWithRegion = shortName(entry.names.fr)?.plus(province)

        fun rank(query: String): Int? = when {
            query == en || query == fr || query == entry.id.code -> 0
            query.endsWith(province) && (query.dropLast(2) == en || query.dropLast(2) == fr) -> 0
            query == enShortWithRegion || query == frShortWithRegion -> 1
            en.startsWith(query) || fr.startsWith(query) -> 1
            query in en || query in fr -> 2
            else -> null
        }
    }
}

private val regionSuffix = Regex("""[,\s]([a-zA-Z]\.?[a-zA-Z]\.?)$""")
private val qualifiedName = Regex("""([^()]+) \(([^()]+)\)""")

private fun shortName(name: String): String? {
    val (_, base, qualifier) = qualifiedName.matchEntire(name)?.groupValues ?: return null
    if (fold(qualifier).isEmpty()) return null
    return fold(base).takeIf { it.isNotEmpty() }
}

// Fold the catalogue's Latin letters without a platform-specific Unicode library.
// Punctuation and combining marks disappear. Display strings stay untouched.
private fun fold(text: String): String = buildString {
    for (c in text.lowercase()) {
        when (c) {
            in 'a'..'z', in '0'..'9' -> append(c)
            'à', 'á', 'â', 'ä' -> append('a')
            'ç' -> append('c')
            'è', 'é', 'ê', 'ë', 'ę' -> append('e')
            'ì', 'í', 'î', 'ï', 'į', 'ı' -> append('i')
            'ł' -> append('l')
            'ò', 'ó', 'ô', 'ö' -> append('o')
            'œ' -> append("oe")
            'ù', 'ú', 'û', 'ü', 'ᵘ' -> append('u')
            else -> if (c.isLetterOrDigit()) append(c)
        }
    }
}
