#if WEATHER_AUDIT
import Foundation

/// Registered only on the audited Ktor Darwin session. Fixture responses stay on-device.
/// This intercepts URL loading after the reader and Ktor have constructed a URLRequest.
@objc(WeatherAuditProtocol)
final class WeatherAuditProtocol: URLProtocol, @unchecked Sendable {
    private static let env = ProcessInfo.processInfo.environment
    private static let live = env["WEATHER_LIVE"] == "1" && env["WEATHER_FIXTURE"] == nil
    private static let root = "https://api.weather.gc.ca/collections/"

    // Independent public site/point pairs. No prefix matching or extra query arguments.
    private static let sites = [
        ("on-118", "-75.69,45.4", "ottawa"),
        ("qc-147", "-73.55,45.51", "montreal"),
        ("bc-74", "-123.12,49.24", "vancouver"),
        ("nl-24", "-52.72,47.56", "stjohns")
    ]

    private enum Route {
        case forecast(String)
        case warnings(String)
    }

    private static func validate(_ request: URLRequest) -> Route? {
        guard request.httpMethod == "GET", request.httpBody == nil, request.httpBodyStream == nil,
              let url = request.url?.absoluteString,
              request.value(forHTTPHeaderField: "Accept") == "application/geo+json, application/json",
              request.value(forHTTPHeaderField: "User-Agent") == "Weather/1 (+https://github.com/Hayzee28/Weather)"
        else { return nil }

        let allowed = ["accept", "accept-encoding", "accept-language", "accept-charset",
                       "user-agent", "host", "connection", "cache-control"]
        for (key, value) in request.allHTTPHeaderFields ?? [:] {
            let lower = key.lowercased()
            guard allowed.contains(lower) else { return nil }
            if lower == "host" && value.lowercased() != "api.weather.gc.ca" { return nil }
            if lower == "cache-control" && value.lowercased() != "no-cache" { return nil }
        }
        for (item, point, city) in sites {
            if url == root + "citypageweather-realtime/items/\(item)?f=json" { return .forecast(item) }
            if url == root + "weather-alerts/items?bbox=\(point),\(point)&limit=50&f=json",
               request.value(forHTTPHeaderField: "Cache-Control")?.lowercased() == "no-cache" {
                return .warnings(city)
            }
        }
        return nil
    }

    private final class Counter: @unchecked Sendable {
        private let lock = NSLock()
        private var forecasts = 0
        private var warnings = 0
        private var rejected = 0
        private var challenges = 0

        private func publish() {
            let suffix = challenges == 0 ? "" : " R\(challenges)"
            let counts = "F\(forecasts) W\(warnings) X\(rejected)" + suffix
            DispatchQueue.main.async { WeatherAudit.report(counts) }
        }

        func challenge() {
            lock.lock()
            defer { lock.unlock() }
            challenges += 1
            publish()
        }

        func observe(_ route: Route?) -> Int {
            lock.lock()
            defer { lock.unlock() }
            switch route {
            case .forecast?: forecasts += 1
            case .warnings?: warnings += 1
            case nil: rejected += 1
            }
            publish()
            return forecasts
        }
    }
    private static let counter = Counter()

    override class func canInit(with request: URLRequest) -> Bool {
        // Live mode leaves transport, redirects and TLS with Darwin. Only a validated,
        // explicitly opted-in weather request can bypass the local fixture handler.
        return !live || validate(request) == nil
    }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        let scenario = Self.env["WEATHER_CASE"]
        var observed = request
        // Negative controls mutate a copy before the same policy check and never forward.
        if scenario == "missing-header" {
            observed.setValue(nil, forHTTPHeaderField: "Cache-Control")
        } else if scenario == "wrong-host" {
            observed.url = URL(string: "https://unexpected.invalid/")
        }

        let route = Self.validate(observed)
        let forecasts = Self.counter.observe(route)
        guard let route, Self.env["WEATHER_FIXTURE"] == "1", Self.env["WEATHER_LIVE"] == nil else {
            fail(.unsupportedURL)
            return
        }
        if scenario == "offline" { return fail(.notConnectedToInternet) }
        switch route {
        case .forecast(let item):
            if scenario == "retry" && forecasts == 1 { return reply(status: 503) }
            if scenario == "hang" { return } // exercise the actual Ktor request deadline
            if scenario == "http-302" {
                // A completed HTTP response exercises Ktor's status and Location handling.
                return reply(status: 302, headers: ["Location": "https://unexpected.invalid/"])
            }
            if scenario == "redirect" {
                // Deliver an actual redirect challenge. A follow-up request would be
                // intercepted by this same protocol and increment the rejection count.
                let target = URL(string: "https://unexpected.invalid/")!
                guard let url = request.url, let response = HTTPURLResponse(
                    url: url, statusCode: 302, httpVersion: "HTTP/1.1",
                    headerFields: ["Location": target.absoluteString]
                ) else { return fail(.badServerResponse) }
                guard let client else { return }
                Self.counter.challenge()
                client.urlProtocol(self, wasRedirectedTo: URLRequest(url: target),
                                    redirectResponse: response)
                return
            }
            sample(item)
        case .warnings(let city):
            if scenario == "timeout" { return fail(.timedOut) }
            if city == "stjohns" { return reply(status: 503) } // forecast-only sample
            sample(city + "-alerts", headers: ["Age": scenario == "aged" ? "90" : "0"])
        }
    }

    override func stopLoading() {
        // Except for the deliberate no-response case, all replies complete synchronously.
    }

    private func fail(_ code: URLError.Code) {
        client?.urlProtocol(self, didFailWithError: URLError(code))
    }

    private func sample(_ name: String, headers: [String: String] = [:]) {
        guard let path = Bundle.main.url(forResource: name, withExtension: "json",
                                         subdirectory: "WeatherSamples"),
              let bytes = try? Data(contentsOf: path)
        else { return fail(.fileDoesNotExist) }
        reply(status: 200, headers: headers, bytes: bytes)
    }

    private func reply(status: Int, headers: [String: String] = [:], bytes: Data = Data()) {
        var fields = headers
        fields["Content-Type"] = "application/geo+json"
        guard let url = request.url,
              let response = HTTPURLResponse(url: url, statusCode: status, httpVersion: "HTTP/1.1",
                                             headerFields: fields)
        else { return fail(.badServerResponse) }
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        if !bytes.isEmpty { client?.urlProtocol(self, didLoad: bytes) }
        client?.urlProtocolDidFinishLoading(self)
    }
}
#endif
