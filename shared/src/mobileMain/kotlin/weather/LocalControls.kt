package weather

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch

/** The launchers supply a private, non-backed-up directory. Never fall back to a public path. */
fun localWeather(directory: String?) = LocalWeather(PrivateWeatherFile(directory))

@Composable
internal fun LocalControls(controller: WeatherController, language: Language) {
    val local = controller.local ?: return
    val weather by controller.states.collectAsState()
    val state by local.state.collectAsState()
    val scope = rememberCoroutineScope()
    val choice = weather.selection
    val saved = state.area?.selection
    if (saved == null) {
        Text(LocalLabels.session[language])
    } else {
        val area = canadianCatalogue.entry(saved.site)!!
        Text("${LocalLabels.saved[language]} · ${area.label(language)} · ${saved.language.code}")
    }
    if (choice != null && choice != saved) {
        OutlinedButton(onClick = { scope.launch { controller.remember() } }) {
            Text((if (saved == null) LocalLabels.save else LocalLabels.replace)[language])
        }
    }
}

private object LocalLabels {
    val session = Bilingual("This session only", "Cette session seulement")
    val saved = Bilingual("Saved on this device", "Enregistré sur cet appareil")
    val save = Bilingual("Save this area", "Enregistrer cette région")
    val replace = Bilingual("Replace saved area", "Remplacer la région enregistrée")
}
