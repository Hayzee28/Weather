import UIKit
import WeatherShared

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?

    private func weatherDirectory() -> String? {
        let files = FileManager.default
        do {
            let support = try files.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                        appropriateFor: nil, create: true)
            var folder = support.appendingPathComponent("Weather", isDirectory: true)
            try files.createDirectory(at: folder, withIntermediateDirectories: true)
            var options = URLResourceValues()
            options.isExcludedFromBackup = true
            try folder.setResourceValues(options)
            guard try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true else { return nil }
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
