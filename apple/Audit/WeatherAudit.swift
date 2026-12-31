#if WEATHER_AUDIT
#if !targetEnvironment(simulator)
#error("The weather audit uses a disposable simulator only.")
#endif
import UIKit

/// The UI suite observes aggregate counts only. The marker cannot intercept touches.
enum WeatherAudit {
    @MainActor private static weak var marker: UILabel?

    @MainActor static func attach(to window: UIWindow) {
        let badge = UILabel(frame: CGRect(x: 4, y: 4, width: 2, height: 2))
        badge.isUserInteractionEnabled = false
        badge.isAccessibilityElement = true
        badge.accessibilityTraits = .staticText
        badge.accessibilityIdentifier = "weather-audit"
        badge.accessibilityLabel = "F0 W0 X0"
        badge.accessibilityValue = UIApplication.shared.preferredContentSizeCategory.rawValue
        window.addSubview(badge)
        marker = badge
    }

    @MainActor static func report(_ counts: String) {
        marker?.accessibilityLabel = counts
    }

    /// Keep each test in its own random, private subdirectory across cold launches.
    /// The ordinary resolver has already checked backup exclusion on the parent.
    static func prepareStorage(_ root: URL) throws -> String {
        let env = ProcessInfo.processInfo.environment
        guard let key = env["WEATHER_TEST_SESSION"], let session = UUID(uuidString: key) else {
            throw CocoaError(.fileWriteInvalidFileName)
        }
        let files = FileManager.default
        var folder = root.appendingPathComponent(session.uuidString, isDirectory: true)
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try folder.setResourceValues(values)
        guard try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true else {
            throw CocoaError(.fileWriteNoPermission)
        }

        let record = folder.appendingPathComponent("weather-v1.json")
        let pending = folder.appendingPathComponent("weather-v1.pending")
        let obstacle = pending.appendingPathComponent("obstacle")
        switch env["WEATHER_FILE_CASE"] {
        case "interrupted":
            try Data("unfinished".utf8).write(to: pending)
        case "inspect":
            // Restart must have discarded the temporary replacement. Neither warnings nor
            // transport details are part of the valid saved forecast.
            let raw = try String(contentsOf: record, encoding: .utf8)
            precondition(!files.fileExists(atPath: pending.path))
            for token in ["api.weather.gc.ca", "lastRequest", "warningHints", "warnings", "checkedAt"] {
                precondition(!raw.contains(token), "A session field persisted")
            }
        case "damaged":
            // Preserve an independently valid identity while making the forecast unreadable.
            let raw = try Data(contentsOf: record)
            guard var data = try JSONSerialization.jsonObject(with: raw) as? [String: Any],
                  var area = data["area"] as? [String: Any], area["latest"] != nil else {
                throw CocoaError(.fileReadCorruptFile)
            }
            area["latest"] = ["unexpected": true]
            data["area"] = area
            try JSONSerialization.data(withJSONObject: data).write(to: record, options: .atomic)
        case "blocked":
            // A non-empty directory where a pending file should be makes the real Okio
            // removal fail, even if the simulator's host process can override POSIX modes.
            try files.createDirectory(at: pending, withIntermediateDirectories: false)
            try Data().write(to: obstacle)
        case "unblock":
            try files.removeItem(at: obstacle)
            try files.removeItem(at: pending)
        case "empty":
            let remaining = try files.contentsOfDirectory(atPath: folder.path)
            precondition(remaining.isEmpty, "Clearing left a record in the test directory")
        case nil:
            break
        default:
            throw CocoaError(.fileReadUnknown)
        }
        return folder.path
    }
}
#endif
