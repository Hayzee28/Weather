package weather

internal object Labels {
    val title = Bilingual("Weather", "Météo")
    val language = Bilingual("Français", "English")
    val choose = Bilingual("Find your forecast", "Trouvez vos prévisions")
    val search = Bilingual("City, town or site code", "Localité ou code de site")
    val hint = Bilingual("Search across Canada. Your search stays on this device.",
        "Cherchez partout au Canada. Votre recherche reste sur cet appareil.")
    val notFound = Bilingual("No matching area. Try a different name or site code.",
        "Aucun secteur trouvé. Essayez un autre nom ou code de site.")
    val unavailable = Bilingual("Forecast unavailable for this area", "Prévisions indisponibles pour ce secteur")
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
    val source = Bilingual("Source", "Source")
    val forecast = Bilingual("Local forecast", "Prévisions locales")
    val issued = Bilingual("Issued", "Émission")
    val noPeriods = Bilingual("No periods available for the current local date.",
        "Aucune période pour la date locale actuelle.")
    val failure = Bilingual("Couldn’t load the forecast.", "Impossible de charger les prévisions.")
}
