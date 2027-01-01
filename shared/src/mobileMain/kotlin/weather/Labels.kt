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
    val backToReport = Bilingual("Back to forecast", "Retour aux prévisions")
    val change = Bilingual("Change area", "Changer de secteur")
    val originalForecast = Bilingual(
        "Forecast available in French only. Tap Français to return or request weather in English.",
        "Prévisions en anglais seulement. Touchez English pour revenir ou demandez la météo en français.",
    )
    val originalWarning = Bilingual("Bulletin shown in French.", "Bulletin affiché en anglais.")
    val request = Bilingual("Get weather", "Voir la météo")
    val loading = Bilingual("Checking weather…", "Vérification de la météo…")
    val refresh = Bilingual("Refresh", "Actualiser")
    val retryWeather = Bilingual("Retry weather", "Réessayer la météo")
    val retryRead = Bilingual("Retry reading saved area", "Relire la région enregistrée")
    val retrySave = Bilingual("Retry saving", "Réessayer l’enregistrement")
    val retryReplace = Bilingual("Retry replacing saved area", "Réessayer le remplacement de la région")
    val retryClear = Bilingual("Retry clearing local data", "Réessayer l’effacement des données locales")
    val retryDetails = Bilingual("This checks both the forecast and alerts.",
        "Cette demande vérifie les prévisions et les alertes.")
    val temperatureMissing = Bilingual("Temperature unavailable", "Température indisponible")
    val observed = Bilingual("Last observed", "Dernière observation")
    val observationAge = Bilingual("Observation age", "Âge de l’observation")
    val missingTime = Bilingual("Time unavailable", "Heure indisponible")
    val source = Bilingual("Data source", "Source des données")
    val detailsLicence = Bilingual("Forecast details and licence", "Détails des prévisions et licence")
    val details = Bilingual("Forecast details", "Détails des prévisions")
    val hideDetails = Bilingual("Hide forecast details", "Masquer les détails des prévisions")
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
    val finishing = Bilingual("Finishing update…", "Mise à jour en cours…")
    val verifying = Bilingual("Waiting for the forecast to verify alert status.",
        "En attente des prévisions pour vérifier l’état des alertes.")
    val checking = Bilingual("Checking alerts…", "Vérification des alertes…")
    val checked = Bilingual("Checked", "Vérification")
    val expires = Bilingual("Expires", "Expiration")
    val hideText = Bilingual("Hide bulletin", "Masquer le bulletin")
    val expanded = Bilingual("Expanded", "Déplié")
    val collapsed = Bilingual("Collapsed", "Replié")
    val showText = Bilingual("Read bulletin", "Lire le bulletin")
}

internal fun WeatherState.weatherAction(): Bilingual = when {
    forecastProgress == RequestProgress.PENDING -> Labels.loading
    warningProgress == RequestProgress.PENDING -> Labels.checking
    loading -> Labels.finishing
    error != null || warningProgress == RequestProgress.FAILED -> Labels.retryWeather
    latest != null -> Labels.refresh
    else -> Labels.request
}
