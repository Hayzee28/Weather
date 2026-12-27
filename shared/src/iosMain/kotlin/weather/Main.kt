package weather

import androidx.compose.ui.window.ComposeUIViewController

fun mainViewController(directory: () -> String?): platform.UIKit.UIViewController {
    val local = LocalWeather(RetryingWeatherFile(directory))
    return ComposeUIViewController { WeatherScreen(local) }
}
