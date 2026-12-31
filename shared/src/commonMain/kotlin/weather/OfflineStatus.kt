package weather

/** Describe what a fresh launch can recover. A live or cached screen alone cannot establish that. */
internal enum class OfflineStatus(val label: Bilingual) {
    SESSION(Bilingual("This session only", "Cette session seulement")),
    UNKNOWN(Bilingual("Offline availability unknown", "Disponibilité hors ligne inconnue")),
    AREA_ONLY(Bilingual("Area only · no offline forecast", "Région seulement · aucune prévision hors ligne")),
    CURRENT(Bilingual("This forecast is available offline", "Ces prévisions sont disponibles hors ligne")),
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
    else -> OfflineStatus.DIFFERENT
}

internal val Language.displayName get() = if (this == Language.FR) "Français" else "English"

internal fun Selection.savedLabel(language: Language): String {
    val place = checkNotNull(canadianCatalogue.entry(site))
    return "${place.label(language)} · ${this.language.displayName}"
}
