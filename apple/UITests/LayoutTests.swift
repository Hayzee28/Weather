import UIKit
import XCTest

final class LayoutTests: WeatherTestCase {
    func testRotateWithUnsavedSelectionAndResume() {
        XCUIDevice.shared.orientation = .portrait
        defer { XCUIDevice.shared.orientation = .portrait }
        start()
        choose("Ottawa", "Ottawa, ON")
        let portrait = app.frame
        XCTAssertGreaterThan(portrait.height, portrait.width)
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertGreaterThan(app.frame.width, app.frame.height)
        see("Ottawa, ON")
        tap("Get weather")
        see("0.1 °C")
        audit(1, 1)
        XCUIDevice.shared.press(.home)
        app.activate()
        XCUIDevice.shared.orientation = .portrait
        see("0.1 °C")
        see("Refresh")
        audit(1, 1)
    }

    func testLargeFrenchTextAndBulletinControls() {
        let size = UIContentSizeCategory.accessibilityLarge.rawValue
        start("montreal", arguments: ["-UIPreferredContentSizeCategoryName", size])
        XCTAssertEqual(app.staticTexts["weather-audit"].value as? String, size)
        tap("Français")
        see("Trouvez vos prévisions")
        search("Montreal", french: true)
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 3))
        tap("Montréal, QC")
        tap("Voir la météo")
        see("Conditions actuelles")
        see("Alertes officielles")
        see("bulletin météorologique spécial")
        let toggle = see("Masquer le bulletin")
        let body = contains("Neige et grésil en route pour le début de la semaine")
        XCTAssertLessThan(toggle.frame.minY, body.frame.minY)
        tap("Masquer le bulletin", towardTop: true)
        see("Lire le bulletin")
        tap("Lire le bulletin")
        contains("Neige et grésil en route pour le début de la semaine")
        tap("Effacer toutes les données locales")
        see("Find your forecast")
        audit(1, 1)
    }
}
