import XCTest

final class WarningTests: WeatherTestCase {
    func testVancouverRiskAreaAndExpiry() {
        start("vancouver")
        choose("Vancouver", "Vancouver, BC")
        tap("Get weather")
        see("6.5 °C")
        see("Official alerts")
        see("coastal flooding warning")
        see("Risk level · yellow")
        see("Coastline of Metro Vancouver incl. Vancouver and Musqueam FN")
        see("Environment and Climate Change Canada")
        contains("05:08 UTC-07:00")
        contains("21:08 UTC-07:00")
        contains("This warning is in effect for parts of the coast")
        audit(1, 1)
    }

    func testAllClearAgesWhileSceneIsInBackground() {
        start("resume")
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("No alerts reported")
        XCUIDevice.shared.press(.home)
        app.activate()
        see("Alert information is out of date")
        XCTAssertFalse(item("No alerts reported").exists)
        see("Mainly sunny. High plus 5. UV index 1 or low.")
        audit(1, 1)
    }

    func testExpiredEmptyCheckCannotClearWarnings() {
        checkFailure("stale", "Alert information is out of date")
    }

    func testFailedCheckLeavesForecastUsable() {
        checkFailure("timeout", "Alert information unavailable")
    }

    func testNonzeroAgeRejected() {
        checkFailure("aged", "Alert information unavailable")
    }

    private func checkFailure(_ scenario: String, _ expected: String) {
        start(scenario)
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("0.1 °C")
        see(expected)
        XCTAssertFalse(item("No alerts reported").exists)
        see("Mainly sunny. High plus 5. UV index 1 or low.")
        audit(1, 1)
    }
}
