package weather

/** A view of the single in-memory attempt. The current selection only determines the area label. */
internal class RequestSummary(request: RequestDetails, currentSite: SiteId?, language: Language) {
    private val site = request.selection.site
    private val place = canadianCatalogue.select(site)
    private val earlier = currentSite != null && currentSite != site
    private val areaLabel = if (earlier) Bilingual("Earlier area", "Région précédente")
        else Bilingual("Requested area", "Région demandée")

    val area = "${areaLabel[language]} · ${place?.label(language) ?: site.code}"
    val purpose = when (request.purpose) {
        Purpose.FORECAST -> Bilingual("Forecast", "Prévisions")
        Purpose.WARNINGS -> Bilingual("Weather warnings", "Alertes météo")
    }[language]
    // The reader builds both destinations from a fixed HTTPS origin and a path.
    val host = request.destination.substringAfter("https://").substringBefore('/')
    val localTime = place?.localStamp(request.attemptedAt, seconds = true) ?: request.attemptedAt.toString()
    val siteCode = "${site.source} ${site.code}"
    val displayLanguage = when (request.selection.language) {
        Language.EN -> "English (en)"
        Language.FR -> "Français (fr)"
    }
}
