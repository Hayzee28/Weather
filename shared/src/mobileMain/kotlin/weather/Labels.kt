package weather

internal object Labels {
    val title = Bilingual("Weather", "Météo")
    val language = Bilingual("Français", "English")
    val choose = Bilingual("Find your forecast", "Trouvez vos prévisions")
    val search = Bilingual("City, town or site code", "Localité ou code de site")
    val clearSearch = Bilingual("Clear search", "Effacer la recherche")
    fun areaCount(shown: Int, total: Int) = when {
        shown < total -> Bilingual("$shown of $total areas", "$shown secteurs sur $total")
        total == 1 -> Bilingual("1 area", "1 secteur")
        else -> Bilingual("$total areas", "$total secteurs")
    }
    val hint = Bilingual("Search across Canada. Your search stays on this device.",
        "Cherchez partout au Canada. Votre recherche reste sur cet appareil.")
    val notFound = Bilingual("No matching area. Try a different name or site code.",
        "Aucun secteur trouvé. Essayez un autre nom ou code de site.")
    fun unavailable(gap: CatalogueGap) = when (gap) {
        CatalogueGap.NO_INDEX_POINT -> Bilingual("The forecast location isn’t verified.",
            "La position de ce secteur n’est pas vérifiée.")
        CatalogueGap.NO_ITEM -> Bilingual("This app has no verified link to this forecast.",
            "Cette appli n’a pas de lien vérifié vers ces prévisions.")
        CatalogueGap.AMBIGUOUS -> Bilingual("More than one report matches this area.",
            "Plusieurs bulletins correspondent à ce secteur.")
        CatalogueGap.STALE_ITEM -> Bilingual("The latest report on file is too old.",
            "Le dernier bulletin répertorié est trop ancien.")
        CatalogueGap.NO_FORECAST -> Bilingual("This report has no usable forecast.",
            "Ce bulletin ne contient pas de prévisions utilisables.")
        CatalogueGap.NO_ZONE -> Bilingual("The local time zone isn’t verified.",
            "Le fuseau horaire local n’est pas vérifié.")
    }
    val refine = Bilingual("Try a nearby town or another site code.",
        "Essayez une localité voisine ou un autre code de site.")
    val more = Bilingual("Show more areas", "Afficher plus de secteurs")
    val change = Bilingual("Change area", "Changer de secteur")
    val request = Bilingual("Get weather", "Voir la météo")
    val loading = Bilingual("Checking weather…", "Vérification en cours…")
    val refresh = Bilingual("Refresh", "Actualiser")
    val retry = Bilingual("Try again", "Réessayer")
    val current = Bilingual("Current conditions", "Conditions actuelles")
    val temperatureMissing = Bilingual("Temperature unavailable", "Température indisponible")
    val observed = Bilingual("Observed", "Observation")
    val missingTime = Bilingual("Time unavailable", "Heure indisponible")
    val source = Bilingual("Data source", "Source des données")
    val licence = Bilingual("ECCC data licence", "Licence de données d’ECCC")
    val openFailed = Bilingual("Unable to open the link. Copy the address above.",
        "Impossible d’ouvrir le lien. Copiez l’adresse ci-dessus.")
    val forecast = Bilingual("Local forecast", "Prévisions locales")
    val issued = Bilingual("Issued", "Émission")
    val noPeriods = Bilingual("No periods available for the current local date.",
        "Aucune période pour la date locale actuelle.")
    val failure = Bilingual("Couldn’t load the forecast.", "Impossible de charger les prévisions.")
    val alerts = Bilingual("Official alerts", "Alertes officielles")
    val risk = Bilingual("Risk level", "Niveau de risque")
    val noAlerts = Bilingual("No alerts reported", "Aucune alerte signalée")
    val unknownAlerts = Bilingual("Alert information unavailable", "Alertes indisponibles")
    val failedCheck = Bilingual("Latest check failed. Showing a previous warning.",
        "Échec de la dernière vérification. Alerte précédente affichée.")
    val oldAlerts = Bilingual("Alert information is out of date", "Alertes périmées")
    val checking = Bilingual("Checking alerts…", "Vérification des alertes…")
    val checked = Bilingual("Checked", "Vérification")
    val expires = Bilingual("Expires", "Expiration")
    val hideText = Bilingual("Hide bulletin", "Masquer le bulletin")
    val showText = Bilingual("Read bulletin", "Lire le bulletin")
}
