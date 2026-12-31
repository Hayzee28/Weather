package weather

import kotlinx.serialization.json.*
import kotlin.time.Instant

internal const val ECCC = "Environment and Climate Change Canada"
private val licences = Bilingual("https://eccc-msc.github.io/open-data/en/licence/",
    "https://eccc-msc.github.io/open-data/fr/licence/")
private val credit = Credit(ECCC, licences[Language.EN])

/** Localize only the known issuer. Keep the original credit and bulletin intact. */
internal fun String.displayAuthority(language: Language): String =
    if (language == Language.FR && this == ECCC) "Environnement et Changement climatique Canada" else this

internal fun Credit.licenceFor(language: Language): String? {
    // A stored record cannot choose a destination for the operating system.
    if (licenceUrl != licences[Language.EN] && licenceUrl != licences[Language.FR]) return null
    return licences[language]
}

internal fun JsonObject.optional(key: String): JsonElement? = get(key)?.takeUnless { it is JsonNull }

internal fun JsonObject.text(key: String): String {
    val value = getValue(key).jsonPrimitive
    require(value.isString && value.content.isNotBlank())
    return value.content
}

internal fun JsonElement.number(): Double {
    val value = jsonPrimitive
    require(!value.isString)
    return value.double.also { require(it.isFinite()) }
}

internal fun JsonObject.localized(key: String, lang: String) = getValue(key).jsonObject.text(lang)

private fun JsonObject.optionalText(key: String, lang: String): String? {
    val translations = optional(key)?.jsonObject ?: return null
    return translations.optional(lang)?.let { translations.text(lang) }
}

private fun JsonObject.conditions(lang: String): Conditions? {
    val obs = optional("currentConditions")?.jsonObject ?: return null
    val observed = obs.optionalText("timestamp", lang)?.let { Instant.parse(it) }
    val description = obs.optionalText("condition", lang)
    val temperature = obs.optional("temperature")?.jsonObject
    val celsius = temperature?.optional("value")?.jsonObject?.optional(lang)?.let {
        require(temperature.localized("units", lang) == "C")
        it.number()
    }
    if (observed == null && description == null && celsius == null) return null
    return Conditions(observed, celsius, description)
}

internal fun readForecast(selection: Selection, route: EcccRoute, body: String): Forecast {
    val feature = Json.parseToJsonElement(body).jsonObject
    val original = feature.forecast(selection, route)
    val other = runCatching {
        feature.forecast(selection.copy(language = selection.language.other), route)
    }.getOrNull()?.takeIf {
        it.issuedAt == original.issuedAt &&
            it.conditions?.observedAt == original.conditions?.observedAt &&
            it.conditions?.temperatureCelsius == original.conditions?.temperatureCelsius &&
            (original.conditions?.description == null || it.conditions?.description != null)
    }
    return original.copy(alternate = other)
}

private fun JsonObject.forecast(selection: Selection, route: EcccRoute): Forecast {
    val feature = this
    require(feature.text("type") == "Feature" && feature.text("id") == route.itemId)
    val data = feature.getValue("properties").jsonObject
    val lang = selection.language.code
    val place = requireNotNull(canadianCatalogue.select(selection.site))
    require(data.text("identifier") == route.itemId)
    require(data.localized("name", lang) == place.names[selection.language])
    val geometry = feature.getValue("geometry").jsonObject
    val point = geometry.getValue("coordinates").jsonArray
    require(geometry.text("type") == "Point" && point.size == 2)
    require(point[0].number() == route.longitude && point[1].number() == route.latitude)

    val group = data.getValue("forecastGroup").jsonObject
    val issued = Instant.parse(group.localized("timestamp", lang))
    val periods = group.getValue("forecasts").jsonArray.map { element ->
        val period = element.jsonObject
        ForecastPeriod(period.getValue("period").jsonObject.localized("textForecastName", lang),
            period.localized("textSummary", lang))
    }
    require(periods.isNotEmpty())
    // A city reference is evidence against an older negative, never a replacement bulletin.
    val hints = (data["warnings"] as? JsonArray).orEmpty().mapNotNull { row ->
        runCatching {
            val item = row.jsonObject
            val event = item.localized("url", lang).substringAfter('#', "")
            require(event.isNotEmpty() && event.all { it in '0'..'9' })
            val issuedAt = Instant.parse(item.localized("eventIssue", lang))
            val updated = data.optional("lastUpdated")?.let { Instant.parse(it.jsonPrimitive.content) }
            WarningHint(event, maxOf(issuedAt, updated ?: issuedAt), Instant.parse(item.localized("expiryTime", lang)))
        }.getOrNull()
    }
    return Forecast(selection, data.conditions(lang), issued, periods, credit, hints)
}
