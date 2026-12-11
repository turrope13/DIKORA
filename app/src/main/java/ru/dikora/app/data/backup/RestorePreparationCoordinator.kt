package ru.dikora.app.data.backup

import java.io.IOException

/**
 * Experimental preparation only. Caller must hold exclusive isolation, supply consistent
 * logical exports and private independent snapshot/reference roots. Never writes live data.
 * A failed attempt retains the PREPARING journal and any partial checkpoint for startup review.
 */
internal class RestorePreparationCoordinator(
    private val journal: RestoreOperationJournal,
    private val snapshots: RestoreSnapshotStore,
    private val references: RestoreSnapshotReferenceStore
) {
    fun prepare(
        baseline: List<RestoreSnapshotSource>,
        candidate: List<RestoreSnapshotSource>,
        isolationStillHeld: () -> Boolean,
        checkCancellation: () -> Unit = {}
    ): RestoreOperationJournal.Record {
        val baselineNames = baseline.map { it.name }
        val candidateNames = candidate.map { it.name }
        require(baselineNames.size in 1..64 && candidateNames.size == baselineNames.size &&
            baselineNames.toSet().size == baselineNames.size &&
            candidateNames.toSet() == baselineNames.toSet() &&
            baselineNames.all { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) }) {
            "Checkpoint logical file sets must match"
        }
        checkCancellation()
        check(isolationStillHeld()) { "Isolation not confirmed" }
        requireDisjointRestoreRoots(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot())
        val record = journal.begin()
        fun guard() {
            checkCancellation()
            check(isolationStillHeld() && journal.read() == record) { "Preparation operation or isolation changed" }
        }
        guard()
        val before = snapshots.create(record.id, RestoreSnapshotKind.BASELINE, baseline, ::guard)
        guard()
        val after = snapshots.create(record.id, RestoreSnapshotKind.CANDIDATE, candidate, ::guard)
        guard()
        val pair = RestoreSnapshotReferences(before, after)
        references.persist(pair, snapshots, ::guard)
        guard()
        val observed = references.read(record.id, ::guard)
        if (observed != pair || !snapshots.verify(observed.baseline, ::guard).verified ||
            !snapshots.verify(observed.candidate, ::guard).verified) {
            throw IOException("Checkpoint preparation readback failed")
        }
        guard()
        val prepared = journal.transition(record, RestoreJournalPhase.PREPARED)
        if (!isolationStillHeld() || journal.read() != prepared) {
            throw IOException("Prepared operation could not be confirmed")
        }
        return prepared
    }
}
