package weather

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val warningInk = Color(0xFF803409)

@Composable
internal fun Alerts(place: Place, language: Language, status: WarningStatus, loading: Boolean) {
    val title = when (status) {
        is WarningStatus.Active -> Labels.alerts
        is WarningStatus.NoneReported -> Labels.noAlerts
        is WarningStatus.Outdated -> Labels.oldAlerts
        WarningStatus.Unavailable -> if (loading) Labels.checking else Labels.unknownAlerts
    }
    val checked = when (status) {
        is WarningStatus.Active -> status.checkedAt
        is WarningStatus.NoneReported -> status.checkedAt
        is WarningStatus.Outdated -> status.lastCheckedAt
        WarningStatus.Unavailable -> null
    }
    val active = status as? WarningStatus.Active
    Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(),
        color = if (active != null) Color(0xFFFFEBC7) else Color.White) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Reading(place.label(language), Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Reading(title[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (active != null) warningInk else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (active?.checkFailed == true) {
                Reading(Labels.failedCheck[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
            if (checked != null) {
                Reading("${Labels.checked[language]}  ${place.localStamp(checked)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            if (active != null) {
                for (notice in active.notices) key(notice.id, notice.issuedAt) {
                    NoticeSection(notice.id) { WarningSummary(place, language, notice) }
                }
                for (notice in active.notices) key(notice.id, notice.issuedAt) {
                    NoticeSection(notice.id) { Bulletin(place, language, notice) }
                }
            }
        }
    }
}

@Composable
private fun WarningSummary(place: Place, language: Language, notice: Warning) {
    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Color(0xFFE6C891))
    Reading(notice.headline, Modifier.semantics {
        heading()
        liveRegion = LiveRegionMode.Polite
    },
        color = warningInk, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    notice.riskLevel?.let { Reading("${Labels.risk[language]} · $it", fontWeight = FontWeight.Bold) }
    Reading(notice.affectedArea, fontWeight = FontWeight.SemiBold)
    val expiry = notice.expiresAt?.let { place.localStamp(it) } ?: Labels.missingTime[language]
    Reading("${Labels.expires[language]}  $expiry", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Bulletin(place: Place, language: Language, notice: Warning) {
    var expanded by remember { mutableStateOf(true) }
    TextButton(onClick = { expanded = !expanded }) {
        Reading((if (expanded) Labels.hideText else Labels.showText)[language])
    }
    if (expanded) {
        Reading(notice.authority.displayAuthority(language), style = MaterialTheme.typography.bodyMedium)
        notice.issuedAt?.let {
            Reading("${Labels.issued[language]}  ${place.localStamp(it)}", style = MaterialTheme.typography.bodyMedium)
        }
        Reading(notice.text)
    }
}
