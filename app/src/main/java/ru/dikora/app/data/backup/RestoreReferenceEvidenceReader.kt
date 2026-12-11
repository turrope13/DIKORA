package ru.dikora.app.data.backup

import java.io.IOException
import java.util.UUID

/**
 * Read-only experimental bridge from independent durable references to protocol evidence.
 * A caller must still hold exclusive isolation; this is not a restore executor.
 * Both roles are checked against the same observed record. A damaged candidate
 * does not hide a usable baseline, but an unreadable reference record invalidates both.
 */
internal class RestoreReferenceEvidenceReader(
    private val references: RestoreSnapshotReferenceStore,
    private val snapshots: RestoreSnapshotStore
) {
    fun inspect(
        operationId: UUID,
        checkCancellation: () -> Unit = {}
    ): Pair<RestoreCheckpointEvidence, RestoreCheckpointEvidence> {
        fun evidence(role: RestoreCheckpointRole, result: RestoreCheckpointVerification) =
            RestoreCheckpointEvidence(operationId, role, result)
        fun unavailable(): Pair<RestoreCheckpointEvidence, RestoreCheckpointEvidence> {
            val failure = RestoreCheckpointVerification(false, "Independent reference record unavailable or changed")
            return evidence(RestoreCheckpointRole.BASELINE, failure) to
                evidence(RestoreCheckpointRole.CANDIDATE, failure)
        }
        checkCancellation()
        return try {
            val pair = references.read(operationId, checkCancellation)
            val baseline = snapshots.verify(pair.baseline, checkCancellation)
            val candidate = snapshots.verify(pair.candidate, checkCancellation)
            checkCancellation()
            if (references.read(operationId, checkCancellation) != pair) return unavailable()
            evidence(RestoreCheckpointRole.BASELINE, baseline) to
                evidence(RestoreCheckpointRole.CANDIDATE, candidate)
        } catch (_: IOException) {
            unavailable()
        } catch (_: SecurityException) {
            unavailable()
        } catch (_: IllegalArgumentException) {
            unavailable()
        }
    }
}
