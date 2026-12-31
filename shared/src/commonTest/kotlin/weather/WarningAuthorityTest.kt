package weather

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Instant

class WarningAuthorityTest {
    @Test fun unknownAuthoritiesRemainVerbatim() {
        for (language in Language.entries) {
            for (name in listOf("Autre service régional", "ECCC", "$ECCC · local", " $ECCC ")) {
                assertEquals(name, name.displayAuthority(language))
            }
        }
    }

    @Test fun originalCreditAndIssuerMatchAcrossBothSampleLanguages() = runTest {
        val canonical = "Environment and Climate Change Canada"
        for ((city, site, forecast) in listOf(
            Triple("montreal", "s0000635", "qc-147"),
            Triple("vancouver", "s0000141", "bc-74"),
        )) {
            val alerts = ecccSamples.getValue("$city-alerts.json")
            val collection = Json.parseToJsonElement(alerts).jsonObject
            val fields = collection.getValue("features").jsonArray.single().jsonObject.getValue("properties").jsonObject
            val checked = Instant.parse(collection.text("timeStamp"))
            val reader = EcccReader({ url ->
                if ("weather-alerts" in url) alerts else ecccSamples.getValue("$forecast.json")
            }, { checked })
            for (language in Language.entries) {
                val choice = Selection(SiteId("ECCC", site), language)
                val source = reader.fetchForecast(choice).getOrThrow().credit.originator
                val warning = assertIs<WarningStatus.Active>(reader.fetchWarnings(choice)).notices.single()
                assertEquals(canonical, source)
                assertEquals(canonical, warning.authority)
                val expected = if (language == Language.FR) "Environnement et Changement climatique Canada" else canonical
                assertEquals(expected, source.displayAuthority(language))
                assertEquals(expected, warning.authority.displayAuthority(language))
                val code = language.code
                assertEquals(fields.text("alert_name_$code"), warning.headline)
                assertEquals(fields.text("feature_name_$code"), warning.affectedArea)
                assertEquals(fields["risk_colour_$code"]?.jsonPrimitive?.contentOrNull, warning.riskLevel)
                assertEquals(fields.text("alert_text_$code"), warning.text)
            }
        }
    }
}
