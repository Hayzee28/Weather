package weather

import kotlinx.serialization.json.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Local freshness policy for manual checks. Never refresh a timestamp by displaying a result.
private val supportedRiskLevels = setOf("yellow", "jaune", "orange", "red", "rouge")
private val checkLifetime = 10.minutes
private val clockTolerance = 1.minutes

/** Recheck a live result when rendering or resuming. Saved forecasts contain no warning result. */
fun WarningStatus.currentAt(now: Instant): WarningStatus {
    val checked = when (this) {
        is WarningStatus.Active -> checkedAt
        is WarningStatus.NoneReported -> checkedAt
        else -> return this
    }
    if (checked > now + clockTolerance) return WarningStatus.Unavailable
    if (now - checked >= checkLifetime) return WarningStatus.Outdated(checked)
    if (this is WarningStatus.NoneReported && validUntil != null && now >= validUntil) return WarningStatus.Outdated(checked)
    if (this !is WarningStatus.Active) return this
    val current = notices.filter { it.expiresAt == null || it.expiresAt > now }
    return when (current.size) {
        0 -> WarningStatus.Outdated(checked)
        notices.size -> this
        else -> copy(notices = current, alternate = alternate.filter { other -> current.any { it.id == other.id } })
    }
}

private fun JsonObject.verifyQuery(route: EcccRoute, size: Int) {
    require(text("type") == "FeatureCollection" && size <= 50)
    for (key in listOf("numberMatched", "numberReturned")) {
        val count = getValue(key).jsonPrimitive
        require(!count.isString && count.int == size)
    }
    val links = getValue("links").jsonArray.map { it.jsonObject }
    require(links.none { it.text("rel") == "next" || it.text("rel") == "prev" })
    val href = links.single { it.text("rel") == "self" }.text("href")
    require(href.substringBefore('?') == ALERT_ITEMS)
    val query = href.substringAfter('?').replace("%2C", ",", ignoreCase = true).split('&')
    require(query.size == 3 && query.toSet() == setOf("bbox=${route.bbox}", "f=json", "limit=50"))
}

private data class Bulletin(val id: String, val issued: Instant, val expiry: Instant, val warning: Warning?)

private fun JsonObject.bulletin(route: EcccRoute, place: Place, language: Language, checked: Instant): Bulletin? {
    val lang = language.code
    require(text("type") == "Feature")
    val id = text("id")
    val fields = getValue("properties").jsonObject
    val event = id.substringBefore('_')
    require(event.all { it in '0'..'9' } && event.isNotEmpty() && id == "${event}_${fields.text("feature_id")}")
    val regions = fields.text("province").split('/')
    if (!route.inAlertArea(getValue("geometry").jsonObject)) return null
    // A polygon covering our point but labelled for another jurisdiction is ambiguous.
    require(place.provinceOrTerritory in regions)

    val issued = Instant.parse(fields.text("publication_datetime"))
    val expiry = Instant.parse(fields.text("expiration_datetime"))
    require(issued <= checked + clockTolerance && expiry > issued)
    val warning = when (fields.text("status_en")) {
        "ended", "cancelled", "canceled" -> null
        "issued", "continued", "changed_from" -> Warning(
            id, ECCC, fields.text("feature_name_$lang"), fields.text("alert_name_$lang"),
            fields.text("alert_text_$lang"), issued, expiry,
            (fields.optional("risk_colour_$lang") as? JsonPrimitive)?.takeIf { it.isString }
                ?.content?.trim()?.takeIf { it.lowercase() in supportedRiskLevels },
            language,
        )
        else -> error("Unknown bulletin state")
    }
    return Bulletin(id, issued, expiry, warning)
}

internal fun readWarnings(selection: Selection, route: EcccRoute, body: String, now: Instant): WarningStatus {
    val collection = Json.parseToJsonElement(body).jsonObject
    val original = collection.warnings(selection, route, now)
    if (original !is WarningStatus.Active) return original
    val other = runCatching {
        collection.warnings(selection.copy(language = selection.language.other), route, now)
    }.getOrNull() as? WarningStatus.Active ?: return original
    // Both readings must describe exactly the same surviving bulletins.
    if (original.notices.size != other.notices.size || original.notices.zip(other.notices).any { (a, b) ->
        a.id != b.id || a.issuedAt != b.issuedAt || a.expiresAt != b.expiresAt
    }) return original
    return original.copy(alternate = other.notices)
}

private fun JsonObject.warnings(selection: Selection, route: EcccRoute, now: Instant): WarningStatus {
    val collection = this
    val features = collection.getValue("features").jsonArray
    collection.verifyQuery(route, features.size)
    val checked = Instant.parse(collection.text("timeStamp"))
    if (checked > now + clockTolerance) return WarningStatus.Unavailable
    val place = requireNotNull(canadianCatalogue.select(selection.site))
    val latest = mutableMapOf<String, Bulletin>()
    for (feature in features) {
        val item = feature.jsonObject.bulletin(route, place, selection.language, checked) ?: continue
        // A newer cancellation supersedes only its own event and area, in either delivery order.
        val previous = latest[item.id]
        if (previous == null || item.issued > previous.issued) latest[item.id] = item
        else if (item.issued == previous.issued) require(item == previous)
    }
    val warnings = latest.values.mapNotNull { it.warning }
    val cancellations = latest.values.filter { it.warning == null }.mapTo(mutableSetOf()) {
        WarningCancellation(it.id, it.issued, it.expiry)
    }
    val result = when {
        warnings.isNotEmpty() -> WarningStatus.Active(selection, checked, warnings, cancellations = cancellations)
        latest.values.any { it.expiry <= now } -> WarningStatus.Outdated(checked)
        else -> WarningStatus.NoneReported(selection, checked, cancellations.minOfOrNull { it.expiresAt }, cancellations)
    }
    return result.currentAt(now)
}
