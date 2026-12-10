package ru.dikora.app.data.backup

import org.junit.Assert.*
import org.junit.Test

class BackupMergeDuplicateTest {
    @Test
    fun allDuplicateIncomingRecordsAreConflicts() {
        val records = listOf(MergeRecord("GEAR", "a", "{}"), MergeRecord("GEAR", "a", "{}"))
        val result = BackupMergePolicy.plan(emptyList(), records)
        assertEquals(listOf(MergeDecision.CONFLICT, MergeDecision.CONFLICT), result.map { it.decision })
    }

    @Test
    fun identitiesRemainScopedToModule() {
        val records = listOf(MergeRecord("GEAR", "a", "{}"), MergeRecord("MAP", "a", "{}"))
        assertEquals(listOf(MergeDecision.ADD, MergeDecision.ADD),
            BackupMergePolicy.plan(emptyList(), records).map { it.decision })
    }

    @Test
    fun localDuplicateRecordsAreConflicts() {
        val record = MergeRecord("GEAR", "a", "{}")
        assertEquals(MergeDecision.CONFLICT, BackupMergePolicy.plan(listOf(record, record), listOf(record)).single().decision)
    }
}
