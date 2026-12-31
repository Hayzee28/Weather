package weather

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Only the offline display build supplies measurement modifiers. Use the real button action.
internal interface WarningLayoutCheck {
    fun reading(value: String): Modifier
    @Composable fun disclosure(id: String, toggle: () -> Unit): Modifier
}

internal val LocalWarningLayoutCheck = staticCompositionLocalOf<WarningLayoutCheck?> { null }

private val warningInk = Color(0xFF803409)

@Composable
internal fun WarningHeading(status: WarningStatus, language: Language, progress: RequestProgress) {
    val progressText = when (progress) {
        RequestProgress.PENDING -> Labels.checking
        RequestProgress.VERIFYING -> Labels.verifying
        else -> null
    }
    val title = when (status) {
        is WarningStatus.Active -> Labels.alerts
        is WarningStatus.NoneReported -> Labels.noAlerts
        is WarningStatus.Outdated -> Labels.oldAlerts
        WarningStatus.Unavailable -> progressText ?: Labels.unknownAlerts
    }
    Reading(title[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = if (status is WarningStatus.Active) warningInk else MaterialTheme.colorScheme.onSurfaceVariant)
    if (progressText != null && status != WarningStatus.Unavailable) Reading(progressText[language])
}

@Composable
internal fun Alerts(place: Place, language: Language, status: WarningStatus, scroll: ScrollState) {
    val checked = when (status) {
        is WarningStatus.Active -> status.checkedAt
        is WarningStatus.NoneReported -> status.checkedAt
        is WarningStatus.Outdated -> status.lastCheckedAt
        WarningStatus.Unavailable -> null
    }
    val active = status as? WarningStatus.Active
    // A new issuance must be discoverable even during a long read. Reordering or losing
    // a notice leaves the reader's position alone.
    val ids = active?.notices.orEmpty().map { it.id to it.issuedAt }.toSet()
    var previous by remember(place.id, language) { mutableStateOf(ids) }
    LaunchedEffect(ids) {
        if (ids.any { it !in previous }) scroll.scrollTo(0)
        previous = ids
    }
    if (checked == null) return
    Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(),
        color = if (active != null) Color(0xFFFFEBC7) else Color.White) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (active?.checkFailed == true) {
                Reading(Labels.failedCheck[language], Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
            Reading("${Labels.checked[language]}  ${place.localStamp(checked)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (active != null) {
                val expanded = active.notices.map { notice ->
                    key(active.selection, notice.id, notice.issuedAt) { remember { mutableStateOf(false) } }
                }
                // Keep all summaries and their controls ahead of every open body.
                active.notices.forEachIndexed { index, notice ->
                    key(active.selection, notice.id, notice.issuedAt) {
                        val open = expanded[index]
                        NoticeSection(notice.id) {
                            if ((notice.language ?: active.selection.language) != language) {
                                Reading(Labels.originalWarning[language], fontWeight = FontWeight.SemiBold)
                            }
                            WarningSummary(place, language, notice)
                            val number = (index + 1).takeIf { active.notices.size > 1 }
                            BulletinButton(language, notice, number, open.value) { open.value = !open.value }
                        }
                    }
                }
                active.notices.forEachIndexed { index, notice ->
                    if (expanded[index].value) key(active.selection, notice.id, notice.issuedAt) {
                        NoticeSection(notice.id) { Bulletin(place, language, notice) }
                    }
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
private fun BulletinButton(
    language: Language, notice: Warning, number: Int?, expanded: Boolean, toggle: () -> Unit,
) {
    val action = (if (expanded) Labels.hideText else Labels.showText)[language]
    val label = if (number == null) action else "$action $number"
    val state = (if (expanded) Labels.expanded else Labels.collapsed)[language]
    val check = LocalWarningLayoutCheck.current?.disclosure(notice.id, toggle) ?: Modifier
    OutlinedButton(onClick = toggle, modifier = check.heightIn(min = 48.dp).semantics {
        stateDescription = state
    }) {
        Reading(label, Modifier.clearAndSetSemantics {
            contentDescription = "$label · ${notice.headline} · ${notice.affectedArea}"
        })
    }
}

@Composable
private fun Bulletin(place: Place, language: Language, notice: Warning) {
    HorizontalDivider(Modifier.padding(vertical = 5.dp), color = Color(0xFFE6C891))
    Reading(notice.headline, Modifier.semantics { heading() }, color = warningInk,
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Reading(notice.affectedArea, fontWeight = FontWeight.SemiBold)
    Reading(notice.authority.displayAuthority(language), style = MaterialTheme.typography.bodyMedium)
    notice.issuedAt?.let {
        Reading("${Labels.issued[language]}  ${place.localStamp(it)}", style = MaterialTheme.typography.bodyMedium)
    }
    notice.expiresAt?.let {
        Reading("${Labels.expires[language]}  ${place.localStamp(it)}", style = MaterialTheme.typography.bodyMedium)
    }
    Reading(notice.text)
}
