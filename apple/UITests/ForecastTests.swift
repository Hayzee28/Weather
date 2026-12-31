import XCTest

final class ForecastTests: WeatherTestCase {
    func testOttawaLocalTimesPeriodsAndCredit() {
        start()
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("0.1 °C")
        see("Partly Cloudy")
        contains("10:00 UTC-05:00")
        contains("Environment and Climate Change Canada")
        tap("ECCC data licence")
        see("Opened https://eccc-msc.github.io/open-data/en/licence/")
        tap("Dismiss")
        contains("11:12:12 UTC-05:00")
        contains("Last attempt · 2026-12-27")
        see("No alerts reported")
        see("Local forecast")
        contains("05:00 UTC-05:00")
        see("Today")
        see("Mainly sunny. High plus 5. UV index 1 or low.")
        see("Tonight")
        see("Partly cloudy. Low plus 1.")
        audit(1, 1)
    }

    func testNewfoundlandHalfHourOffset() {
        start("nl")
        choose("s0000280", "St. John's, NL")
        tap("Get weather")
        see("4.5 °C")
        contains("11:30 UTC-03:30")
        contains("12:42:12 UTC-03:30")
        see("Local forecast")
        contains("11:00 UTC-03:30")
        audit(1, 1)
    }

    func testFrenchLicenceAndProviderLanguage() {
        start("montreal")
        tap("Français")
        see("Trouvez vos prévisions")
        choose("Montreal", "Montréal, QC", french: true)
        tap("Voir la météo")
        see("2 °C")
        see("Généralement nuageux")
        contains("Environnement et Changement climatique Canada")
        tap("Licence de données d’ECCC")
        see("Opened https://eccc-msc.github.io/open-data/fr/licence/")
        tap("Dismiss")
        tap("Masquer le bulletin")
        see("Lire le bulletin")
        see("Aujourd'hui")
        see("Ce soir et cette nuit")
        audit(1, 1)
    }
}
