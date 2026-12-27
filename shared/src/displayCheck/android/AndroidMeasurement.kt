package weather

internal actual fun recordDisplay(message: String) {
    android.util.Log.i("WeatherCheck", message)
}
