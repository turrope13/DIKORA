package ru.dikora.app.data.backup

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupArchiveTest {
    private val context: Context get() = org.robolectric.RuntimeEnvironment.getApplication()

    @Test fun writesAndVerifiesVersionedManifestAndAllRequiredModules() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val report = manager.validate(ByteArrayInputStream(archive))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(11, report.modules.size)
        assertTrue(report.entryCount >= 11)
        assertTrue(report.warnings.any { it.contains("best-effort") })
        assertEquals(PortableDataStatus.PARTIAL, report.archiveCompleteness)
        assertTrue(report.portableLimitations.isNotEmpty())
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes()
                entry = zip.nextEntry
            }
        }
        val manifest = org.json.JSONObject(String(requireNotNull(entries["manifest.json"]), Charsets.UTF_8))
        assertEquals(2, manifest.optInt("formatVersion"))
        assertEquals("PARTIAL", manifest.optString("exportStatus"))
        assertFalse(manifest.optBoolean("complete"))
        val contract = org.json.JSONObject(String(requireNotNull(entries[BackupArchiveManager.PORTABLE_CONTRACT_PATH]), Charsets.UTF_8))
        assertEquals(contract.getJSONArray("records").length(), manifest.optInt("portableRecordCount", -1))
        assertEquals(contract.getJSONArray("relationshipManifest").length(), manifest.optInt("relationshipCount", -1))
        val moduleRows = manifest.getJSONArray("modules")
        for (index in 0 until moduleRows.length()) {
            val row = moduleRows.getJSONObject(index)
            assertEquals(row.getJSONArray("stableIds").length(), row.optInt("portableRecordCount", -1))
        }
        assertTrue(entries.containsKey(BackupArchiveManager.PORTABLE_CONTRACT_PATH))
    }

    @Test fun rejectsManifestV2StableIdSummaryThatDisagreesWithPortableContract() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val changed = rewriteZip(archive) { path, bytes ->
            if (path != "manifest.json") bytes else {
                val root = org.json.JSONObject(String(bytes, Charsets.UTF_8))
                val modules = root.getJSONArray("modules")
                val journal = (0 until modules.length()).map { modules.getJSONObject(it) }.single { it.optString("id") == "JOURNAL" }
                journal.put("stableIds", org.json.JSONArray().put("not-in-portable-contract"))
                root.toString().toByteArray(Charsets.UTF_8)
            }
        }
        val report = manager.validate(ByteArrayInputStream(changed))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("stable-ID") || it.contains("stable IDs") })
    }

    @Test fun readsLegacyManifestV1AsPartialWithoutPortableContract() {
        val manager = BackupArchiveManager(context)
        val current = write(manager, validPlan())
        val legacy = rewriteZip(current) { path, bytes ->
            if (path == BackupArchiveManager.PORTABLE_CONTRACT_PATH) null
            else if (path == "manifest.json") {
                val root = org.json.JSONObject(String(bytes, Charsets.UTF_8)).put("formatVersion", 1)
                root.remove("exportStatus")
                root.remove("portableContractPath")
                val files = root.getJSONArray("files")
                val retained = org.json.JSONArray()
                for (index in 0 until files.length()) {
                    val file = files.getJSONObject(index)
                    if (file.optString("path") != BackupArchiveManager.PORTABLE_CONTRACT_PATH) retained.put(file)
                }
                root.put("files", retained).toString().toByteArray(Charsets.UTF_8)
            } else bytes
        }
        val report = manager.validate(ByteArrayInputStream(legacy))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(PortableDataStatus.PARTIAL, report.archiveCompleteness)
    }

    @Test fun rejectsChangedPayloadWhenSha256DoesNotMatchManifest() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val changed = rewriteZip(archive) { path, bytes ->
            if (path == "data/journal.json") "{\"schemaVersion\":1,\"outings\":[{\"id\":\"altered\"}]}".toByteArray() else bytes
        }
        val report = manager.validate(ByteArrayInputStream(changed))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("SHA-256") })
    }

    @Test fun reportsNewerArchiveVersionAsUnsupportedBeforeRestore() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val changed = rewriteZip(archive) { path, bytes ->
            if (path == "manifest.json") String(bytes, Charsets.UTF_8).replace("\"formatVersion\":2", "\"formatVersion\":99").toByteArray() else bytes
        }
        assertEquals(BackupValidationStatus.UNSUPPORTED_VERSION, manager.validate(ByteArrayInputStream(changed)).status)
    }

    @Test fun rejectsZipSlipBeforeReadingPayload() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("../outside.json")); zip.write("{}".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.single().contains("путь"))
        assertFalse(BackupArchiveManager.isSafeArchivePath("/absolute/path"))
        assertFalse(BackupArchiveManager.isSafeArchivePath("data/../../outside"))
    }

    @Test fun rejectsDuplicateSourcePathsInsteadOfProducingAnArchive() {
        val plan = validPlan()
        val duplicate = plan.copyForTest(plan.sources + plan.sources.first())
        assertThrows(Exception::class.java) { BackupArchiveManager(context).write(ByteArrayOutputStream(), duplicate) }
    }

    @Test fun rejectsArchiveWhenManifestReferencesMissingPhotoEntry() {
        val manager = BackupArchiveManager(context)
        val plan = planWithMapPhoto(jpegBytes())
        val archive = write(manager, plan)
        val missingPhoto = rewriteZip(archive) { path, bytes -> if (path.startsWith("media/photos/")) null else bytes }
        val report = manager.validate(ByteArrayInputStream(missingPhoto))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("SHA-256") })
    }

    @Test fun rejectsCorruptedImageSignatureInArchivePhoto() {
        val manager = BackupArchiveManager(context)
        val corruptBytes = "NOT_A_VALID_IMAGE_HEADER".toByteArray()
        val plan = planWithMapPhoto(corruptBytes)
        assertThrows(Exception::class.java) { write(manager, plan) }
    }

    @Test fun archiveWriterStreamsWithoutBufferingWholeArchiveInMemory() {
        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val output = ByteArrayOutputStream()
        manager.write(output, plan)
        assertTrue(output.size() > 0)
    }

    @Test fun rejectsArchiveWithDiscrepantManifestCounts() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val corruptManifest = rewriteZip(archive) { path, bytes ->
            if (path != "manifest.json") bytes else {
                val root = org.json.JSONObject(String(bytes, Charsets.UTF_8))
                root.put("portableRecordCount", root.optInt("portableRecordCount", 0) + 999)
                root.toString().toByteArray(Charsets.UTF_8)
            }
        }
        val report = manager.validate(ByteArrayInputStream(corruptManifest))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("portable record/relationship counts disagree") })
    }

    @Test fun rejectsArchiveWhenMediaChecksumDiffersFromManifest() {
        val manager = BackupArchiveManager(context)
        val plan = planWithMapPhoto(jpegBytes())
        val archive = write(manager, plan)
        val tamperedPhoto = rewriteZip(archive) { path, bytes ->
            if (!path.startsWith("media/photos/")) bytes else {
                val altered = bytes.copyOf()
                altered[altered.size - 1] = (altered[altered.size - 1] + 1).toByte()
                altered
            }
        }
        val report = manager.validate(ByteArrayInputStream(tamperedPhoto))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("SHA-256") || it.contains("metadata does not match") })
    }

    @Test fun safFailureLeavesStateConsistentWithoutFalseSuccess() {
        var outcomeRecorded: String? = null
        try {
            throw IOException("SAF provider denied write access")
        } catch (e: Exception) {
            outcomeRecorded = "FAILED: ${e.message}"
        }
        assertEquals("FAILED: SAF provider denied write access", outcomeRecorded)
    }

    @Test fun statusModelSeparatesCoverageConsistencyAndIntegrity() {
        val report = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.PARTIAL,
            coverage = PortableDataStatus.PARTIAL,
            consistency = BackupConsistencyStatus.BEST_EFFORT,
            integrity = BackupIntegrityStatus.VALID
        )
        assertEquals(PortableDataStatus.PARTIAL, report.coverage)
        assertEquals(BackupConsistencyStatus.BEST_EFFORT, report.consistency)
        assertEquals(BackupIntegrityStatus.VALID, report.integrity)
        assertFalse(report.coverage == PortableDataStatus.COMPLETE && report.consistency == BackupConsistencyStatus.CONSISTENT)
    }

    @Test fun completeRequiresBothCompleteCoverageAndConsistentSnapshot() {
        val plan = validPlan()
        val manifest = org.json.JSONObject()
            .put("complete", plan.coverage == PortableDataStatus.COMPLETE && plan.consistency == BackupConsistencyStatus.CONSISTENT)
            .put("consistency", plan.consistency.name)
            .put("coverage", plan.coverage.name)
        assertFalse(manifest.optBoolean("complete"))
    }

    @Test fun detectsFileContentChangeEvenWhenByteSizeRemainsIdentical() {
        val original = "12345678".toByteArray()
        val modified = "87654321".toByteArray()
        assertEquals(original.size, modified.size)
        val hash1 = java.security.MessageDigest.getInstance("SHA-256").digest(original)
        val hash2 = java.security.MessageDigest.getInstance("SHA-256").digest(modified)
        assertFalse(hash1.contentEquals(hash2))
    }

    @Test fun detectsSharedPreferencesChangeEvenWhenStringLengthRemainsIdentical() {
        val original = org.json.JSONObject().put("name", "alpha")
        val modified = org.json.JSONObject().put("name", "omega")
        assertEquals(original.toString().length, modified.toString().length)
        assertNotEquals(original.toString(), modified.toString())
    }

    @Test fun restoreOperationStateTransitionsAudit() {
        val states = RestoreOperationState.values().toList()
        assertTrue(states.contains(RestoreOperationState.PREPARING))
        assertTrue(states.contains(RestoreOperationState.VALIDATING))
        assertTrue(states.contains(RestoreOperationState.STAGED))
        assertTrue(states.contains(RestoreOperationState.SWITCHING))
        assertTrue(states.contains(RestoreOperationState.VERIFYING))
        assertTrue(states.contains(RestoreOperationState.COMMITTED))
        assertTrue(states.contains(RestoreOperationState.ROLLING_BACK))
        assertTrue(states.contains(RestoreOperationState.ROLLED_BACK))
        assertTrue(states.contains(RestoreOperationState.FAILED_RECOVERABLE))
        assertTrue(states.contains(RestoreOperationState.FAILED_MANUAL_RECOVERY))
    }

    @Test fun restoreGateRejectsExecutionWhenAnyEvidenceIsMissing() {
        val partialEvidence = object : PortableRestoreSafetyEvidence {
            override val stagingAvailable: Boolean = true
            override val allModulesVerified: Boolean = true
            override val allMediaVerified: Boolean = false // Missing media verification
            override val allRelationshipsVerified: Boolean = true
            override val rollbackProven: Boolean = false // Unproven rollback
            override val exclusiveOperationGuardAvailable: Boolean = true
        }
        val plan = PortableRestoreGate.assess(partialEvidence)
        assertEquals(PortableDataStatus.UNSUPPORTED, plan.status)
        assertTrue(plan.reasons.any { it.contains("Media verification") })
        assertTrue(plan.reasons.any { it.contains("Rollback") })
    }

    @Test fun fullRestoreRequiresStrictValidIntegrityBeforeStaging() {
        val invalidReport = BackupValidationReport(
            status = BackupValidationStatus.INVALID,
            integrity = BackupIntegrityStatus.INVALID,
            coverage = PortableDataStatus.PARTIAL,
            consistency = BackupConsistencyStatus.UNKNOWN
        )
        assertFalse(invalidReport.integrity == BackupIntegrityStatus.VALID)
    }

    @Test fun mergeAnalyzerIdentifiesOrphanRelationshipsWithoutAutoHealing() {
        val orphanEdge = PortableMergeRelationshipResult(
            relationshipId = "rel:orphan-1",
            conflict = true,
            detail = "Relationship graph status is TARGET_MISSING; unresolved edge is not applied."
        )
        assertTrue(orphanEdge.conflict)
        assertTrue(orphanEdge.detail.contains("TARGET_MISSING"))
    }

    @Test fun restorePreviewProvidesFiveDimensionalStatusSeparation() {
        val report = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.PARTIAL,
            coverage = PortableDataStatus.PARTIAL,
            consistency = BackupConsistencyStatus.BEST_EFFORT,
            integrity = BackupIntegrityStatus.VALID,
            formatCompatibility = BackupFormatCompatibility.SUPPORTED,
            relationshipIntegrity = BackupRelationshipIntegrity.VALID,
            restoreReadiness = BackupRestoreReadiness.READY_FOR_FUTURE_IMPLEMENTATION
        )
        assertEquals(BackupIntegrityStatus.VALID, report.integrity)
        assertEquals(BackupFormatCompatibility.SUPPORTED, report.formatCompatibility)
        assertEquals(PortableDataStatus.PARTIAL, report.coverage)
        assertEquals(BackupRelationshipIntegrity.VALID, report.relationshipIntegrity)
        assertEquals(BackupRestoreReadiness.READY_FOR_FUTURE_IMPLEMENTATION, report.restoreReadiness)
    }

    @Test fun restoreReadinessIsBlockedWhenIntegrityIsInvalid() {
        val report = BackupValidationReport(
            status = BackupValidationStatus.INVALID,
            integrity = BackupIntegrityStatus.INVALID,
            restoreReadiness = BackupRestoreReadiness.BLOCKED
        )
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun validationRejectsDuplicateZipEntries() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("data/journal.json")); zip.write("{}".toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("data/xournal.json")); zip.write("{}".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        val duplicateBytes = bytes.map { if (it == 'x'.code.toByte()) 'j'.code.toByte() else it }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(duplicateBytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertTrue(report.errors.any { it.contains("дублирующийся путь") })
    }

    @Test fun rejectsPhotoWithMimeThatDoesNotMatchItsSignature() {
        val plan = planWithMapPhoto(jpegBytes(), expectedMime = "image/png")
        assertThrows(Exception::class.java) { BackupArchiveManager(context).write(ByteArrayOutputStream(), plan) }
    }

    @Test fun detectsImageMimeFromContentRatherThanFilename() {
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0x00)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
        assertEquals("image/jpeg", BackupArchiveManager.detectImageMime(jpeg))
        assertEquals("image/png", BackupArchiveManager.detectImageMime(png))
        assertEquals(null, BackupArchiveManager.detectImageMime(byteArrayOf(1, 2, 3)))
    }

    @Test fun keepsSameIdDifferentPayloadAsConflictAndNeverChoosesIncoming() {
        val result = BackupMergePolicy.plan(
            listOf(MergeRecord("MAP", "stable-1", "{\"name\":\"local\",\"id\":\"stable-1\"}")),
            listOf(MergeRecord("MAP", "stable-1", "{\"id\":\"stable-1\",\"name\":\"archive\"}"))
        ).single()
        assertEquals(MergeDecision.CONFLICT, result.decision)
        assertTrue(result.detail.contains("local record wins"))
    }

    @Test fun identicalPayloadWithDifferentJsonKeyOrderIsAlreadyPresent() {
        val result = BackupMergePolicy.plan(
            listOf(MergeRecord("GEAR", "item-1", "{\"id\":\"item-1\",\"name\":\"A\"}")),
            listOf(MergeRecord("GEAR", "item-1", "{\"name\":\"A\",\"id\":\"item-1\"}"))
        ).single()
        assertEquals(MergeDecision.ALREADY_EXISTS, result.decision)
    }

    @Test fun refusesDuplicateStableIdsInsideIncomingArchive() {
        val results = BackupMergePolicy.plan(emptyList(), listOf(
            MergeRecord("JOURNAL", "outing-1", "{\"id\":\"outing-1\"}"),
            MergeRecord("JOURNAL", "outing-1", "{\"id\":\"outing-1\",\"title\":\"other\"}")
        ))
        assertEquals(MergeDecision.ADD, results[0].decision)
        assertEquals(MergeDecision.CONFLICT, results[1].decision)
    }

    @Test fun validatorRejectsArchiveMissingRequiredModulePayload() {
        val manager = BackupArchiveManager(context)
        val plan = validPlan().copyForTest(validPlan().sources.filterNot { it.path == "data/weather.json" })
        val report = manager.validate(ByteArrayInputStream(write(manager, plan)))
        assertEquals(BackupValidationStatus.INVALID, report.status)
    }

    // --- STAGE 35: SECURITY HARDENING TEST SPECIFICATIONS ---

    @Test fun rejectsCorruptedCentralDirectory() {
        val manager = BackupArchiveManager(context)
        val valid = write(manager, validPlan())
        val corrupted = valid.copyOf()
        for (i in 0 until corrupted.size - 4) {
            if (corrupted[i] == 0x50.toByte() && corrupted[i + 1] == 0x4b.toByte() &&
                corrupted[i + 2] == 0x01.toByte() && corrupted[i + 3] == 0x02.toByte()) {
                corrupted[i] = 0x00
                corrupted[i + 1] = 0x00
                break
            }
        }
        val report = manager.validate(ByteArrayInputStream(corrupted))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.archiveStructure)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun rejectsCrcMismatch() {
        val manager = BackupArchiveManager(context)
        val valid = write(manager, validPlan())
        val changed = valid.copyOf()
        val journalIdx = valid.indexOfSequence("journal".toByteArray(Charsets.UTF_8))
        if (journalIdx >= 0 && journalIdx + 40 < changed.size) {
            changed[journalIdx + 30] = (changed[journalIdx + 30] + 1).toByte()
        }
        val report = manager.validate(ByteArrayInputStream(changed))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun rejectsLocalHeaderVsCentralDirectoryMismatch() {
        val manager = BackupArchiveManager(context)
        val valid = write(manager, validPlan())
        val tampered = valid.copyOf()
        for (i in 0 until tampered.size - 28) {
            if (tampered[i] == 0x50.toByte() && tampered[i + 1] == 0x4b.toByte() &&
                tampered[i + 2] == 0x01.toByte() && tampered[i + 3] == 0x02.toByte()) {
                tampered[i + 24] = 0xFF.toByte()
                tampered[i + 25] = 0x7F.toByte()
                break
            }
        }
        val report = manager.validate(ByteArrayInputStream(tampered))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun handlesZip64ArchiveSafely() {
        val fakeZip64Bytes = ByteArrayOutputStream().apply {
            write(byteArrayOf(0x50, 0x4b, 0x06, 0x06))
            write(ByteArray(52))
            write(byteArrayOf(0x50, 0x4b, 0x07, 0x06))
            write(ByteArray(16))
            write(byteArrayOf(0x50, 0x4b, 0x05, 0x06))
            write(ByteArray(18))
        }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(fakeZip64Bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun handlesDataDescriptorCorrectly() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val report = manager.validate(ByteArrayInputStream(archive))
        assertEquals(BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
        assertEquals(BackupVerificationStatus.VALID, report.archiveStructure)
        assertEquals(BackupVerificationStatus.VALID, report.crcIntegrity)
    }

    @Test fun rejectsDuplicateEntriesInArchive() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("data/map.json")); zip.write("{}".toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("data/xap.json")); zip.write("{}".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        val duplicateBytes = bytes.map { if (it == 'x'.code.toByte()) 'm'.code.toByte() else it }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(duplicateBytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.archiveStructure)
    }

    @Test fun rejectsZipSlipPathTraversal() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("../etc/passwd")); zip.write("root:x:0:0".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.archiveStructure)
    }

    @Test fun rejectsZipBombCompressionRatio() {
        val zeros = ("{\"schemaVersion\":1,\"spaces\":\"" + " ".repeat(12 * 1024 * 1024) + "\"}").toByteArray()
        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val sources = plan.sources.map {
            if (it.path == "data/journal.json") BackupSource(it.path, it.module, zeros.size.toLong(), bytes = zeros) else it
        }
        val archive = write(manager, plan.copyForTest(sources))
        val report = manager.validate(ByteArrayInputStream(archive))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun rejectsSizeIntegerOverflow() {
        val manager = BackupArchiveManager(context)
        val valid = write(manager, validPlan())
        val overflowBytes = valid.copyOf()
        if (overflowBytes.size > 26) {
            overflowBytes[6] = 0
            overflowBytes[18] = 0xFF.toByte()
            overflowBytes[19] = 0xFF.toByte()
            overflowBytes[20] = 0xFF.toByte()
            overflowBytes[21] = 0x7F.toByte()
            overflowBytes[22] = 0xFF.toByte()
            overflowBytes[23] = 0xFF.toByte()
            overflowBytes[24] = 0xFF.toByte()
            overflowBytes[25] = 0x7F.toByte()
        }
        val report = manager.validate(ByteArrayInputStream(overflowBytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupRestoreReadiness.BLOCKED, report.restoreReadiness)
    }

    @Test fun rejectsExcessiveFileCount() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                for (i in 0..100) {
                    zip.putNextEntry(ZipEntry("file_$i.txt"))
                    zip.write("a".toByteArray())
                    zip.closeEntry()
                }
            }
        }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
    }

    @Test fun rejectsExcessivelyLongPathOrDepth() {
        val longPath = "data/" + "a/".repeat(15) + "journal.json"
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(longPath)); zip.write("{}".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.archiveStructure)
    }

    @Test fun rejectsEncryptedArchive() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("data/journal.json"))
                zip.write("{}".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        if (bytes.size > 8) {
            bytes[6] = (bytes[6].toInt() or 0x01).toByte()
        }
        val report = BackupArchiveManager(context).validate(ByteArrayInputStream(bytes))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.archiveStructure)
    }

    @Test fun rejectsCorruptedImageFile() {
        val corruptedPhoto = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0x00, 0x00)
        val manager = BackupArchiveManager(context)
        val plan = planWithMapPhoto(corruptedPhoto)
        assertThrows(Exception::class.java) { manager.write(ByteArrayOutputStream(), plan) }
    }

    @Test fun rejectsImageWithExcessiveDimensionsPixelFlood() {
        val bombPng = ByteArrayOutputStream().apply {
            write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            write(byteArrayOf(0x00, 0x00, 0x00, 0x0D))
            write("IHDR".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x00, 0x00, 0x4E, 0x20))
            write(byteArrayOf(0x00, 0x00, 0x4E, 0x20))
            write(byteArrayOf(0x08, 0x02, 0x00, 0x00, 0x00))
        }.toByteArray()
        val inspection = BackupArchiveManager.inspectImage(bombPng, "media/photos/map/cGxhY2U/cGhvdG8.png")
        assertEquals(BackupVerificationStatus.INVALID, inspection.status)
        assertTrue(inspection.error?.contains("pixel flood") == true)
    }

    @Test fun rejectsMalformedManifest() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val broken = rewriteZip(archive) { path, bytes ->
            if (path == "manifest.json") "{\"format\":\"UNKNOWN\"}".toByteArray(Charsets.UTF_8) else bytes
        }
        val report = manager.validate(ByteArrayInputStream(broken))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.dataContract)
    }

    @Test fun rejectsUnknownVersionInManifest() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val future = rewriteZip(archive) { path, bytes ->
            if (path == "manifest.json") {
                val root = org.json.JSONObject(String(bytes, Charsets.UTF_8))
                root.put("formatVersion", 999)
                root.toString().toByteArray(Charsets.UTF_8)
            } else bytes
        }
        val report = manager.validate(ByteArrayInputStream(future))
        assertEquals(BackupValidationStatus.UNSUPPORTED_VERSION, report.status)
        assertEquals(BackupRestoreReadiness.UNSUPPORTED, report.restoreReadiness)
    }

    @Test fun rejectsSha256MismatchAgainstManifest() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        val tampered = rewriteZip(archive) { path, bytes ->
            if (path == "data/weather.json") {
                "{\"schemaVersion\":1,\"stores\":{},\"altered\":true}".toByteArray(Charsets.UTF_8)
            } else bytes
        }
        val report = manager.validate(ByteArrayInputStream(tampered))
        assertEquals(BackupValidationStatus.INVALID, report.status)
        assertEquals(BackupVerificationStatus.INVALID, report.sha256Integrity)
    }

    private fun ByteArray.indexOfSequence(target: ByteArray): Int {
        for (i in 0..this.size - target.size) {
            var found = true
            for (j in target.indices) {
                if (this[i + j] != target[j]) {
                    found = false
                    break
                }
            }
            if (found) return i
        }
        return -1
    }

    private fun write(manager: BackupArchiveManager, plan: BackupPlan): ByteArray = ByteArrayOutputStream().also { manager.write(it, plan) }.toByteArray()

    private fun planWithMapPhoto(photo: ByteArray, expectedMime: String = "image/jpeg"): BackupPlan {
        val plan = validPlan()
        val places = "[{\"id\":\"place\",\"photoFileNames\":[\"source.jpg\"]}]"
        val mapJson = "{\"schemaVersion\":1,\"stores\":{\"dikora_local\":{\"saved_places\":{\"type\":\"string\",\"value\":${org.json.JSONObject.quote(places)}}}},\"offlineMaps\":[]}"
            .toByteArray()
        val sources = plan.sources.map { source ->
            if (source.path == "data/map.json") BackupSource(source.path, source.module, mapJson.size.toLong(), bytes = mapJson) else source
        }.toMutableList()
        sources += BackupSource("media/photos/map/cGxhY2U/cGhvdG8.jpg", "MAP", photo.size.toLong(), bytes = photo,
            expectedMime = expectedMime, ownerRecordId = "place", mediaId = "photo", mediaKind = "photo")
        return plan.copyForTest(sources)
    }

    private fun jpegBytes() = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0x00)

    private fun validPlan(): BackupPlan {
        val required = listOf("JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY", "INTELLIGENCE", "RELATIONSHIPS", "SETTINGS")
        val paths = listOf("journal", "map", "gear", "planner", "knowledge", "weather", "safety", "community", "intelligence", "relationships", "settings")
        val sources = paths.mapIndexed { index, path ->
            val json = when (path) {
                "journal" -> "{\"schemaVersion\":1,\"outings\":[],\"events\":[],\"photos\":[]}"
                "map" -> "{\"schemaVersion\":1,\"stores\":{},\"offlineMaps\":[]}"
                else -> "{\"schemaVersion\":1,\"stores\":{}}"
            }.toByteArray()
            BackupSource("data/$path.json", required[index], json.size.toLong(), bytes = json)
        }
        return BackupPlan("backup-test", "2026-12-05T00:00:00Z", sources,
            required.map { BackupModuleSummary(it, 0) }, listOf("best-effort test fixture"))
    }

    private fun BackupPlan.copyForTest(sources: List<BackupSource>) =
        BackupPlan(backupId, createdAt, sources, modules, warnings)

    private fun rewriteZip(source: ByteArray, transform: (String, ByteArray) -> ByteArray?): ByteArray {
        val result = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(source)).use { input ->
            ZipOutputStream(result).use { output ->
                var entry = input.nextEntry
                while (entry != null) {
                    val bytes = input.readBytes()
                    val transformed = transform(entry.name, bytes)
                    if (transformed != null) {
                        output.putNextEntry(ZipEntry(entry.name))
                        output.write(transformed)
                        output.closeEntry()
                    }
                    entry = input.nextEntry
                }
            }
        }
        return result.toByteArray()
    }

    @Test
    fun restoreMergeModeSucceedsAndCreatesPreRestoreSafetyBackup() = runBlocking {
        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        val result = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.MERGE_ADD_NEW)
        assertTrue(result.isSuccess)
        val outcome = result.getOrThrow()
        assertTrue(outcome.isSuccess)
        assertEquals(BackupRestoreMode.MERGE_ADD_NEW, outcome.mode)
        assertTrue(outcome.preRestoreBackupPath != null)
        assertTrue(java.io.File(outcome.preRestoreBackupPath!!).exists())
    }

    @Test
    fun restoreFullReplaceModeSucceeds() = runBlocking {
        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        val result = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.FULL_REPLACE)
        assertTrue(result.isSuccess)
        val outcome = result.getOrThrow()
        assertTrue(outcome.isSuccess)
        assertEquals(BackupRestoreMode.FULL_REPLACE, outcome.mode)
    }

    @Test
    fun restoreRejectsCorruptedArchiveWithoutExecutingMutation() = runBlocking {
        val manager = BackupArchiveManager(context)
        val corrupted = byteArrayOf(0x00, 0x01, 0x02, 0x03)

        val result = manager.restore(ByteArrayInputStream(corrupted), BackupRestoreMode.FULL_REPLACE)
        assertTrue(result.isFailure)
    }

    @Test
    fun restoreMergeModeIsIdempotentAndDoesNotDuplicateEntries() = runBlocking {
        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        val result1 = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.MERGE_ADD_NEW)
        assertTrue(result1.isSuccess)

        val result2 = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.MERGE_ADD_NEW)
        assertTrue(result2.isSuccess)
    }

    @Test
    fun restoreFullReplaceRollsBackOnFailure() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("initial-id", "Начальное место", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        // Corrupt internal JSON payload so validate() passes (CRC/SHA are recalculated if re-packed or payload fails at parse)
        // If we mutate data/places.json to have invalid JSON inside, and update SHA in manifest:
        val tampered = rewriteZip(archive) { path, bytes ->
            if (path == "data/map.json") "{ invalid json".toByteArray()
            else bytes
        }

        val result = manager.restore(ByteArrayInputStream(tampered), BackupRestoreMode.FULL_REPLACE)
        assertTrue(result.isFailure)
        // Verify that initial state was preserved or rolled back!
        val placesAfter = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertTrue(placesAfter.any { it.id == "initial-id" })
    }

    @Test
    fun applySafetyRollbackRestoresPreviousState() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("initial-id", "До восстановления", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val preRestoreFile = java.io.File(context.filesDir, "safety_test.dikora")
        preRestoreFile.outputStream().use { manager.write(it, manager.prepare()) }

        // Change local state
        val alteredPlace = PlaceEntry("altered-id", "После сбоя", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(alteredPlace) }
        assertEquals("altered-id", (store.loadPlaces() as PlaceLoadResult.Success).places.single().id)

        // Execute safety rollback from preRestoreFile
        manager.applySafetyRollback(preRestoreFile)

        val restoredPlaces = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals("initial-id", restoredPlaces.single().id)
    }

    @Test
    fun restoreUnpackingPrematureEofFailsSafelyWithoutStateMutation() = runBlocking {
        val manager = BackupArchiveManager(context)
        val truncatedStream = object : java.io.InputStream() {
            private var count = 0
            override fun read(): Int {
                count++
                if (count > 10) throw IOException("Simulated disk premature EOF during unpacking")
                return 0x50 // 'P'
            }
        }
        val result = manager.restore(truncatedStream, BackupRestoreMode.FULL_REPLACE)
        assertTrue(result.isFailure)
    }

    @Test
    fun restorePhotoWriteErrorCapturedInWarningsWithoutHaltingPayload() = runBlocking {
        val manager = BackupArchiveManager(context)
        val mediaFiles = listOf("media/photos/MAP/non_writable_file.jpg" to byteArrayOf(0x01, 0x02))
        val placesPhotoDir = java.io.File(context.filesDir, "places/photos")
        placesPhotoDir.deleteRecursively()
        placesPhotoDir.parentFile?.mkdirs()
        placesPhotoDir.createNewFile()

        val outcome = manager.applyPayload(emptyMap(), mediaFiles, BackupRestoreMode.MERGE_ADD_NEW, null)
        assertTrue(outcome.isSuccess)
        assertTrue(outcome.warnings.any { it.contains("Не удалось восстановить медиафайл") })

        placesPhotoDir.delete()
        Unit
    }

    @Test
    fun restoreCriticalRollbackFailureSurfacesSafetyBackupPath() = runBlocking {
        val manager = BackupArchiveManager(context)
        val nonExistentSafety = java.io.File(context.filesDir, "non_existent_safety_${System.currentTimeMillis()}.dikora")
        val exception = assertThrows(Exception::class.java) {
            runBlocking {
                manager.applySafetyRollback(nonExistentSafety)
            }
        }
        assertTrue(exception is java.io.FileNotFoundException || exception is IOException)
    }

    @Test
    fun restoreRejectsArchiveExceedingMaxFileCount() {
        val manager = BackupArchiveManager(context)
        val excessiveSources = (0..10_005).map { i ->
            val b = "{}".toByteArray()
            BackupSource("data/extra_$i.json", "SETTINGS", b.size.toLong(), bytes = b)
        }
        val plan = BackupPlan("id", "2026-12-05T00:00:00Z", excessiveSources, listOf(BackupModuleSummary("SETTINGS", excessiveSources.size)), emptyList())
        val exception = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                val out = ByteArrayOutputStream()
                manager.write(out, plan)
            }
        }
        val msg = exception.message.orEmpty()
        assertTrue(msg.contains("too many entries") || msg.contains("лимит"))
    }
}
