package weather

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class WeatherApplication : Application() {
    val local by lazy { localWeather(noBackupFilesDir.absolutePath) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val local = (application as WeatherApplication).local
        setContent { WeatherScreen(local) }
    }
}
