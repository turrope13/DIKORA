package ru.dikora.app.data.backup

/** Pure transition policy for a future durable recovery journal.
 * Does not authorize writes or enable public restore.
 */
internal enum class RestoreOperationState {
    PREPARING, PREPARED, APPLYING, ROLLING_BACK, COMMITTED, ROLLED_BACK, ABORTED, RECOVERY_REQUIRED;

    fun canTransitionTo(next: RestoreOperationState): Boolean = next in when (this) {
        PREPARING -> setOf(PREPARED, ABORTED)
        PREPARED -> setOf(APPLYING, ABORTED)
        APPLYING -> setOf(COMMITTED, ROLLING_BACK, RECOVERY_REQUIRED)
        ROLLING_BACK -> setOf(ROLLED_BACK, RECOVERY_REQUIRED)
        RECOVERY_REQUIRED -> setOf(ROLLING_BACK)
        COMMITTED, ROLLED_BACK, ABORTED -> emptySet()
    }

    val requiresRecovery: Boolean
        get() = this == APPLYING || this == ROLLING_BACK || this == RECOVERY_REQUIRED

    val isTerminal: Boolean
        get() = this == COMMITTED || this == ROLLED_BACK || this == ABORTED
}
