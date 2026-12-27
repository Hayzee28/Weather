import UIKit
import WeatherShared

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?

    #if WEATHER_STORAGE_CHECK
    private var resolutions = 0
    #endif

    private func weatherDirectory() -> String? {
        let files = FileManager.default
        do {
            let support = try files.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                        appropriateFor: nil, create: true)
            var folder = support.appendingPathComponent("Weather", isDirectory: true)
            #if WEATHER_STORAGE_CHECK
            resolutions += 1
            if resolutions == 1 { throw CocoaError(.fileWriteNoPermission) }
            #endif
            try files.createDirectory(at: folder, withIntermediateDirectories: true)
            var options = URLResourceValues()
            options.isExcludedFromBackup = true
            #if WEATHER_STORAGE_CHECK
            if resolutions == 2 { throw CocoaError(.fileWriteUnknown) }
            #endif
            try folder.setResourceValues(options)
            guard try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true else { return nil }
            #if WEATHER_STORAGE_CHECK
            precondition(resolutions == 3)
            #endif
            return folder.path
        } catch {
            return nil
        }
    }

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        let window = UIWindow(frame: UIScreen.main.bounds)
        window.rootViewController = MainKt.mainViewController(directory: { [weak self] in
            self?.weatherDirectory()
        })
        window.makeKeyAndVisible()
        self.window = window
        return true
    }
}
