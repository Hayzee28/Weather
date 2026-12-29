#if WEATHER_LIVE_TEST
import XCTest

/// Compiled only for an explicit live run. The comparison uses a separate, ephemeral
/// client in the test runner and the public Montréal forecast point.
final class LiveWeatherTests: WeatherTestCase {
    private struct Feature: Decodable {
        struct Properties: Decodable {
            struct Temperature: Decodable {
                let units: [String: String]
                let value: [String: Double]
            }
            struct Observation: Decodable {
                let temperature: Temperature
                let timestamp: [String: String]
            }
            struct Outlook: Decodable { let timestamp: [String: String] }
            let identifier: String
            let currentConditions: Observation
            let forecastGroup: Outlook
        }
        let id: String
        let properties: Properties
    }

    private final class NoRedirect: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
        func urlSession(_ session: URLSession, task: URLSessionTask,
                        willPerformHTTPRedirection response: HTTPURLResponse,
                        newRequest request: URLRequest,
                        completionHandler: @escaping (URLRequest?) -> Void) {
            completionHandler(nil)
        }
    }

    private func reference() async throws -> Feature.Properties {
        let url = try XCTUnwrap(URL(string:
            "https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json"))
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 15
        config.httpCookieStorage = nil
        config.urlCache = nil
        config.urlCredentialStorage = nil
        let client = URLSession(configuration: config, delegate: NoRedirect(), delegateQueue: nil)
        defer { client.invalidateAndCancel() }
        var request = URLRequest(url: url)
        request.setValue("Weather-acceptance/1.0", forHTTPHeaderField: "User-Agent")
        let (data, response) = try await client.data(for: request)
        XCTAssertEqual((response as? HTTPURLResponse)?.statusCode, 200)
        let feature = try JSONDecoder().decode(Feature.self, from: data)
        XCTAssertEqual(feature.id, "qc-147")
        XCTAssertEqual(feature.properties.identifier, feature.id)
        return feature.properties
    }

    private func localStamp(_ raw: String?) throws -> String {
        let iso = ISO8601DateFormatter()
        let source = try XCTUnwrap(raw)
        let whole = iso.date(from: source)
        iso.formatOptions.insert(.withFractionalSeconds)
        let date = try XCTUnwrap(whole ?? iso.date(from: source))
        let format = DateFormatter()
        format.locale = Locale(identifier: "en_US_POSIX")
        format.timeZone = try XCTUnwrap(TimeZone(identifier: "America/Toronto"))
        format.dateFormat = "yyyy-MM-dd · HH:mm 'UTC'XXX"
        return format.string(from: date)
    }

    private func normalized(_ label: String) -> String {
        label.split(whereSeparator: { $0.isWhitespace }).joined(separator: " ")
    }

    private func receipt() throws -> Date {
        let label = contains("Downloaded ·", timeout: 22).label
        let format = DateFormatter()
        format.locale = Locale(identifier: "en_US_POSIX")
        format.dateFormat = "'Downloaded ·' yyyy-MM-dd · HH:mm:ss 'UTC'XXX"
        return try XCTUnwrap(format.date(from: normalized(label)))
    }

    func testFirstLiveRefreshAndIndependentComparison() async throws {
        start("live", environment: ["WEATHER_LIVE": "1"])
        choose("Montreal", "Montréal, QC")
        tap("Get weather")
        see("Refresh", timeout: 22)
        let before = try receipt()
        // The UI exposes seconds. Put the two attempts in distinct receipt seconds.
        try await Task.sleep(nanoseconds: 1_100_000_000)
        tap("Refresh", towardTop: true)
        see("Refresh", timeout: 22)
        let after = try receipt()
        XCTAssertGreaterThan(after, before)
        let source = try await reference()
        let current = source.currentConditions
        let value = contains(" °C", towardTop: true).label.replacingOccurrences(of: " °C", with: "")
        XCTAssertEqual(current.temperature.units["en"], "C")
        XCTAssertEqual(try XCTUnwrap(Double(value)), try XCTUnwrap(current.temperature.value["en"]))
        let observed = try localStamp(current.timestamp["en"])
        XCTAssertEqual(normalized(contains("Observed").label), "Observed " + observed)
        let issue = try localStamp(source.forecastGroup.timestamp["en"])
        see("Local forecast")
        // An active warning can have a separate Issued line above the forecast.
        let display = issue.replacingOccurrences(of: " · ", with: "  ·  ")
        see("Issued  " + display)
        tap("Save this area")
        see("Saved on this device · Montréal, QC · en")
        app.terminate()
        start("offline")
        contains("Cached forecast · download age")
        XCTAssertEqual(try receipt(), after)
        see("Alert information unavailable")
        audit(0, 0)
        tap("Clear all local data")
        see("Find your forecast")
        audit(0, 0)
    }
}
#endif
