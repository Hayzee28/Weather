import XCTest

/// Every fault is confined to its own disposable simulator directory.
final class DarwinTests: WeatherTestCase {
    private let readError = "Saved data could not be read. Retry or clear it before saving."
    private let saved = "Saved on this device · Ottawa, ON · en"

    private func saveReport() {
        start()
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("No alerts reported")
        tap("Save this area")
        see(saved)
        audit(1, 1)
        app.terminate()
    }

    func testInterruptedWriteAndRetryPrivateDirectorySetup() {
        saveReport()
        start("offline", environment: ["WEATHER_FILE_CASE": "interrupted"])
        contains("Cached forecast · download age")
        see("0.1 °C")
        see("Alert information unavailable")
        see(saved)
        XCTAssertFalse(item("Show last request").exists)
        audit(0, 0)
        app.terminate()

        // The first resolver fails before directory creation, the second before
        // setting the backup flag, then a retry in this same session recovers.
        start("storage", environment: ["WEATHER_FILE_CASE": "inspect", "WEATHER_STORAGE_FAULTS": "1"])
        see(readError)
        tap("Try again")
        see(readError)
        tap("Try again")
        contains("Cached forecast · download age")
        see("0.1 °C")
        audit(0, 0)
        tap("Refresh")
        see("No alerts reported")
        audit(1, 1)
        XCUIDevice.shared.press(.home)
        app.activate()
        see("No alerts reported")
        audit(1, 1)
        tap("Clear all local data")
        see("Find your forecast")
        see("This session only")
        XCTAssertFalse(item("Show last request").exists)
        audit(1, 1)
        app.terminate()

        start("storage", environment: ["WEATHER_FILE_CASE": "empty"])
        see("This session only")
        audit(0, 0)
    }

    func testUnreadableSlotProtectedAndDamagedReportDiscarded() {
        saveReport()
        start("storage", environment: ["WEATHER_FILE_CASE": "blocked"])
        see("Find your forecast")
        choose("Montreal", "Montréal, QC")
        see(readError)
        XCTAssertFalse(item("Save this area").exists)
        XCTAssertFalse(item("Replace saved area").exists)
        audit(0, 0)
        app.terminate()

        start("storage", environment: ["WEATHER_FILE_CASE": "unblock"])
        see("0.1 °C")
        see(saved)
        audit(0, 0)
        app.terminate()

        start("storage", environment: ["WEATHER_FILE_CASE": "damaged"])
        see("Ottawa, ON")
        see("Get weather")
        see("Saved data is damaged. Request a forecast or choose an area again.")
        XCTAssertFalse(item("0.1 °C").exists)
        audit(0, 0)
    }

    func testFailedDeletionIsVisible() {
        start("storage", environment: ["WEATHER_FILE_CASE": "blocked"])
        see(readError)
        tap("Clear all local data")
        see("Erasing failed. Saved data may remain. Try clearing again.")
        audit(0, 0)
        app.terminate()

        start("storage", environment: ["WEATHER_FILE_CASE": "unblock"])
        tap("Clear all local data")
        see("This session only")
        audit(0, 0)
    }

    func testRequestDeadline() {
        start("hang")
        choose("Ottawa", "Ottawa, ON")
        let started = Date()
        tap("Get weather")
        audit(1, 1)
        see("The request timed out.", timeout: 22)
        // Allow for the tap, accessibility bridge and a busy simulator.
        let elapsed = Date().timeIntervalSince(started)
        XCTAssertGreaterThanOrEqual(elapsed, 14)
        XCTAssertLessThan(elapsed, 24)
        see("Try again")
        audit(1, 1)
    }

    func testCrossHostRedirectDoesNotStartAnotherRequest() {
        start("redirect")
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        // A URL loading challenge can terminate without delivering an HTTP response.
        // Check the actual challenge, terminal UI state and traffic after completion.
        expectTraffic("F1 W1 X0 R1")
        see("Try again", timeout: 22)
        // WeatherController requires a freshly accepted forecast before it can
        // publish Ottawa's empty response as an all-clear.
        see("Alert information unavailable")
        XCTAssertFalse(item("No alerts reported").exists)
        XCTAssertFalse(item("Refresh").exists)
        XCTAssertFalse(item("0.1 °C").exists)
        expectTraffic("F1 W1 X0 R1")
    }

    func testCompleted302IsAProviderErrorAndCannotBeFollowed() {
        start("http-302")
        choose("Vancouver", "Vancouver, BC")
        tap("Get weather")
        see("The weather service is unavailable.")
        see("Try again")
        // A positive alert must remain visible even when the forecast fails.
        see("Official alerts")
        see("coastal flooding warning")
        XCTAssertFalse(item("No alerts reported").exists)
        XCTAssertFalse(item("6.5 °C").exists)
        audit(1, 1)
    }

    private func expectTraffic(_ expected: String) {
        let marker = app.staticTexts.matching(NSPredicate(
            format: "identifier == %@ AND label == %@", "weather-audit", expected
        )).firstMatch
        XCTAssertTrue(marker.waitForExistence(timeout: 10), "Expected exact traffic counts \(expected)")
    }

    func testMissingRevalidationFailsTheAudit() {
        start("missing-header")
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("0.1 °C")
        see("Alert information unavailable")
        expectTraffic("F1 W0 X1")
    }

    func testUnexpectedHostFailsTheAudit() {
        start("wrong-host")
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("Try again")
        expectTraffic("F0 W0 X2")
    }
}
