package weather

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel

class WeatherApplication : Application() {
    val local by lazy { localWeather(noBackupFilesDir.absolutePath) }
}

// Configuration changes reuse the session. A new process starts with the private file only.
class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    val session = WeatherSession((application as WeatherApplication).local)
}

class MainActivity : ComponentActivity() {
    private val model by viewModels<WeatherViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val session = model.session
            BackHandler(enabled = session.hasUnfinishedSearch) { session.dismissSearch() }
            WeatherScreen(session)
        }
    }
}
