package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Logical record supplied to a future merge planner; IDs are compared within their module. */
data class MergeRecord(val module: String, val stableId: String, val json: String)

enum class MergeDecision { ADD, ALREADY_EXISTS, CONFLICT, SKIPPED }

data class MergeItemResult(
    val module: String,
    val stableId: String,
    val decision: MergeDecision,
    val detail: String
)

/**
 * Pure, non-mutating conflict planner. It never writes stores or resolves conflicts by date/name.
 * It is intentionally not a restore/merge engine; missing tombstones block destructive semantics.
 */
object BackupMergePolicy {
    fun plan(existing: List<MergeRecord>, incoming: List<MergeRecord>): List<MergeItemResult> {
        val existingByKey = existing.groupBy { it.module to it.stableId }
        val incomingByKey = incoming.groupingBy { it.module to it.stableId }.eachCount()
        return incoming.map { candidate ->
            val key = candidate.module to candidate.stableId
            val candidateHash = safeCanonicalHash(candidate.json)
            when {
                candidate.module.isBlank() || candidate.stableId.isBlank() -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.SKIPPED, "Module and stable ID are required."
                )
                (incomingByKey[key] ?: 0) > 1 -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.CONFLICT, "Archive contains duplicate stable IDs; no record is selected."
                )
                candidateHash == null -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.SKIPPED, "Archive payload is not a valid JSON object."
                )
                existingByKey[key].isNullOrEmpty() -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.ADD, "ID is not present locally; candidate only, no write performed."
                )
                existingByKey.getValue(key).size > 1 -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.CONFLICT, "Local store contains ambiguous duplicate IDs; no write performed."
                )
                safeCanonicalHash(existingByKey.getValue(key).single().json) == candidateHash -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.ALREADY_EXISTS, "Stable ID and canonical payload match."
                )
                else -> MergeItemResult(
                    candidate.module, candidate.stableId, MergeDecision.CONFLICT, "Same stable ID has different content; current local record wins until explicit resolution."
                )
            }
        }
    }

    private fun safeCanonicalHash(value: String): String? = try {
        canonicalHash(value)
    } catch (_: Exception) {
        null
    } catch (_: StackOverflowError) {
        // Deeply nested untrusted JSON cannot authorize a merge.
        null
    }

    private fun canonicalHash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(canonical(JSONObject(value)).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(prefix = "{", postfix = "}") { key ->
            JSONObject.quote(key) + ":" + canonical(value.get(key))
        }
        is JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") { canonical(value.get(it)) }
        JSONObject.NULL -> "null"
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> error("Unsupported JSON value in merge payload.")
    }
}

/** Preliminary-only portable merge outcomes; this API has no persistence dependency. */
enum class PortableMergeDecision { ADD, ALREADY_PRESENT, CONFLICT, SKIPPED }
enum class PortableMediaMergeDecision { ADD, REUSE_IDENTICAL, DUPLICATE_CONTENT, MEDIA_ID_CONFLICT, SKIPPED }

data class PortableMergeRecordResult(
    val key: PortableEntityKey,
    val decision: PortableMergeDecision,
    val detail: String
)

data class PortableMergeMediaResult(
    val mediaId: String,
    val decision: PortableMediaMergeDecision,
    val matchingLocalMediaIds: List<String>,
    val detail: String
)

data class PortableMergeRelationshipResult(
    val relationshipId: String,
    val conflict: Boolean,
    val detail: String
)

data class PortableMergeAnalysis(
    val records: List<PortableMergeRecordResult>,
    val media: List<PortableMergeMediaResult>,
    val relationships: List<PortableMergeRelationshipResult>,
    val warnings: List<String>,
    val mutationApplied: Boolean = false
)

