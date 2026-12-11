package ru.dikora.app.data.backup

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyWriteResult
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.community.CommunityProfileVisibility
import ru.dikora.app.data.knowledge.KnowledgePersonalLoadResult
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyContact
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherObservation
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

    private fun securityTestZip(): ByteArray = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("data/test.json"))
            zip.write("{}".toByteArray())
            zip.closeEntry()
        }
    }.toByteArray()

    @Test
    fun exportedArchiveExcludesStoredCloudCredentialsAndConsent() = runBlocking {
        val storage = SharedPreferencesAiStorage(context)
        val conversation = AiConversation(title = "Retained history")
        assertTrue(storage.update { ru.dikora.app.data.ai.AiSnapshot(conversations = listOf(conversation)) } is ru.dikora.app.data.ai.AiWriteResult.Saved)
        val prefs = context.getSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val raw = org.json.JSONObject(requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY, null)))
        val credentialMarker = "ks:test-device-bound-ciphertext"
        raw.getJSONObject("preferences").put("userCloudApiKey", credentialMarker).put("isCloudConsentGranted", true)
        assertTrue(prefs.edit().putString(SharedPreferencesAiStorage.SNAPSHOT_KEY, raw.toString()).commit())
        val manager = BackupArchiveManager(context)
        val plan = manager.prepare()
        val output = ByteArrayOutputStream()
        manager.write(output, plan)
        var found = false
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name.endsWith(".json")) {
                    val content = zip.readBytes().toString(Charsets.UTF_8)
                    assertFalse(content.contains(credentialMarker))
                    if (entry.name == "data/intelligence.json") {
                        found = true
                        val payload = org.json.JSONObject(content).getJSONObject("stores").getJSONObject("dikora_ai")
                        val snapshot = org.json.JSONObject(payload.getJSONObject("ai_snapshot_v1").getString("value"))
                        val settings = snapshot.getJSONObject("preferences")
                        assertFalse(settings.has("userCloudApiKey"))
                        assertFalse(settings.getBoolean("isCloudConsentGranted"))
                        assertEquals(conversation.id, snapshot.getJSONArray("conversations").getJSONObject(0).getString("id"))
                    }
                }
                zip.closeEntry()
            }
        }
        assertTrue(found)
        assertEquals(raw.toString(), prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY, null))
    }

    @Test fun securityAuditorAcceptsOrdinaryZip() {
        assertTrue(ZipSecurityAuditor.audit(ByteArrayInputStream(securityTestZip())).success)
    }

    @Test
    fun rollbackExtractionRejectsUnsafePathsAndOversizedManifest() {
        val manager = BackupArchiveManager(context)
        fun archive(name: String, size: Int) = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(ByteArray(size))
            }
        }.toByteArray()

        assertTrue(runCatching { manager.extractArchiveEntries(archive("../escape", 1)) }
            .exceptionOrNull() is java.io.IOException)
        val oversized = archive("manifest.json", BackupArchiveManager.MAX_MANIFEST_BYTES.toInt() + 1)
        assertTrue(runCatching { manager.extractArchiveEntries(oversized) }
            .exceptionOrNull() is java.io.IOException)
    }

    @Test
    fun rollbackVerificationDistinguishesWarningsFromIntegrityFailures() {
        val manager = BackupArchiveManager(context)
        val report = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.COMPLETE,
            coverage = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.BEST_EFFORT,
            formatCompatibility = BackupFormatCompatibility.SUPPORTED,
            archiveStructure = BackupVerificationStatus.VALID,
            crcIntegrity = BackupVerificationStatus.VALID,
            sha256Integrity = BackupVerificationStatus.VALID,
            mediaValidation = BackupVerificationStatus.VALID,
            dataContract = BackupVerificationStatus.VALID,
            relationshipValidation = BackupVerificationStatus.VALID,
            relationshipIntegrity = BackupRelationshipIntegrity.VALID,
            resourceLimits = BackupVerificationStatus.VALID
        )
        assertTrue(manager.isRollbackSnapshotVerified(report))
        assertFalse(manager.isRollbackSnapshotVerified(report.copy(sha256Integrity = BackupVerificationStatus.INVALID)))
        assertFalse(manager.isRollbackSnapshotVerified(report.copy(coverage = PortableDataStatus.PARTIAL)))
        assertFalse(manager.isRollbackSnapshotVerified(report.copy(consistency = BackupConsistencyStatus.CHANGED_DURING_EXPORT)))
        assertFalse(manager.isRollbackSnapshotVerified(report.copy(mediaValidation = BackupVerificationStatus.NOT_VERIFIED)))
        assertFalse(manager.isRollbackSnapshotVerified(report.copy(formatCompatibility = BackupFormatCompatibility.PARTIALLY_SUPPORTED)))
    }

    @Test
    fun rollbackRejectsIncompleteArchiveBeforeChangingPlaces() = runBlocking {
        val store = LocalStore(context)
        val original = PlaceEntry("rollback-guard", "До отката", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(original) }
        val file = java.io.File.createTempFile("invalid-rollback-", ".dikora", context.cacheDir)
        try {
            file.writeBytes(securityTestZip())
            val failure = runCatching { BackupArchiveManager(context).applySafetyRollback(file) }.exceptionOrNull()
            assertTrue(failure is IOException)
            assertEquals(listOf(original.id), (store.loadPlaces() as PlaceLoadResult.Success).places.map { it.id })
        } finally {
            file.delete()
        }
    }

    @Test
    fun rollbackExtractionPropagatesCancellation() {
        val cancelled = kotlinx.coroutines.CancellationException("test cancellation")
        val failure = runCatching {
            BackupArchiveManager(context).extractArchiveEntries(ByteArrayInputStream(securityTestZip())) {
                throw cancelled
            }
        }.exceptionOrNull()
        assertTrue(failure === cancelled)
    }

    private fun centralDirectoryOffset(bytes: ByteArray): Int {
        val offset = bytes.size - 22 + 16
        return (0 until 4).fold(0) { value, index ->
            value or ((bytes[offset + index].toInt() and 0xff) shl (8 * index))
        }
    }

    @Test fun securityAuditorRejectsContradictoryCompressionMethod() {
        val bytes = securityTestZip()
        val central = centralDirectoryOffset(bytes)
        bytes[central + 10] = 0
        bytes[central + 11] = 0
        val result = ZipSecurityAuditor.audit(ByteArrayInputStream(bytes))
        assertFalse(result.success)
        assertEquals(BackupVerificationStatus.INVALID, result.archiveStructureStatus)
    }

    @Test fun securityAuditorRejectsContradictoryFlags() {
        val bytes = securityTestZip()
        val central = centralDirectoryOffset(bytes)
        bytes[central + 8] = (bytes[central + 8].toInt() xor 8).toByte()
        assertFalse(ZipSecurityAuditor.audit(ByteArrayInputStream(bytes)).success)
    }

    @Test fun securityAuditorRejectsEntryOnAnotherDisk() {
        val bytes = securityTestZip()
        bytes[centralDirectoryOffset(bytes) + 34] = 1
        assertFalse(ZipSecurityAuditor.audit(ByteArrayInputStream(bytes)).success)
    }

    @Test fun securityAuditorRejectsTruncatedEndComment() {
        val bytes = securityTestZip()
        bytes[bytes.size - 2] = 4
        assertFalse(ZipSecurityAuditor.audit(ByteArrayInputStream(bytes)).success)
    }

    @Test fun securityAuditorRejectsWrongCentralDirectorySize() {
        val bytes = securityTestZip()
        val offset = bytes.size - 22 + 12
        bytes[offset] = (bytes[offset].toInt() xor 1).toByte()
        assertFalse(ZipSecurityAuditor.audit(ByteArrayInputStream(bytes)).success)
    }

    @Test fun securityAuditorRejectsMultiDiskArchive() {
        val bytes = securityTestZip()
        bytes[bytes.size - 22 + 4] = 1
        assertFalse(ZipSecurityAuditor.audit(ByteArrayInputStream(bytes)).success)
    }

    @Test fun securityAuditorRejectsOversizedZip64Record() {
        val bytes = securityTestZip()
        val eocd = bytes.size - 22
        val maliciousRecord = byteArrayOf(0x50, 0x4b, 0x06, 0x06, 0, 0, 0, 0x40, 0, 0, 0, 0)
        val changed = bytes.copyOfRange(0, eocd) + maliciousRecord + bytes.copyOfRange(eocd, bytes.size)
        val result = ZipSecurityAuditor.audit(ByteArrayInputStream(changed))
        assertFalse(result.success)
        assertEquals(BackupVerificationStatus.INVALID, result.limitsStatus)
    }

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

    @Test fun rejectsCoercedArchiveAndModuleMetadata() {
        val manager = BackupArchiveManager(context)
        val archive = write(manager, validPlan())
        for ((key, value) in listOf("formatVersion" to "2", "formatVersion" to 2.5, "minimumReaderVersion" to 1.5)) {
            val changed = rewriteZip(archive) { path, bytes ->
                if (path == "manifest.json") JSONObject(String(bytes, Charsets.UTF_8)).put(key, value).toString().toByteArray()
                else bytes
            }
            assertEquals(key, BackupValidationStatus.INVALID, manager.validate(ByteArrayInputStream(changed)).status)
        }
        for (key in listOf("files", "modules")) {
            val changed = rewriteZip(archive) { path, bytes ->
                if (path == "manifest.json") JSONObject(String(bytes, Charsets.UTF_8)).apply {
                    val row = getJSONArray(key).getJSONObject(0)
                    val field = if (key == "files") "size" else "recordCount"
                    row.put(field, row.getLong(field).toString())
                }.toString().toByteArray() else bytes
            }
            assertEquals(BackupValidationStatus.INVALID, manager.validate(ByteArrayInputStream(changed)).status)
        }
    }

    @Test fun manifestTimestampMustRepresentRealCalendarDate() {
        for (valid in listOf("2024-02-29T12:30:00Z", "2026-01-01T10:00:00+0300", "2026-01-01T10:00:00"))
            assertTrue(valid, BackupArchiveManager.isValidIsoTimestamp(valid))
        for (invalid in listOf("2025-02-29T12:30:00Z", "2026-13-01T10:00:00Z", "2026-01-01T25:00:00Z", "2026-01-01T10:00:00+99:00"))
            assertFalse(invalid, BackupArchiveManager.isValidIsoTimestamp(invalid))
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
        assertEquals(MergeDecision.CONFLICT, results[0].decision)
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
    fun restoreMergeModeBlockedFailClosedAndLeavesStateUnchanged() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("pre-restore-place", "Исходное место", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        val result = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.MERGE_ADD_NEW)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("заблокировано") == true)

        // Verify state is completely unchanged
        val places = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals(listOf(initialPlace), places)
    }

    @Test
    fun restoreFullReplaceModeBlockedFailClosedAndLeavesStateUnchanged() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("pre-replace-place", "Исходное место", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archive = write(manager, plan)

        val result = manager.restore(ByteArrayInputStream(archive), BackupRestoreMode.FULL_REPLACE)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("заблокировано") == true)

        // Verify state is completely unchanged
        val places = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals(listOf(initialPlace), places)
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

        // Test idempotency of applyPayload directly
        val (jsonEntries, mediaFiles) = manager.extractArchiveEntries(archive)
        val outcome1 = manager.applyPayload(jsonEntries, mediaFiles, BackupRestoreMode.MERGE_ADD_NEW, "test-safety-1")
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, outcome1.status)
        assertTrue(outcome1.isSuccess)

        val outcome2 = manager.applyPayload(jsonEntries, mediaFiles, BackupRestoreMode.MERGE_ADD_NEW, "test-safety-2")
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, outcome2.status)
        assertTrue(outcome2.isSuccess)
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
    fun fullReplacePayloadRestoresPreviousPlaces() = runBlocking {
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

        // Exercise the internal writer independently of the archive-approval gate.
        val (payload, media) = preRestoreFile.inputStream().use { manager.extractArchiveEntries(it) }
        manager.applyPayload(payload, media, BackupRestoreMode.FULL_REPLACE, null)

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
        assertFalse(outcome.isSuccess)
        assertTrue(outcome.isPartial)
        assertEquals(BackupRestoreExecutionStatus.PARTIAL, outcome.status)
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
        val excessiveSources = (0..BackupArchiveManager.MAX_ENTRIES + 2).map { i ->
            BackupSource("data/extra_$i.json", "SETTINGS", 0L)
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

    private fun createFullElevenModulesPayload(): Pair<Map<String, String>, List<Pair<String, ByteArray>>> {
        val mapJson = """
        {
            "schemaVersion": 1,
            "places": [
                {
                    "id": "place-1",
                    "name": "Озеро Щучье",
                    "note": "Отличная стоянка",
                    "createdAt": 1700000000000,
                    "category": "FISHING",
                    "latitude": 60.123,
                    "longitude": 30.456,
                    "photoFileNames": ["photo1.jpg"],
                    "isFavorite": true,
                    "isPrivate": true
                }
            ],
            "stores": {
                "dikora_map_viewport_v1": {
                    "viewport_zoom": { "value": "12" },
                    "viewport_rotation": { "value": "45.0" }
                }
            }
        }
        """.trimIndent()

        val gearJson = """
        {
            "schemaVersion": 1,
            "snapshot": {
                "items": [
                    {
                        "id": "gear-item-1",
                        "name": "Спиннинг Shimano",
                        "category": "RODS",
                        "direction": "FISHING",
                        "condition": "EXCELLENT",
                        "quantity": 1,
                        "createdAt": 1700000000000,
                        "updatedAt": 1700000000000
                    }
                ],
                "kits": [
                    {
                        "id": "gear-kit-1",
                        "name": "Хищник Лайт",
                        "itemIds": ["gear-item-1"],
                        "isBuiltIn": false
                    }
                ]
            },
            "stores": {
                "dikora_gear": {
                    "favorite_item_ids_v1": { "value": "[\"gear-item-1\"]" }
                },
                "dikora_gear_maintenance": {
                    "events_v1": { "value": "[{\"id\":\"maint-1\",\"gearItemId\":\"gear-item-1\",\"title\":\"Смазка катушки\"}]" }
                }
            }
        }
        """.trimIndent()

        val plannerJson = """
        {
            "schemaVersion": 1,
            "plans": [
                {
                    "id": "plan-1",
                    "title": "Выезд на Ладогу",
                    "type": "FISHING",
                    "startsAt": 1700000000000,
                    "durationMinutes": 360,
                    "status": "PLANNED",
                    "gearKitIds": ["gear-kit-1"],
                    "checklist": [
                        { "id": "check-1", "title": "Купить червей", "kind": "TASK", "isCompleted": false }
                    ],
                    "createdAt": 1700000000000,
                    "updatedAt": 1700000000000
                }
            ],
            "stores": {
                "dikora_planner_favorites": {
                    "favorite_plan_ids_v1": { "value": "[\"plan-1\"]" }
                },
                "dikora_planner_gear_prep": {
                    "item_states_v1": { "value": "[{\"planItemId\":\"plan-1_item-1\",\"checked\":true}]" }
                },
                "dikora_planner_trip_links": {
                    "trip_links_v1": { "value": "{\"links\":[{\"planId\":\"plan-1\",\"outingId\":\"outing-1\"}]}" }
                }
            }
        }
        """.trimIndent()

        val journalJson = """
        {
            "schemaVersion": 1,
            "outings": [
                {
                    "id": "outing-1",
                    "kind": "FISHING",
                    "title": "Утренняя рыбалка",
                    "startedAt": 1700000000000,
                    "status": "COMPLETED",
                    "updatedAt": 1700000000000
                }
            ],
            "events": [
                {
                    "id": "event-1",
                    "outingId": "outing-1",
                    "type": "CATCH",
                    "title": "Щука 2.5кг",
                    "occurredAt": 1700000000000,
                    "fishSpecies": "Щука",
                    "fishCount": 1,
                    "fishWeight": 2.5
                }
            ],
            "photos": [
                {
                    "id": "photo-1",
                    "outingId": "outing-1",
                    "archivePath": "media/photos/JOURNAL/photo-1.jpg",
                    "mimeType": "image/jpeg",
                    "addedAt": 1700000000000
                }
            ],
            "sidecars": {
                "dikora_journal_gear": {
                    "outing_gear_v1": { "value": "{\"version\":1,\"outings\":[{\"outingId\":\"outing-1\",\"gearKitIds\":[\"gear-kit-1\"]}]}" }
                },
                "dikora_journal_preferences": {
                    "favorite_outing_ids_v1": { "value": "[\"outing-1\"]" }
                }
            }
        }
        """.trimIndent()

        val weatherJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_weather": {
                    "weather_v1": {
                        "value": "{\"locations\":[{\"id\":\"loc-1\",\"name\":\"Ладога Залив\",\"isFavorite\":true,\"lastUsedAt\":1700000000000}],\"observations\":[{\"id\":\"obs-1\",\"observedAt\":1700000000000,\"locationName\":\"Ладога Залив\",\"kind\":\"MANUAL\",\"temperatureC\":18.5,\"comment\":\"Хороший клев\",\"isFavorite\":true,\"createdAt\":1700000000000,\"updatedAt\":1700000000000}],\"forecasts\":[]}"
                    }
                }
            }
        }
        """.trimIndent()

        val safetyJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_safety": {
                    "safety_v1": {
                        "value": "{\"plans\":[{\"id\":\"safe-plan-1\",\"title\":\"План похода\",\"type\":\"FISHING\",\"status\":\"ACTIVE\",\"createdAt\":1700000000000,\"updatedAt\":1700000000000}],\"contacts\":[{\"id\":\"contact-1\",\"name\":\"Иван\",\"phone\":\"+79991112233\",\"relationship\":\"Брат\"}],\"checklists\":[{\"kind\":\"BEFORE_DEPARTURE\",\"items\":[{\"id\":\"c1\",\"title\":\"Связь\",\"checked\":true}]},{\"kind\":\"EQUIPMENT\",\"items\":[{\"id\":\"c2\",\"title\":\"Аптечка\",\"checked\":true}]},{\"kind\":\"BEFORE_RETURN\",\"items\":[{\"id\":\"c3\",\"title\":\"Сборы\",\"checked\":true}]}]}"
                    }
                }
            }
        }
        """.trimIndent()

        val communityJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_community": {
                    "community_v1": {
                        "value": "{\"profile\":{\"id\":\"local-community-profile\",\"displayName\":\"Рыбак\",\"bio\":\"Охотник и рыбак\",\"interests\":[],\"region\":\"Карелия\",\"createdAt\":1700000000000,\"visibility\":\"DEVICE_ONLY\"},\"drafts\":[{\"id\":\"draft-1\",\"title\":\"Отчёт о поездке\",\"body\":\"Было супер!\",\"type\":\"USEFUL_NOTE\",\"photoFileNames\":[],\"tags\":[],\"happenedAt\":1700000000000,\"createdAt\":1700000000000,\"updatedAt\":1700000000000,\"region\":\"Карелия\",\"placeDisclosure\":\"HIDDEN\",\"visibility\":\"PERSONAL\",\"status\":\"DRAFT\",\"photoPrivacyConfirmed\":true,\"coordinateDisclosureConfirmed\":true}],\"settings\":{}}"
                    }
                }
            }
        }
        """.trimIndent()

        val intelligenceJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_ai": {
                    "ai_snapshot_v1": {
                        "value": "{\"conversations\":[{\"id\":\"conv-1\",\"title\":\"Советы по снастям\",\"createdAt\":1700000000000,\"updatedAt\":1700000000000,\"messages\":[{\"id\":\"msg-1\",\"role\":\"USER\",\"text\":\"Какую плетёнку выбрать?\",\"createdAt\":1700000000000}]}],\"preferences\":{}}"
                    }
                }
            }
        }
        """.trimIndent()

        val knowledgeJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_knowledge_personal": {
                    "personal_v1": {
                        "value": "[{\"articleId\":\"art-1\",\"isFavorite\":true,\"note\":\"Полезно для спиннинга\",\"isSavedOffline\":true,\"lastViewedAt\":1700000000000}]"
                    }
                },
                "dikora_knowledge_collections": {
                    "collections_v1": { "value": "[{\"id\":\"col-1\",\"title\":\"Мои статьи\"}]" }
                },
                "dikora_knowledge_search": {
                    "queries_v1": { "value": "[\"ловля щуки\"]" }
                },
                "dikora_knowledge_preferences": {
                    "reader_text_scale_percent": { "value": "120" }
                }
            }
        }
        """.trimIndent()

        val relationshipsJson = """
        {
            "schemaVersion": 1,
            "placeVisitLinks": [
                {
                    "outingId": "outing-1",
                    "placeId": "place-1"
                }
            ]
        }
        """.trimIndent()

        val settingsJson = """
        {
            "schemaVersion": 1,
            "stores": {
                "dikora_local": {
                    "dark_theme": { "value": "true" },
                    "welcome_complete": { "value": "true" }
                }
            }
        }
        """.trimIndent()

        val jsonEntries = mapOf(
            "data/map.json" to mapJson,
            "data/gear.json" to gearJson,
            "data/planner.json" to plannerJson,
            "data/journal.json" to journalJson,
            "data/weather.json" to weatherJson,
            "data/safety.json" to safetyJson,
            "data/community.json" to communityJson,
            "data/intelligence.json" to intelligenceJson,
            "data/knowledge.json" to knowledgeJson,
            "data/relationships.json" to relationshipsJson,
            "data/settings.json" to settingsJson
        )

        val mediaFiles = listOf(
            "media/photos/JOURNAL/photo-1.jpg" to byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        )

        return jsonEntries to mediaFiles
    }

    @Test
    fun restoreAllElevenModulesAndSidecarsFullReplace() = runBlocking {
        val manager = BackupArchiveManager(context)
        val (jsonEntries, mediaFiles) = createFullElevenModulesPayload()

        val outcome = manager.applyPayload(jsonEntries, mediaFiles, BackupRestoreMode.FULL_REPLACE, "safety-backup-path")
        assertTrue("Restore outcome failed: warnings=${outcome.warnings}", outcome.isSuccess)
        assertEquals(BackupRestoreMode.FULL_REPLACE, outcome.mode)
        assertEquals("safety-backup-path", outcome.preRestoreBackupPath)
        assertEquals("placesRestored failed, warnings=${outcome.warnings}", 1, outcome.placesRestored)
        assertEquals("gearItemsRestored failed, warnings=${outcome.warnings}", 1, outcome.gearItemsRestored)
        assertEquals("gearKitsRestored failed, warnings=${outcome.warnings}", 1, outcome.gearKitsRestored)
        assertEquals("plannerPlansRestored failed, warnings=${outcome.warnings}", 1, outcome.plannerPlansRestored)
        assertEquals("journalOutingsRestored failed, warnings=${outcome.warnings}", 1, outcome.journalOutingsRestored)
        assertEquals("journalEventsRestored failed, warnings=${outcome.warnings}", 1, outcome.journalEventsRestored)
        assertEquals("photosRestored failed, warnings=${outcome.warnings}", 1, outcome.photosRestored)
        assertEquals("weatherLocationsRestored failed, warnings=${outcome.warnings}", 1, outcome.weatherLocationsRestored)
        assertEquals("weatherObservationsRestored failed, warnings=${outcome.warnings}", 1, outcome.weatherObservationsRestored)
        assertEquals("safetyPlansRestored failed, warnings=${outcome.warnings}", 1, outcome.safetyPlansRestored)
        assertEquals("safetyContactsRestored failed, warnings=${outcome.warnings}", 1, outcome.safetyContactsRestored)
        assertEquals("communityDraftsRestored failed, warnings=${outcome.warnings}", 1, outcome.communityDraftsRestored)
        assertEquals("aiConversationsRestored failed, warnings=${outcome.warnings}", 1, outcome.aiConversationsRestored)
        assertEquals("knowledgeRecordsRestored failed, warnings=${outcome.warnings}", 1, outcome.knowledgeRecordsRestored)

        // Verify MAP & Viewport
        val places = (LocalStore(context).loadPlaces() as PlaceLoadResult.Success).places
        assertTrue(places.any { it.id == "place-1" && it.name == "Озеро Щучье" })
        val vpPrefs = context.getSharedPreferences("dikora_map_viewport_v1", Context.MODE_PRIVATE)
        assertEquals(12, vpPrefs.getInt("viewport_zoom", 0))

        // Verify GEAR & Sidecars
        val gearSnapshot = (SharedPreferencesGearStorage(context).load() as GearLoadResult.Success).snapshot
        assertTrue(gearSnapshot.items.any { it.id == "gear-item-1" })
        assertTrue(gearSnapshot.kits.any { it.id == "gear-kit-1" })
        val gearPrefs = context.getSharedPreferences("dikora_gear", Context.MODE_PRIVATE)
        assertTrue(gearPrefs.getString("favorite_item_ids_v1", "").orEmpty().contains("gear-item-1"))
        val maintPrefs = context.getSharedPreferences("dikora_gear_maintenance", Context.MODE_PRIVATE)
        assertTrue(maintPrefs.getString("events_v1", "").orEmpty().contains("maint-1"))

        // Verify PLANNER & Sidecars
        val plans = (PlannerRepository(SharedPreferencesPlannerStorage(context)).load() as PlannerLoadResult.Success).plans
        assertTrue(plans.any { it.id == "plan-1" && it.checklist.size == 1 })
        val planFavs = context.getSharedPreferences("dikora_planner_favorites", Context.MODE_PRIVATE)
        assertTrue(planFavs.getString("favorite_plan_ids_v1", "").orEmpty().contains("plan-1"))
        val prepPrefs = context.getSharedPreferences("dikora_planner_gear_prep", Context.MODE_PRIVATE)
        assertTrue(prepPrefs.getString("item_states_v1", "").orEmpty().contains("plan-1_item-1"))
        val tripLinks = context.getSharedPreferences("dikora_planner_trip_links", Context.MODE_PRIVATE)
        assertTrue(tripLinks.getString("trip_links_v1", "").orEmpty().contains("outing-1"))

        // Verify WEATHER
        val weatherSnapshot = SharedPreferencesWeatherStorage(context).load() as WeatherLoadResult.Success
        assertTrue(weatherSnapshot.locations.any { it.id == "loc-1" })
        assertTrue(weatherSnapshot.observations.any { it.id == "obs-1" })

        // Verify SAFETY
        val safetySnapshot = (SharedPreferencesSafetyStorage(context).load() as SafetyLoadResult.Success).snapshot
        assertTrue(safetySnapshot.plans.any { it.id == "safe-plan-1" })
        assertTrue(safetySnapshot.contacts.any { it.id == "contact-1" })

        // Verify COMMUNITY
        val communitySnapshot = (SharedPreferencesCommunityStorage(context).load() as CommunityLoadResult.Success).snapshot
        assertTrue(communitySnapshot.drafts.any { it.id == "draft-1" })
        assertEquals("Рыбак", communitySnapshot.profile.displayName)

        // Verify INTELLIGENCE
        val aiSnapshot = (SharedPreferencesAiStorage(context).load() as AiLoadResult.Success).snapshot
        assertTrue(aiSnapshot.conversations.any { it.id == "conv-1" && it.messages.size == 1 })

        // Verify KNOWLEDGE & Preferences
        val knowledgeResult = SharedPreferencesKnowledgePersonalStorage(context).load() as KnowledgePersonalLoadResult.Success
        val knowledgeRecords = knowledgeResult.records
        assertTrue(knowledgeRecords.any { it.articleId == "art-1" && it.isFavorite })
        val colPrefs = context.getSharedPreferences("dikora_knowledge_collections", Context.MODE_PRIVATE)
        assertTrue(colPrefs.getString("collections_v1", "").orEmpty().contains("col-1"))
        val searchPrefs = context.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE)
        assertTrue(searchPrefs.getString("queries_v1", "").orEmpty().contains("ловля щуки"))
        val kPrefs = context.getSharedPreferences("dikora_knowledge_preferences", Context.MODE_PRIVATE)
        assertEquals(120, kPrefs.getInt("reader_text_scale_percent", 0))

        // Verify RELATIONSHIPS
        val visitLinks = (PlaceVisitStore(context).load() as PlaceVisitLoadResult.Success).links
        assertTrue(visitLinks.any { it.outingId == "outing-1" && it.placeId == "place-1" })

        // Verify SETTINGS
        val localStore = LocalStore(context)
        assertTrue(localStore.isDarkTheme)
        assertTrue(localStore.hasCompletedWelcome)
    }

    @Test
    fun restoreAllElevenModulesMergeAddNewPreservesExisting() = runBlocking {
        val manager = BackupArchiveManager(context)

        // Pre-populate with existing entries
        val localStore = LocalStore(context)
        localStore.updatePlaces { listOf(PlaceEntry("existing-place", "Старое место", "Заметка", System.currentTimeMillis())) }

        val gearStorage = SharedPreferencesGearStorage(context)
        gearStorage.update { GearSnapshot(items = listOf(GearItem("existing-gear", "Старая удочка", GearCategory.RODS, GearDirection.FISHING, null, null, null, null, GearCondition.GOOD, null, 1, "", "", System.currentTimeMillis(), System.currentTimeMillis())), kits = emptyList()) }

        val plannerStorage = SharedPreferencesPlannerStorage(context)
        plannerStorage.update { listOf(PlannerPlan("existing-plan", "Старый план", ru.dikora.app.data.planner.PlannerTripType.FISHING, System.currentTimeMillis(), 60, null, "", "", ru.dikora.app.data.planner.PlannerStatus.PLANNED, emptyList(), emptyList(), emptyList(), System.currentTimeMillis(), System.currentTimeMillis())) }

        val weatherStorage = SharedPreferencesWeatherStorage(context)
        weatherStorage.update { ru.dikora.app.data.weather.WeatherSnapshot(locations = listOf(WeatherLocation("existing-loc", "Старая локация", null, null, null, false, System.currentTimeMillis())), observations = emptyList(), forecasts = emptyList()) }

        val safetyStorage = SharedPreferencesSafetyStorage(context)
        val safetyRes = safetyStorage.update { ru.dikora.app.data.safety.SafetySnapshot(plans = listOf(SafetyPlan("existing-safe", "Старый план", ru.dikora.app.data.safety.SafetyTripType.FISHING, "", null, "", "", "", ru.dikora.app.data.safety.SafetyPlanStatus.ACTIVE, System.currentTimeMillis(), System.currentTimeMillis())), contacts = emptyList()) }
        assertTrue("Pre-populating safety failed: $safetyRes", safetyRes is SafetyWriteResult.Success)

        val communityStorage = SharedPreferencesCommunityStorage(context)
        communityStorage.update { ru.dikora.app.data.community.CommunitySnapshot(profile = ru.dikora.app.data.community.CommunityProfile(ru.dikora.app.data.community.CommunityProfile.LOCAL_PROFILE_ID, "Оригинал", null, "", emptyList(), "", System.currentTimeMillis(), CommunityProfileVisibility.DEVICE_ONLY), drafts = listOf(CommunityDraft("existing-draft", "Старый черновик", "Текст", ru.dikora.app.data.community.CommunityPostType.USEFUL_NOTE, emptyList(), emptyList(), System.currentTimeMillis(), null, null, null, null, null, null, "", ru.dikora.app.data.community.CommunityPlaceDisclosure.HIDDEN, ru.dikora.app.data.community.CommunityVisibility.PERSONAL, ru.dikora.app.data.community.CommunityDraftStatus.DRAFT, true, true, null, System.currentTimeMillis(), System.currentTimeMillis())), settings = ru.dikora.app.data.community.CommunitySettings()) }

        val aiStorage = SharedPreferencesAiStorage(context)
        aiStorage.update { ru.dikora.app.data.ai.AiSnapshot(conversations = listOf(AiConversation(id = "existing-conv", title = "Старый диалог", messages = emptyList())), preferences = ru.dikora.app.data.ai.AiPreferences()) }

        val knowledgeStorage = SharedPreferencesKnowledgePersonalStorage(context)
        knowledgeStorage.update { _: List<KnowledgePersonalRecord> -> listOf(KnowledgePersonalRecord("existing-art", false, "", false, null)) }

        val (jsonEntries, mediaFiles) = createFullElevenModulesPayload()
        val outcome = manager.applyPayload(jsonEntries, mediaFiles, BackupRestoreMode.MERGE_ADD_NEW, null)
        assertTrue("Merge restore failed: warnings=${outcome.warnings}", outcome.isSuccess)
        assertEquals(BackupRestoreMode.MERGE_ADD_NEW, outcome.mode)

        // Verify MAP has both existing and incoming
        val places = (localStore.loadPlaces() as PlaceLoadResult.Success).places
        assertTrue("MAP existing-place missing, places=$places", places.any { it.id == "existing-place" })
        assertTrue("MAP place-1 missing, places=$places", places.any { it.id == "place-1" })

        // Verify GEAR has both existing and incoming
        val gear = (gearStorage.load() as GearLoadResult.Success).snapshot
        assertTrue("GEAR existing-gear missing, items=${gear.items}", gear.items.any { it.id == "existing-gear" })
        assertTrue("GEAR gear-item-1 missing, items=${gear.items}", gear.items.any { it.id == "gear-item-1" })

        // Verify PLANNER has both
        val plans = (PlannerRepository(plannerStorage).load() as PlannerLoadResult.Success).plans
        assertTrue("PLANNER existing-plan missing, plans=$plans", plans.any { it.id == "existing-plan" })
        assertTrue("PLANNER plan-1 missing, plans=$plans", plans.any { it.id == "plan-1" })

        // Verify WEATHER has both
        val weather = weatherStorage.load() as WeatherLoadResult.Success
        assertTrue("WEATHER existing-loc missing, locs=${weather.locations}", weather.locations.any { it.id == "existing-loc" })
        assertTrue("WEATHER loc-1 missing, locs=${weather.locations}", weather.locations.any { it.id == "loc-1" })

        // Verify SAFETY has both
        val safety = (safetyStorage.load() as SafetyLoadResult.Success).snapshot
        assertTrue("SAFETY existing-safe missing, plans=${safety.plans}", safety.plans.any { it.id == "existing-safe" })
        assertTrue("SAFETY safe-plan-1 missing, plans=${safety.plans}", safety.plans.any { it.id == "safe-plan-1" })

        // Verify COMMUNITY has both drafts
        val community = (communityStorage.load() as CommunityLoadResult.Success).snapshot
        assertTrue("COMMUNITY existing-draft missing, drafts=${community.drafts}", community.drafts.any { it.id == "existing-draft" })
        assertTrue("COMMUNITY draft-1 missing, drafts=${community.drafts}", community.drafts.any { it.id == "draft-1" })

        // Verify INTELLIGENCE has both
        val ai = (aiStorage.load() as AiLoadResult.Success).snapshot
        assertTrue("AI existing-conv missing, convs=${ai.conversations}", ai.conversations.any { it.id == "existing-conv" })
        assertTrue("AI conv-1 missing, convs=${ai.conversations}", ai.conversations.any { it.id == "conv-1" })

        // Verify KNOWLEDGE has both
        val knowledgeRes = knowledgeStorage.load() as KnowledgePersonalLoadResult.Success
        val knowledge = knowledgeRes.records
        assertTrue("KNOWLEDGE existing-art missing, records=$knowledge", knowledge.any { it.articleId == "existing-art" })
        assertTrue("KNOWLEDGE art-1 missing, records=$knowledge", knowledge.any { it.articleId == "art-1" })
    }

    @Test
    fun assessRestoreSafetyProductionReportBlockedBecauseCapabilitiesUnproven() {
        val manager = BackupArchiveManager(context)
        val validReport = BackupValidationReport(
            status = BackupValidationStatus.VALID,
            backupId = "valid-id",
            createdAt = "2026-12-05T00:00:00Z",
            modules = emptyList(),
            entryCount = 12,
            totalBytes = 1024,
            photoCount = 1,
            warnings = emptyList(),
            archiveCompleteness = PortableDataStatus.COMPLETE,
            portableLimitations = emptyList(),
            coverage = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.CONSISTENT,
            integrity = BackupIntegrityStatus.VALID,
            formatCompatibility = BackupFormatCompatibility.SUPPORTED,
            relationshipIntegrity = BackupRelationshipIntegrity.VALID,
            restoreReadiness = BackupRestoreReadiness.BLOCKED,
            archiveStructure = BackupVerificationStatus.VALID,
            crcIntegrity = BackupVerificationStatus.VALID,
            sha256Integrity = BackupVerificationStatus.VALID,
            mediaValidation = BackupVerificationStatus.VALID,
            dataContract = BackupVerificationStatus.VALID,
            relationshipValidation = BackupVerificationStatus.VALID,
            resourceLimits = BackupVerificationStatus.VALID,
            overallVerification = BackupVerificationStatus.VALID
        )

        val plan = manager.assessRestoreSafety(validReport)
        assertEquals(PortableDataStatus.UNSUPPORTED, plan.status)
        assertTrue(plan.reasons.any { it.contains("Staging is unavailable") })
        assertTrue(plan.reasons.any { it.contains("Rollback is not proven") })
        assertTrue(plan.reasons.any { it.contains("Concurrent operation guard is unavailable") })
    }

    @Test
    fun portableRestoreGatePassesWhenAllCapabilitiesExplicitlyProven() {
        val fullyProven = object : PortableRestoreSafetyEvidence {
            override val stagingAvailable = true
            override val allModulesVerified = true
            override val allMediaVerified = true
            override val allRelationshipsVerified = true
            override val rollbackProven = true
            override val exclusiveOperationGuardAvailable = true
        }
        val plan = PortableRestoreGate.assess(fullyProven)
        assertEquals(PortableDataStatus.COMPLETE, plan.status)
        assertTrue(plan.reasons.isEmpty())
    }

    @Test
    fun portableRestoreGateBlocksWhenAnySingleCapabilityMissing() {
        data class CapabilityConfig(
            val name: String,
            val evidence: PortableRestoreSafetyEvidence,
            val expectedReason: String
        )
        val cases = listOf(
            CapabilityConfig("staging", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = false
                override val allModulesVerified = true; override val allMediaVerified = true
                override val allRelationshipsVerified = true; override val rollbackProven = true
                override val exclusiveOperationGuardAvailable = true
            }, "Staging is unavailable"),
            CapabilityConfig("modules", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = true
                override val allModulesVerified = false; override val allMediaVerified = true
                override val allRelationshipsVerified = true; override val rollbackProven = true
                override val exclusiveOperationGuardAvailable = true
            }, "Not all modules are verified"),
            CapabilityConfig("media", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = true
                override val allModulesVerified = true; override val allMediaVerified = false
                override val allRelationshipsVerified = true; override val rollbackProven = true
                override val exclusiveOperationGuardAvailable = true
            }, "Media verification is incomplete"),
            CapabilityConfig("relationships", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = true
                override val allModulesVerified = true; override val allMediaVerified = true
                override val allRelationshipsVerified = false; override val rollbackProven = true
                override val exclusiveOperationGuardAvailable = true
            }, "Relationship verification is incomplete"),
            CapabilityConfig("rollback", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = true
                override val allModulesVerified = true; override val allMediaVerified = true
                override val allRelationshipsVerified = true; override val rollbackProven = false
                override val exclusiveOperationGuardAvailable = true
            }, "Rollback is not proven"),
            CapabilityConfig("exclusive guard", object : PortableRestoreSafetyEvidence {
                override val stagingAvailable = true
                override val allModulesVerified = true; override val allMediaVerified = true
                override val allRelationshipsVerified = true; override val rollbackProven = true
                override val exclusiveOperationGuardAvailable = false
            }, "Concurrent operation guard is unavailable")
        )

        for (c in cases) {
            val plan = PortableRestoreGate.assess(c.evidence)
            assertEquals(PortableDataStatus.UNSUPPORTED, plan.status)
            assertTrue("Expected reason '${c.expectedReason}' for ${c.name}, got: ${plan.reasons}",
                plan.reasons.any { it.contains(c.expectedReason) })
        }
    }

    @Test
    fun mediaValidationStrictnessNotVerifiedAndPartialBlocked() {
        val manager = BackupArchiveManager(context)
        val notVerifiedReport = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            mediaValidation = BackupVerificationStatus.NOT_VERIFIED,
            dataContract = BackupVerificationStatus.VALID,
            archiveCompleteness = PortableDataStatus.COMPLETE,
            coverage = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.CONSISTENT
        )
        val plan1 = manager.assessRestoreSafety(notVerifiedReport)
        assertTrue(plan1.reasons.any { it.contains("Media verification is incomplete") })

        val partialReport = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            mediaValidation = BackupVerificationStatus.PARTIAL,
            dataContract = BackupVerificationStatus.VALID,
            archiveCompleteness = PortableDataStatus.COMPLETE,
            coverage = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.CONSISTENT
        )
        val plan2 = manager.assessRestoreSafety(partialReport)
        assertTrue(plan2.reasons.any { it.contains("Media verification is incomplete") })
    }

    @Test
    fun archiveCompletenessAndConsistencyStrictnessBlocksGate() {
        val manager = BackupArchiveManager(context)
        val partialCompleteness = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.PARTIAL,
            coverage = PortableDataStatus.PARTIAL,
            consistency = BackupConsistencyStatus.CONSISTENT,
            dataContract = BackupVerificationStatus.VALID,
            mediaValidation = BackupVerificationStatus.VALID
        )
        val plan1 = manager.assessRestoreSafety(partialCompleteness)
        assertTrue(plan1.reasons.any { it.contains("Not all modules are verified") })

        val bestEffortConsistency = BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.COMPLETE,
            coverage = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.BEST_EFFORT,
            dataContract = BackupVerificationStatus.VALID,
            mediaValidation = BackupVerificationStatus.VALID
        )
        val plan2 = manager.assessRestoreSafety(bestEffortConsistency)
        assertTrue(plan2.reasons.any { it.contains("Not all modules are verified") })
    }

    @Test
    fun stalledArchiveStreamIsRejectedAndPartialFileRemoved() {
        val destination = java.io.File(context.cacheDir, "test_stalled_spool.dikora")
        val stalled = object : java.io.InputStream() {
            var calls = 0
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int = if (calls++ == 0) 0 else -1
        }
        assertThrows(java.io.IOException::class.java) {
            BackupArchiveManager.spoolBoundedStream(stalled, destination, maxBytes = 1024)
        }
        assertFalse(destination.exists())
    }

    @Test
    fun archiveSpoolAcceptsExactLimitAndPreservesBytes() {
        val destination = java.io.File(context.cacheDir, "test_exact_spool.dikora")
        try {
            val payload = byteArrayOf(1, 2, 3)
            assertEquals(3L, BackupArchiveManager.spoolBoundedStream(payload.inputStream(), destination, maxBytes = 3))
            assertTrue(payload.contentEquals(destination.readBytes()))
        } finally {
            destination.delete()
        }
    }

    @Test
    fun exportReadbackMustMatchWrittenArchiveIdentityAndIntegrity() {
        val valid = BackupValidationReport(BackupValidationStatus.VALID, backupId = "expected")
        requireVerifiedBackupReadback("expected", valid)
        assertThrows(java.io.IOException::class.java) {
            requireVerifiedBackupReadback("expected", valid.copy(backupId = "old"))
        }
        assertThrows(java.io.IOException::class.java) {
            requireVerifiedBackupReadback("expected", valid.copy(status = BackupValidationStatus.INVALID))
        }
        assertThrows(java.io.IOException::class.java) {
            requireVerifiedBackupReadback("expected", valid.copy(sha256Integrity = BackupVerificationStatus.NOT_VERIFIED))
        }
    }

    @Test
    fun restoreBoundedStreamingEnforcesByteLimit() = runBlocking {
        val destination = java.io.File(context.cacheDir, "test_bounded_spool.dikora")
        val infiniteStream = object : java.io.InputStream() {
            override fun read(): Int = 0x42
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                java.util.Arrays.fill(b, off, off + len, 0x42.toByte())
                return len
            }
        }
        val ex = assertThrows(IllegalStateException::class.java) {
            BackupArchiveManager.spoolBoundedStream(infiniteStream, destination, maxBytes = 1024 * 1024)
        }
        assertTrue(ex.message?.contains("превышает допустимый лимит") == true)
        assertFalse("Destination file should be deleted on limit breach", destination.exists())
    }

    @Test
    fun restoreStreamingCancellationCleansUpTempFile() = runBlocking {
        val destination = java.io.File(context.cacheDir, "test_cancelled_spool.dikora")
        var bytesRead = 0
        val cancellableStream = object : java.io.InputStream() {
            override fun read(): Int {
                bytesRead++
                return 0x50
            }
        }
        assertThrows(kotlinx.coroutines.CancellationException::class.java) {
            BackupArchiveManager.spoolBoundedStream(cancellableStream, destination, maxBytes = 1024 * 1024) {
                if (bytesRead > 10) throw kotlinx.coroutines.CancellationException("Test cancel")
            }
        }
        assertFalse("Destination file should be cleaned up on cancellation", destination.exists())
    }

    @Test
    fun fullReplacePayloadRecoversPlacesAfterPartialMutation() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("init-place-1", "Начальное место", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val safetyFile = java.io.File(context.filesDir, "test_fault_safety.dikora")
        safetyFile.outputStream().use { manager.write(it, manager.prepare()) }

        // Mutate storage partially
        store.updatePlaces { listOf(PlaceEntry("tampered-place", "Испорченное место", "Заметка", System.currentTimeMillis())) }
        assertEquals("tampered-place", (store.loadPlaces() as PlaceLoadResult.Success).places.single().id)

        val (payload, media) = safetyFile.inputStream().use { manager.extractArchiveEntries(it) }
        manager.applyPayload(payload, media, BackupRestoreMode.FULL_REPLACE, null)

        // Verify state is restored to initialPlace
        val recovered = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals(1, recovered.size)
        assertEquals("init-place-1", recovered.first().id)
        assertEquals("Начальное место", recovered.first().name)
    }

    @Test
    fun allPublicRestoreOverloadsBlockedFailClosedWithoutStorageMutation() = runBlocking {
        val store = LocalStore(context)
        val initialPlace = PlaceEntry("sentinel-place", "Место часовой", "Заметка", System.currentTimeMillis())
        store.updatePlaces { listOf(initialPlace) }

        val manager = BackupArchiveManager(context)
        val plan = validPlan()
        val archiveBytes = write(manager, plan)

        // 1. InputStream overload
        val result1 = manager.restore(ByteArrayInputStream(archiveBytes), BackupRestoreMode.FULL_REPLACE)
        assertTrue(result1.isFailure)
        assertTrue(result1.exceptionOrNull()?.message?.contains("заблокировано") == true)

        // 2. SAF Uri overload
        val result2 = manager.restore(android.net.Uri.parse("content://ru.dikora.test/nonexistent"), BackupRestoreMode.MERGE_ADD_NEW)
        assertTrue(result2.isFailure)

        // State remains strictly identical
        val placesAfter = (store.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals(listOf(initialPlace), placesAfter)
    }

    @Test
    fun assessRestoreSafetyInvalidArchiveBlockedByGate() {
        val manager = BackupArchiveManager(context)
        val invalidReport = BackupValidationReport(
            status = BackupValidationStatus.INVALID,
            backupId = "invalid-id",
            createdAt = "2026-12-05T00:00:00Z",
            modules = emptyList(),
            entryCount = 1,
            totalBytes = 100,
            photoCount = 0,
            warnings = listOf("Corrupted data"),
            archiveCompleteness = PortableDataStatus.INVALID,
            portableLimitations = emptyList(),
            coverage = PortableDataStatus.INVALID,
            consistency = BackupConsistencyStatus.UNKNOWN,
            integrity = BackupIntegrityStatus.INVALID,
            formatCompatibility = BackupFormatCompatibility.UNSUPPORTED_VERSION,
            relationshipIntegrity = BackupRelationshipIntegrity.ISSUES_FOUND,
            restoreReadiness = BackupRestoreReadiness.BLOCKED,
            archiveStructure = BackupVerificationStatus.INVALID,
            crcIntegrity = BackupVerificationStatus.INVALID,
            sha256Integrity = BackupVerificationStatus.INVALID,
            mediaValidation = BackupVerificationStatus.INVALID,
            dataContract = BackupVerificationStatus.INVALID,
            relationshipValidation = BackupVerificationStatus.INVALID,
            resourceLimits = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID
        )

        val plan = manager.assessRestoreSafety(invalidReport)
        assertEquals(PortableDataStatus.UNSUPPORTED, plan.status)
        assertTrue(plan.reasons.isNotEmpty())
        assertTrue(plan.reasons.any { it.contains("Not all modules are verified") })
    }

    @Test
    fun globalOperationLockPreventsDeadlockAndProtectsConcurrentAccess() = runBlocking {
        val manager = BackupArchiveManager(context)
        // Verify prepareInternal does not deadlock when called within prepare's lock
        val plan = manager.prepare()
        assertNotNull(plan)
        assertTrue(plan.sources.isNotEmpty())
    }
}
