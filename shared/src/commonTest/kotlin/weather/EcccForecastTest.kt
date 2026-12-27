package weather

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Instant

internal val montrealFr = Selection(SiteId("ECCC", "s0000635"), Language.FR)
internal val captureTime = Instant.parse("2026-12-27T15:37:50Z")
internal fun JsonObject.with(key: String, value: JsonElement) = JsonObject(this + (key to value))

class EcccForecastTest {
    private val original = ecccSamples.getValue("qc-147.json")
    private val feature = Json.parseToJsonElement(original).jsonObject
    private val data = feature.getValue("properties").jsonObject

    private fun withData(properties: JsonObject) = feature.with("properties", properties).toString()

    @Test
    fun compareOriginalRepliesWithThirteenIndependentPages() = runTest {
        val lines = ecccSamples.getValue("cases.tsv").trimEnd().lines()
        val headers = lines.first().split('\t')
        val calls = mutableListOf<String>()
        val reader = EcccReader({ url ->
            val item = url.substringAfterLast('/').substringBefore('?')
            calls.add(item)
            ecccSamples.getValue("$item.json")
        }, { captureTime })
        for (line in lines.drop(1)) {
            val row = headers.zip(line.split('\t')).toMap()
            val selection = Selection(SiteId("ECCC", row.getValue("site")),
                Language.entries.single { it.code == row["language"] })
            val result = reader.fetchForecast(selection).getOrThrow()
            assertEquals(row["geomet"], calls.last())
            assertEquals(selection, result.selection)
            val conditions = assertNotNull(result.conditions)
            assertEquals(row.getValue("celsius").toDouble(), conditions.temperatureCelsius)
            assertEquals(Instant.parse(row.getValue("observed")), conditions.observedAt)
            assertEquals(Instant.parse(row.getValue("issued")), result.issuedAt)
            assertEquals(row["today"], result.periods[0].text)
            assertEquals(row["tonight"], result.periods[1].text)
            assertEquals(Samples.credit, result.credit)
        }
        assertEquals(13, calls.size)
    }

    @Test
    fun languageChangesWordingWithoutChangingSiteOrTimes() = runTest {
        val reader = EcccReader({ original }, { captureTime })
        val french = reader.fetchForecast(montrealFr).getOrThrow()
        val english = reader.fetchForecast(montrealFr.copy(language = Language.EN)).getOrThrow()
        assertEquals("Généralement nuageux", french.conditions?.description)
        assertEquals("Mostly Cloudy", english.conditions?.description)
        assertEquals("Ce soir et cette nuit", french.periods[1].label)
        assertEquals("Tonight", english.periods[1].label)
        assertEquals(french.issuedAt, english.issuedAt)
        assertEquals(french.conditions?.observedAt, english.conditions?.observedAt)
    }

    @Test
    fun zeroMissingAndUnfamiliarFields() = runTest {
        val temp = buildJsonObject {
            put("value", buildJsonObject { put("fr", 0) })
            put("units", buildJsonObject { put("fr", "C") })
        }
        val base = data.with("newField", JsonPrimitive("future")).with("warnings", JsonPrimitive(false))
        var body = withData(base.with("currentConditions", buildJsonObject { put("temperature", temp) }))
        val reader = EcccReader({ body }, { captureTime })
        assertEquals(Conditions(null, 0.0, null), reader.fetchForecast(montrealFr).getOrThrow().conditions)
        body = withData(JsonObject(base - "currentConditions"))
        assertNull(reader.fetchForecast(montrealFr).getOrThrow().conditions)
        body = withData(base.with("currentConditions", JsonObject(emptyMap())))
        assertNull(reader.fetchForecast(montrealFr).getOrThrow().conditions)
    }

    @Test
    fun rejectSubstitutionEvenAtASharedPoint() = runTest {
        val forks = Selection(SiteId("ECCC", "s0000472"), Language.EN)
        val reader = EcccReader({ ecccSamples.getValue("mb-38.json") }, { captureTime })
        assertTrue(reader.fetchForecast(forks).isFailure)
        assertEquals(-12.7, reader.fetchForecast(forks.copy(site = SiteId("ECCC", "s0000193")))
            .getOrThrow().conditions?.temperatureCelsius)
    }

    @Test
    fun invalidReplyDoesNotReplaceLastGoodDownload() = runTest {
        var body = original
        val reader = EcccReader({ body }, { captureTime })
        val initial = Download(reader.fetchForecast(montrealFr).getOrThrow(), captureTime)
        var latest = initial
        val group = data.getValue("forecastGroup").jsonObject
        val obs = data.getValue("currentConditions").jsonObject
        val temp = obs.getValue("temperature").jsonObject
        for (invalid in listOf(
            "", "{", "null", "<html>bad gateway</html>",
            feature.with("id", JsonPrimitive("qc-1")).toString(),
            withData(data.with("identifier", JsonPrimitive("qc-1"))),
            withData(data.with("name", buildJsonObject { put("fr", "Québec") })),
            original.replace("-73.55", "-73.59"),
            withData(data.with("forecastGroup", group.with("forecasts", JsonArray(emptyList())))),
            withData(data.with("forecastGroup", group.with("timestamp", buildJsonObject { put("fr", "later") }))),
            withData(data.with("currentConditions", obs.with("temperature",
                temp.with("units", buildJsonObject { put("fr", "F") })))),
            withData(data.with("currentConditions", obs.with("temperature",
                temp.with("value", buildJsonObject { put("fr", "not a number") })))),
        )) {
            body = invalid
            val failed = reader.fetchForecast(montrealFr).onSuccess { latest = Download(it, captureTime) }
            assertEquals(WeatherError.INVALID_RESPONSE, assertIs<WeatherRequestException>(failed.exceptionOrNull()).error)
            assertSame(initial, latest)
        }
    }

    @Test fun offlineCreditCanOnlyOpenApprovedLocalizedLicencePages() {
        val credit = Samples.credit
        assertEquals(credit.licenceUrl, credit.licenceFor(Language.EN))
        assertEquals("https://eccc-msc.github.io/open-data/fr/licence/", credit.licenceFor(Language.FR))
        for (bad in listOf("", "file:///private", credit.licenceUrl + "?region=Ottawa", "https://example.org/"))
            assertNull(credit.copy(licenceUrl = bad).licenceFor(Language.EN))
    }
}
