import UIKit
import WeatherShared

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     configurationForConnecting session: UISceneSession,
                     options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let config = UISceneConfiguration(name: "Weather", sessionRole: session.role)
        config.delegateClass = WeatherScene.self
        return config
    }
}

// One controller per scene, retained across inactive/background transitions and resizes.
final class WeatherScene: UIResponder, UIWindowSceneDelegate {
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

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession,
               options connectionOptions: UIScene.ConnectionOptions) {
        guard let windowScene = scene as? UIWindowScene, window == nil else { return }
        let window = UIWindow(windowScene: windowScene)
        let resolve = { [weak self] () -> String? in self?.weatherDirectory() }
        #if WEATHER_AUDIT
        window.rootViewController = AppleFixtureKt.fixtureViewController(directory: resolve)
        #else
        window.rootViewController = MainKt.mainViewController(directory: resolve)
        #endif
        self.window = window
        window.makeKeyAndVisible()
    }
}
