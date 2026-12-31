package weather

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

internal val requestNotice = Bilingual(
    "ECCC sees your IP address and chosen area. One request gets the forecast. " +
        "Another checks alerts at the area’s public forecast point. Your language choice stays on this device.",
    "ECCC voit votre adresse IP et la région choisie. Une demande sert à obtenir les prévisions, " +
        "l’autre à vérifier les alertes au point de prévision public de la région. " +
        "La langue choisie reste sur cet appareil.",
)

@Composable
internal fun RequestNotice(language: Language) {
    Reading(requestNotice[language], color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall)
}
