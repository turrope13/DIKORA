package ru.dikora.app.data.backup

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupPreviewIntegrityTest {
    private fun snapshot(records: List<PortableRecord> = emptyList(),
        media: List<PortableMediaManifestEntry> = emptyList(),
        relationships: List<PortableRelationship> = emptyList()) =
        PortableDataSnapshot(PortableDataStatus.PARTIAL, emptyList(), records, media, relationships, emptyList())

    private fun photo(id: String) = PortableMediaManifestEntry(id,
        PortableMediaOwner("GEAR", "GEAR_ITEM", "gear"), emptyList(), "media/$id.jpg",
        emptyList(), "image/jpeg", 12L, "a".repeat(64), "jpeg", PortableMediaVerificationStatus.VERIFIED)

    @Test fun invalidRecordDoesNotBecomeAddProposal() {
        val invalid = MergeRecord("GEAR", "a", "not-json")
        val valid = MergeRecord("GEAR", "b", "{}")
        assertEquals(listOf(MergeDecision.SKIPPED, MergeDecision.ADD),
            BackupMergePolicy.plan(emptyList(), listOf(invalid, valid)).map { it.decision })
        assertEquals(MergeDecision.CONFLICT,
            BackupMergePolicy.plan(listOf(invalid), listOf(valid.copy(stableId = "a"))).single().decision)
    }

    @Test fun schemaVersionMismatchIsNotIdentical() {
        val record = PortableRecord("GEAR", "GEAR_ITEM", "a", 1, JSONObject())
        assertEquals(PortableMergeDecision.CONFLICT, PortableMergeAnalyzer.analyze(
            snapshot(listOf(record)), snapshot(listOf(record.copy(schemaVersion = 2)))).records.single().decision)
    }

    @Test fun unverifiedMediaCannotBeReused() {
        val verified = photo("a")
        val invalid = verified.copy(verificationStatus = PortableMediaVerificationStatus.INVALID)
        assertEquals(PortableMediaMergeDecision.SKIPPED, PortableMergeAnalyzer.analyze(
            snapshot(media = listOf(verified)), snapshot(media = listOf(invalid))).media.single().decision)
        assertEquals(PortableMediaMergeDecision.MEDIA_ID_CONFLICT, PortableMergeAnalyzer.analyze(
            snapshot(media = listOf(invalid)), snapshot(media = listOf(verified))).media.single().decision)
    }

    @Test fun sameDigestWithDifferentSizeIsNotReusable() {
        val local = photo("a")
        val incoming = local.copy(byteSize = 13L)
        val analysis = PortableMergeAnalyzer.analyze(snapshot(media = listOf(local)), snapshot(media = listOf(incoming)))
        assertEquals(PortableMediaMergeDecision.MEDIA_ID_CONFLICT, analysis.media.single().decision)
        assertFalse(analysis.mutationApplied)
    }

    @Test fun duplicateRelationshipIdentityAndScopedTargetConflictsAreDetected() {
        val edge = PortableRelationship("edge", "PLANNER", "PLAN", "p", "LINK",
            "MAP", "PLACE", "a", true, PortableRelationshipStatus.VALID, exclusive = true)
        val duplicate = PortableMergeAnalyzer.analyze(snapshot(), snapshot(relationships = listOf(edge, edge)))
        assertTrue(duplicate.relationships.all { it.conflict })
        val changed = edge.copy(relationshipId = "other", targetModule = "GEAR", targetEntityType = "ITEM")
        assertTrue(PortableMergeAnalyzer.analyze(snapshot(relationships = listOf(edge)),
            snapshot(relationships = listOf(changed))).relationships.single().conflict)
    }
}
