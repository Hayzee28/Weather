package weather

/** Describe what a fresh launch can recover. A live or cached screen alone cannot establish that. */
internal enum class OfflineStatus(val label: Bilingual) {
    SESSION(Bilingual("This session only", "Cette session seulement")),
    UNKNOWN(Bilingual("Offline availability unknown", "Disponibilité hors ligne inconnue")),
    AREA_ONLY(Bilingual("Area only · no offline forecast", "Région seulement · aucune prévision hors ligne")),
    CURRENT(Bilingual("This forecast is available offline", "Ces prévisions sont disponibles hors ligne")),
    EARLIER(Bilingual("An earlier forecast is saved offline", "Des prévisions antérieures sont enregistrées hors ligne")),
    DIFFERENT(Bilingual("A different forecast is saved offline", "D’autres prévisions sont enregistrées hors ligne")),
    OTHER_SELECTION(Bilingual("Offline forecast for the saved selection", "Prévisions hors ligne pour la sélection enregistrée")),
}

internal fun StorageState.offlineStatus(weather: WeatherState): OfflineStatus = when {
    !canSave || (area == null && problem == StorageProblem.CORRUPT) -> OfflineStatus.UNKNOWN
    area == null -> OfflineStatus.SESSION
    area.latest == null -> OfflineStatus.AREA_ONLY
    // Download equality includes the receipt, actual wording and language, even for a fallback.
    area.latest == weather.displayed -> OfflineStatus.CURRENT
    area.selection != weather.selection -> OfflineStatus.OTHER_SELECTION
    weather.latest != null && area.latest.downloadedAt < weather.latest.downloadedAt -> OfflineStatus.EARLIER
    else -> OfflineStatus.DIFFERENT
}

internal val Language.displayName get() = if (this == Language.FR) "Français" else "English"

internal fun Selection.savedLabel(language: Language): String {
    val place = checkNotNull(canadianCatalogue.entry(site))
    return "${place.label(language)} · ${this.language.displayName}"
}

/** Pair the proposed change with the record the user saw before tapping Save. */
internal data class SaveOffer(val previous: SavedArea?, val target: SavedArea, val retry: Boolean) {
    fun replacement(language: Language): String? {
        val old = previous ?: return null
        val from = old.selection
        val to = target.selection
        val change = when {
            from.site != to.site -> Bilingual(
                "Replace ${from.savedLabel(language)} with ${to.savedLabel(language)}.",
                "Remplacer ${from.savedLabel(language)} par ${to.savedLabel(language)}.",
            )
            from.language != to.language -> Bilingual(
                "Change the saved language from ${from.language.displayName} to ${to.language.displayName}.",
                "Changer la langue enregistrée de ${from.language.displayName} à ${to.language.displayName}.",
            )
            else -> null
        }
        val loss = when {
            old.latest == null -> null
            target.latest == null -> Bilingual("This will remove the offline forecast.",
                "Les prévisions hors ligne seront supprimées.")
            else -> Bilingual("This will replace the offline forecast.",
                "Les prévisions hors ligne seront remplacées.")
        }
        return listOfNotNull(change, loss).joinToString(" ") { it[language] }.ifBlank { null }
    }
}

internal fun StorageState.saveOffer(weather: WeatherState): SaveOffer? {
    val choice = weather.selection ?: return null
    if (!canSave || writing || (weather.latest == null && weather.otherLanguage != null)) return null
    val target = SavedArea(choice, weather.latest)
    if (area == target || (area?.selection == choice && target.latest == null)) return null
    return SaveOffer(area, target, retry = problem == StorageProblem.SAVE && failedSave == choice)
}
