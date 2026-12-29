import UIKit
import XCTest

/// Every test gets its own private directory. Relaunches in a test intentionally share it.
@MainActor
class WeatherTestCase: XCTestCase {
    let app = XCUIApplication()
    private let session = UUID().uuidString

    func start(_ scenario: String = "ottawa", environment: [String: String] = [:],
               arguments: [String] = []) {
        continueAfterFailure = false
        app.launchArguments = arguments
        app.launchEnvironment = environment
        app.launchEnvironment["WEATHER_TEST_SESSION"] = session
        app.launchEnvironment["WEATHER_CASE"] = scenario
        if environment["WEATHER_LIVE"] != "1" {
            app.launchEnvironment["WEATHER_FIXTURE"] = "1"
        }
        app.launch()
        audit(0, 0)
    }

    func audit(_ forecasts: Int, _ warnings: Int) {
        let expected = "F\(forecasts) W\(warnings) X0"
        let marker = app.staticTexts.matching(NSPredicate(
            format: "identifier == %@ AND label == %@", "weather-audit", expected
        )).firstMatch
        XCTAssertTrue(marker.waitForExistence(timeout: 10), "Expected Darwin counts \(expected)")
    }

    // Compose controls can merge a Text node into a clickable parent. Use its native
    // accessibility label rather than assuming a particular UIKit element type.
    func item(_ text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", text)).firstMatch
    }

    @discardableResult
    func see(_ text: String, timeout: TimeInterval = 5) -> XCUIElement {
        reveal(item(text), text, timeout: timeout)
    }

    @discardableResult
    func contains(_ snippet: String, timeout: TimeInterval = 5, towardTop: Bool = false) -> XCUIElement {
        let candidate = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS %@", snippet)).firstMatch
        return reveal(candidate, snippet, timeout: timeout, towardTop: towardTop)
    }

    func tap(_ text: String, towardTop: Bool = false) {
        let button = reveal(item(text), text, towardTop: towardTop, tapping: true)
        XCTAssertTrue(button.isEnabled, "Disabled control: \(text)")
        button.tap()
    }

    func search(_ query: String, french: Bool = false) {
        let label = french ? "Localité ou code de site" : "City, town or site code"
        let field = app.textFields.firstMatch
        if field.exists {
            reveal(field, label, tapping: true).tap()
        } else {
            tap(label)
        }
        app.typeText(query)
    }

    func choose(_ query: String, _ city: String, french: Bool = false) {
        search(query, french: french)
        tap(city)
        see(french ? "Voir la météo" : "Get weather")
    }

    // Move less than one viewport at a time, accounting for the on-screen keyboard.
    // Some Compose versions omit off-screen descendants from the accessibility tree.
    private func reveal(_ element: XCUIElement, _ description: String, timeout: TimeInterval = 5,
                        towardTop: Bool = false, tapping: Bool = false) -> XCUIElement {
        if !element.exists { _ = element.waitForExistence(timeout: timeout) }
        let keyboard = app.keyboards.firstMatch
        let screen = app.frame
        let bottom = keyboard.exists ? min(screen.maxY, keyboard.frame.minY) : screen.maxY
        let height = max(1, bottom - screen.minY)
        let viewport = CGRect(x: screen.minX, y: screen.minY, width: screen.width, height: height)
        for _ in 0..<18 {
            var up = towardTop
            if element.exists {
                let frame = element.frame
                if viewport.intersects(frame) && (!tapping || element.isHittable) {
                    return element
                }
                if !frame.isEmpty { up = frame.midY < viewport.midY }
            }
            let origin = app.coordinate(withNormalizedOffset: .zero)
            let high = origin.withOffset(CGVector(dx: screen.width * 0.5, dy: height * 0.22))
            let low = origin.withOffset(CGVector(dx: screen.width * 0.5, dy: height * 0.79))
            let start = up ? high : low
            start.press(forDuration: 0.05, thenDragTo: up ? low : high,
                        withVelocity: .slow, thenHoldForDuration: 0.15)
        }
        XCTFail("Unreachable UI element: \(description)")
        return element
    }
}

final class WeatherUITests: WeatherTestCase {
    func testSessionRefreshAndRequestDetails() {
        start()
        see("Find your forecast")
        tap("Français")
        see("Trouvez vos prévisions")
        tap("English")
        see("Find your forecast")
        choose("Ottawa", "Ottawa, ON")
        audit(0, 0)
        tap("Get weather")
        see("0.1 °C")
        audit(1, 1)
        tap("Refresh")
        audit(2, 2)
        see("No alerts reported")
        tap("Show last request")
        contains("ECCC s0000430 · en")
        see("2026-12-27T16:12:12Z")
        contains("https://api.weather.gc.ca/collections/")
        tap("Hide last request", towardTop: true)
        see("Show last request")
        audit(2, 2)
        app.terminate()
        start()
        see("Find your forecast")
        see("This session only")
        audit(0, 0)
    }

    func testSaveOfflineReplaceAndErase() {
        start()
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        see("No alerts reported")
        tap("Save this area")
        see("Saved on this device · Ottawa, ON · en")
        audit(1, 1)
        app.terminate()

        start("offline")
        contains("Cached forecast · download age")
        see("0.1 °C")
        see("Alert information unavailable")
        audit(0, 0)
        tap("Change area", towardTop: true)
        see("Find your forecast")
        choose("Montreal", "Montréal, QC")
        tap("Replace saved area")
        see("Saved on this device · Montréal, QC · en")
        audit(0, 0)
        app.terminate()

        start("offline")
        see("Montréal, QC")
        see("Get weather")
        tap("Clear all local data")
        see("Find your forecast")
        see("This session only")
        audit(0, 0)
        app.terminate()
        start()
        see("Find your forecast")
        see("This session only")
        XCTAssertFalse(item("Show last request").exists)
        audit(0, 0)
    }

    func testRetryAfterProviderFailure() {
        start("retry")
        choose("Ottawa", "Ottawa, ON")
        tap("Get weather")
        let error = see("The weather service is unavailable.")
        let retry = see("Try again")
        XCTAssertLessThan(error.frame.midY, retry.frame.midY)
        audit(1, 1)
        tap("Try again")
        see("0.1 °C")
        see("Refresh")
        audit(2, 2)
        XCTAssertFalse(item("The weather service is unavailable.").exists)
    }
}
