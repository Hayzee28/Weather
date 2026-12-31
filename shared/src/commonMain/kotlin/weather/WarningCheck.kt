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

    fun reconcile(reply: WarningStatus): WarningStatus {
        val previous = evidence.currentAt(through)
        val incoming = reply.currentAt(through)
        evidence = when {
            previous is WarningStatus.Outdated -> previous
            previous is WarningStatus.Active && incoming is WarningStatus.Active -> {
                // IDs include the event and area. Compare complete bulletins regardless of order.
                val same = previous.notices.associateBy { it.id } == incoming.notices.associateBy { it.id } &&
                    previous.cancellations == incoming.cancellations
                if (same) previous else previous.copy(
                    notices = (previous.notices + incoming.notices).distinctBy { it.id },
                    checkFailed = true,
                )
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