/** Stable-ID and content-based comparison only. Local filenames are never part of equality. */
object PortableMergeAnalyzer {
    fun analyze(local: PortableDataSnapshot, incoming: PortableDataSnapshot): PortableMergeAnalysis {
        val localByKey = local.records.groupBy { it.key }
        val incomingByKey = incoming.records.groupBy { it.key }
        val recordResults = incoming.records.sortedWith(compareBy({ it.module }, { it.entityType }, { it.stableId })).map { candidate ->
            when {
                incoming.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED) -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.SKIPPED, "Incoming contract is ${incoming.status}; no record is considered for merge."
                )
                local.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED) -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.SKIPPED, "Local snapshot is ${local.status}; absence or equality cannot be trusted."
                )
                (incomingByKey[candidate.key]?.size ?: 0) > 1 -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.CONFLICT, "Incoming contract contains duplicate stable record identities."
                )
                (localByKey[candidate.key]?.size ?: 0) > 1 -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.CONFLICT, "Local snapshot contains duplicate stable record identities."
                )
                localByKey[candidate.key].isNullOrEmpty() -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.ADD, "Stable ID is absent locally; proposal only, no write performed."
                )
                sameRecord(localByKey.getValue(candidate.key).single(), candidate) -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.ALREADY_PRESENT, "Stable identity and portable payload/references/media IDs match."
                )
                else -> PortableMergeRecordResult(
                    candidate.key, PortableMergeDecision.CONFLICT, "Same stable identity has different portable data; local record is not changed."
                )
            }
        }
        val incomingMediaCounts = incoming.media.groupingBy { it.mediaId }.eachCount()
        val localByMediaId = local.media.groupBy { it.mediaId }
        val localByHash = local.media.filter(::isVerifiedMedia).groupBy { it.sha256.lowercase() }
        val mediaResults = incoming.media.sortedWith(compareBy({ it.mediaId }, { it.sha256.lowercase() }, { it.archivePath })).map { candidate ->
            val sameId = localByMediaId[candidate.mediaId].orEmpty()
            val sameContent = localByHash[candidate.sha256.lowercase()].orEmpty().filter {
                it.byteSize == candidate.byteSize && localByMediaId[it.mediaId]?.size == 1
            }
            when {
                incoming.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED) || local.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED) -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.SKIPPED, emptyList(), "A local or incoming snapshot is invalid/unsupported; media matching is not trusted."
                )
                (incomingMediaCounts[candidate.mediaId] ?: 0) > 1 || sameId.size > 1 -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.MEDIA_ID_CONFLICT, emptyList(), "Duplicate media identity; no file is selected."
                )
                !isVerifiedMedia(candidate) -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.SKIPPED, emptyList(), "Incoming media lacks verified digest or valid size."
                )
                sameId.any { !isVerifiedMedia(it) || it.byteSize != candidate.byteSize || !it.sha256.equals(candidate.sha256, ignoreCase = true) } -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.MEDIA_ID_CONFLICT, sameId.map { it.mediaId }.distinct().sorted(),
                    "Stable media ID exists locally with different bytes; no replacement is proposed."
                )
                sameId.isNotEmpty() -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.REUSE_IDENTICAL, sameId.map { it.mediaId }.distinct().sorted(),
                    "Same media ID and SHA-256 exist locally; local file can be reused in a future non-destructive apply."
                )
                sameContent.isNotEmpty() -> PortableMergeMediaResult(
                    candidate.mediaId, PortableMediaMergeDecision.DUPLICATE_CONTENT, sameContent.map { it.mediaId }.distinct().sorted(),
                    "Identical content exists under another media ID/path; report duplicate, do not rename or delete files."
                )
                else -> PortableMergeMediaResult(candidate.mediaId, PortableMediaMergeDecision.ADD, emptyList(), "No content-identical local media found; proposal only.")
            }
        }
        val localRelationsById = local.relationships.groupBy { it.relationshipId }
        val incomingRelationCounts = incoming.relationships.groupingBy { it.relationshipId }.eachCount()
        val localByRelation = local.relationships.groupBy(::relationKey)
        val incomingByRelation = incoming.relationships.groupBy(::relationKey)
        val conflictingRelationKeys = (localByRelation.keys + incomingByRelation.keys).filterTo(hashSetOf()) { key ->
            val edges = localByRelation[key].orEmpty() + incomingByRelation[key].orEmpty()
            edges.any { it.exclusive } && edges.map(::targetKey).distinct().size > 1
        }
        val relationshipResults = incoming.relationships.sortedWith(compareBy({ it.relationshipId }, { it.sourceModule }, { it.sourceEntityType }, { it.sourceStableId }, { it.relationshipType }, { it.targetModule }, { it.targetEntityType }, { it.targetStableId }, { it.status.name })).map { candidate ->
            val sameId = localRelationsById[candidate.relationshipId].orEmpty()
            val conflicting = relationKey(candidate) in conflictingRelationKeys
            val duplicateIdentity = sameId.size > 1 || (incomingRelationCounts[candidate.relationshipId] ?: 0) > 1
            val graphMissing = candidate.status != PortableRelationshipStatus.VALID
            val untrustedSnapshot = local.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED) ||
                incoming.status in setOf(PortableDataStatus.INVALID, PortableDataStatus.UNSUPPORTED)
            val isConflict = untrustedSnapshot || duplicateIdentity || conflicting || sameId.any { !sameRelationshipEdge(it, candidate) } || graphMissing
            PortableMergeRelationshipResult(candidate.relationshipId, isConflict, when {
                untrustedSnapshot -> "A local or incoming snapshot is invalid/unsupported; relationship analysis is not trusted."
                duplicateIdentity -> "Duplicate relationship identity; no edge is selected."
                conflicting -> "Exclusive relationship has competing targets in local or incoming records."
                graphMissing -> "Relationship graph status is ${candidate.status}; unresolved edge is not applied."
                sameId.isNotEmpty() && sameId.all { sameRelationshipEdge(it, candidate) } -> "Identical relationship already exists."
                sameId.isNotEmpty() -> "Relationship ID collides with different edge data."
                else -> "Relationship proposal only; target existence must be rechecked at apply time."
            })
        }
        val warnings = buildList {
            add("PREVIEW ONLY: no records, relationships, photos, preferences, or files were changed.")
            add("No tombstones or delete instructions are applied; destructive merge is disabled.")
            if (incoming.status != PortableDataStatus.COMPLETE) add("Incoming archive is ${incoming.status}; missing/partial module data may conceal conflicts.")
            if (local.status != PortableDataStatus.COMPLETE) add("Local snapshot is ${local.status}; local absence/equality is not proof of full coverage.")
            if (recordResults.any { it.decision == PortableMergeDecision.CONFLICT } || mediaResults.any { it.decision == PortableMediaMergeDecision.MEDIA_ID_CONFLICT } || relationshipResults.any { it.conflict }) add("Conflicts require explicit user resolution; local values are never overwritten here.")
        }
        return PortableMergeAnalysis(recordResults, mediaResults, relationshipResults, warnings, mutationApplied = false)
    }

    private fun isVerifiedMedia(media: PortableMediaManifestEntry): Boolean =
        media.verificationStatus == PortableMediaVerificationStatus.VERIFIED && media.byteSize > 0L &&
            media.sha256.matches(Regex("[a-fA-F0-9]{64}"))

    private fun sameRecord(local: PortableRecord, incoming: PortableRecord): Boolean =
        local.key == incoming.key && local.schemaVersion == incoming.schemaVersion && canonical(local.payload) == canonical(incoming.payload) &&
            local.references.map(::referenceKey).map { it.joinToString("\u0000") }.sorted() ==
            incoming.references.map(::referenceKey).map { it.joinToString("\u0000") }.sorted() &&
            local.mediaReferences.map { Triple(it.role, it.mediaId, it.position) }.sortedWith(compareBy({ it.first }, { it.second }, { it.third ?: -1 })) ==
            incoming.mediaReferences.map { Triple(it.role, it.mediaId, it.position) }.sortedWith(compareBy({ it.first }, { it.second }, { it.third ?: -1 }))

    private fun sameRelationshipEdge(a: PortableRelationship, b: PortableRelationship): Boolean =
        a.relationshipId == b.relationshipId && a.sourceModule == b.sourceModule && a.sourceEntityType == b.sourceEntityType &&
            a.sourceStableId == b.sourceStableId && a.relationshipType == b.relationshipType && a.targetModule == b.targetModule &&
            a.targetEntityType == b.targetEntityType && a.targetStableId == b.targetStableId && a.required == b.required &&
            a.externalTargetAllowed == b.externalTargetAllowed && a.cycleForbidden == b.cycleForbidden && a.exclusive == b.exclusive

    private fun targetKey(value: PortableRelationship) = listOf(value.targetModule, value.targetEntityType, value.targetStableId)
    private fun relationKey(value: PortableRelationship) = listOf(value.sourceModule, value.sourceEntityType, value.sourceStableId, value.relationshipType)
    private fun referenceKey(value: PortableReference) = listOf(value.relationshipType, value.targetModule, value.targetEntityType, value.targetStableId,
        value.required.toString(), value.externalTargetAllowed.toString(), value.cycleForbidden.toString(), value.exclusive.toString())

    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(prefix = "{", postfix = "}") { key ->
            JSONObject.quote(key) + ":" + canonical(value.get(key))
        }
        is JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") { canonical(value.get(it)) }
        JSONObject.NULL -> "null"
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> error("Unsupported portable JSON value.")
    }
}
