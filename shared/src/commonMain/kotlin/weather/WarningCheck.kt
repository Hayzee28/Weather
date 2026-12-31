package weather

import kotlin.time.Instant

/** One provider timestamp for the current selection. Never saved with a forecast. */
internal class WarningCheck(
    val checkedAt: Instant,
    private var evidence: WarningStatus,
    private var through: Instant,
) {
    // Age hidden negatives too. A clock rollback must not restore an expired member of a set.
    fun age(time: Instant) {
        if (time > through) through = time
    }

    // Hidden cancellations and visible bulletins must use the same language for comparisons.
    fun selectLanguage(choice: Selection) {
        evidence = evidence.forSelection(choice)
    }

    fun reconcile(reply: WarningStatus): WarningStatus {
        val previous = evidence.currentAt(through)
        val incoming = reply.currentAt(through)
        evidence = when {
            previous is WarningStatus.Outdated -> previous
            previous is WarningStatus.Active && incoming is WarningStatus.Active -> {
                // IDs include the event and area. Compare complete bulletins regardless of order.
                val aligned = incoming.forSelection(previous.selection) as WarningStatus.Active
                val same = previous.notices.associateBy { it.id } == aligned.notices.associateBy { it.id } &&
                    previous.cancellations == aligned.cancellations &&
                    (previous.alternate.isEmpty() || aligned.alternate.isEmpty() ||
                        previous.alternate.associateBy { it.id } == aligned.alternate.associateBy { it.id })
                if (same) {
                    // An identical check may supply previously missing wording. Retain the
                    // original order, timestamps and any unresolved conflict.
                    if (previous.alternate.isEmpty() && aligned.alternate.isNotEmpty()) {
                        val translations = aligned.alternate.associateBy { it.id }
                        previous.copy(alternate = previous.notices.map { translations.getValue(it.id) })
                    } else previous
                } else {
                    val known = previous.notices.mapTo(mutableSetOf()) { it.id }
                    // Each new ID carries only its own validated wording. A partial alternate
                    // must never replace the complete set when the user switches language.
                    previous.copy(
                        notices = previous.notices + aligned.notices.filterNot { it.id in known },
                        alternate = previous.alternate + aligned.alternate.filterNot { it.id in known },
                        checkFailed = true,
                    )
                }
            }
            previous is WarningStatus.Active -> previous.copy(checkFailed = true)
            incoming is WarningStatus.Active -> incoming.copy(checkFailed = true)
            previous == incoming -> previous
            // Different cancellations or validity limits invalidate this check. A repeat from
            // the same timestamp cannot resolve the disagreement.
            else -> WarningStatus.Unavailable
        }
        return evidence
    }
}
