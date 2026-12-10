package ru.dikora.app.data.journal

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** Pure decoder for the first-release SharedPreferences JOURNAL payload. */
internal object LegacyJournalDecoder {
    private const val GENERATED_ID_PREFIX = "legacy-v1-"
    private const val ID_NAMESPACE = "DIKORA_LEGACY_JOURNAL_ID_V1"
    private val supportedFields = setOf("id", "title", "kind", "createdAt")

    fun decode(payload: String): LegacyJournalDecodeResult {
        if (payload.isBlank()) {
            return LegacyJournalDecodeResult.Failure(LegacyJournalFailure.EMPTY_PAYLOAD)
        }

        val root = try {
            val tokener = JSONTokener(payload)
            val parsed = tokener.nextValue()
            if (tokener.nextClean() != '\u0000') {
                return LegacyJournalDecodeResult.Failure(LegacyJournalFailure.INVALID_JSON)
            }
            parsed
        } catch (_: JSONException) {
            return LegacyJournalDecodeResult.Failure(LegacyJournalFailure.INVALID_JSON)
        } catch (_: RuntimeException) {
            return LegacyJournalDecodeResult.Failure(LegacyJournalFailure.INVALID_JSON)
        }

        val array = root as? JSONArray
            ?: return LegacyJournalDecodeResult.Failure(LegacyJournalFailure.ROOT_IS_NOT_ARRAY)

        val diagnostics = mutableListOf<LegacyJournalDiagnostic>()
        val pending = mutableListOf<PendingRecord>()
        val identicalRecordOccurrences = mutableMapOf<String, Int>()
        val firstIndexByCanonicalRecord = mutableMapOf<String, Int>()

        for (index in 0 until array.length()) {
            val value = array.opt(index)
            val item = value as? JSONObject
            if (item == null) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.NON_OBJECT_ELEMENT_SKIPPED,
                    recordIndex = index
                )
                continue
            }

            val rawId = readLegacyString(item, "id", index, diagnostics)
            val explicitId = rawId.takeIf { it.isNotBlank() }
            if (explicitId == null) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.ID_GENERATED_FROM_CONTENT,
                    recordIndex = index
                )
            }

            val titleValue = readLegacyString(item, "title", index, diagnostics)
            val title = titleValue.takeIf { it.isNotBlank() } ?: "Выезд"
            if (titleValue.isBlank()) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.TITLE_DEFAULTED,
                    recordIndex = index
                )
            }

            val kindValue = readLegacyString(item, "kind", index, diagnostics)
            val kind = when (kindValue) {
                "HUNTING" -> LegacyJournalKind.HUNTING
                "FISHING" -> LegacyJournalKind.FISHING
                else -> {
                    diagnostics += LegacyJournalDiagnostic(
                        code = if (kindValue.isBlank()) {
                            LegacyJournalDiagnosticCode.KIND_MISSING_DEFAULTED
                        } else {
                            LegacyJournalDiagnosticCode.KIND_UNKNOWN_DEFAULTED
                        },
                        recordIndex = index
                    )
                    LegacyJournalKind.FISHING
                }
            }

            val dateValue = item.opt("createdAt")
            val createdAtMillis = dateValue.asLegacyLongOrNull()
            if (dateValue == null || dateValue === JSONObject.NULL) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.CREATED_AT_MISSING,
                    recordIndex = index
                )
            } else if (createdAtMillis == null) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.CREATED_AT_INVALID,
                    recordIndex = index
                )
            }

            val unknownFields = item.keys().asSequence()
                .filterNot(supportedFields::contains)
                .sorted()
                .toList()
            if (unknownFields.isNotEmpty()) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.UNKNOWN_FIELDS_IGNORED,
                    recordIndex = index,
                    fieldNames = unknownFields
                )
            }

            val canonicalSource = if (explicitId == null) canonicalJson(item) else null
            val occurrence = if (canonicalSource == null) {
                null
            } else {
                val ordinal = identicalRecordOccurrences.getOrDefault(canonicalSource, 0)
                identicalRecordOccurrences[canonicalSource] = ordinal + 1
                val firstIndex = firstIndexByCanonicalRecord.putIfAbsentCompat(canonicalSource, index)
                if (ordinal > 0) {
                    diagnostics += LegacyJournalDiagnostic(
                        code = LegacyJournalDiagnosticCode.IDENTICAL_UNIDENTIFIED_RECORD,
                        recordIndex = index,
                        relatedRecordIndex = firstIndex
                    )
                }
                ordinal
            }

            pending += PendingRecord(
                sourceIndex = index,
                explicitId = explicitId,
                canonicalSource = canonicalSource,
                identicalRecordOrdinal = occurrence,
                title = title,
                kind = kind,
                createdAtMillis = createdAtMillis
            )
        }

        val reservedExplicitIds = pending.mapNotNull(PendingRecord::explicitId).toSet()
        val assignedGeneratedIds = mutableSetOf<String>()
        val firstIndexById = mutableMapOf<String, Int>()
        val records = pending.map { candidate ->
            val id = candidate.explicitId ?: generateUniqueId(
                canonicalSource = requireNotNull(candidate.canonicalSource),
                duplicateOrdinal = requireNotNull(candidate.identicalRecordOrdinal),
                reservedIds = reservedExplicitIds,
                assignedGeneratedIds = assignedGeneratedIds,
                recordIndex = candidate.sourceIndex,
                diagnostics = diagnostics
            )

            val firstIndex = firstIndexById.putIfAbsentCompat(id, candidate.sourceIndex)
            if (firstIndex != null) {
                diagnostics += LegacyJournalDiagnostic(
                    code = LegacyJournalDiagnosticCode.DUPLICATE_ID,
                    recordIndex = candidate.sourceIndex,
                    relatedRecordIndex = firstIndex
                )
            }

            LegacyJournalRecord(
                id = id,
                title = candidate.title,
                kind = candidate.kind,
                createdAtMillis = candidate.createdAtMillis,
                sourceIndex = candidate.sourceIndex
            )
        }

        return LegacyJournalDecodeResult.Decoded(records, diagnostics)
    }

    private fun generateUniqueId(
        canonicalSource: String,
        duplicateOrdinal: Int,
        reservedIds: Set<String>,
        assignedGeneratedIds: MutableSet<String>,
        recordIndex: Int,
        diagnostics: MutableList<LegacyJournalDiagnostic>
    ): String {
        var collisionOrdinal = 0
        while (true) {
            val id = deterministicId(canonicalSource, duplicateOrdinal, collisionOrdinal)
            if (id !in reservedIds && assignedGeneratedIds.add(id)) {
                if (collisionOrdinal > 0) {
                    diagnostics += LegacyJournalDiagnostic(
                        code = LegacyJournalDiagnosticCode.GENERATED_ID_COLLISION_REHASHED,
                        recordIndex = recordIndex
                    )
                }
                return id
            }
            collisionOrdinal++
        }
    }

    private fun deterministicId(
        canonicalSource: String,
        duplicateOrdinal: Int,
        collisionOrdinal: Int
    ): String {
        val input = "$ID_NAMESPACE\u0000$canonicalSource\u0000$duplicateOrdinal\u0000$collisionOrdinal"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            val digits = "0123456789abcdef"
            digest.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(digits[value ushr 4])
                append(digits[value and 0x0f])
            }
        }
        return GENERATED_ID_PREFIX + hex
    }

    private fun canonicalJson(value: Any?): String = when {
        value === JSONObject.NULL -> "null"
        value is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(
            separator = ",",
            prefix = "{",
            postfix = "}"
        ) { key -> "${JSONObject.quote(key)}:${canonicalJson(value.get(key))}" }
        value is JSONArray -> (0 until value.length()).joinToString(
            separator = ",",
            prefix = "[",
            postfix = "]"
        ) { index -> canonicalJson(value.get(index)) }
        value is String -> JSONObject.quote(value)
        value is Number -> canonicalNumber(value)
        value is Boolean -> value.toString()
        else -> "null"
    }

    private fun canonicalNumber(value: Number): String = try {
        BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
    } catch (_: NumberFormatException) {
        value.toString()
    }

    private fun readLegacyString(
        item: JSONObject,
        key: String,
        recordIndex: Int,
        diagnostics: MutableList<LegacyJournalDiagnostic>
    ): String {
        val value = item.opt(key)
        if (value != null && value !== JSONObject.NULL && value !is String) {
            diagnostics += LegacyJournalDiagnostic(
                code = LegacyJournalDiagnosticCode.FIELD_COERCED_TO_STRING,
                recordIndex = recordIndex,
                fieldNames = listOf(key)
            )
        }
        return legacyString(value)
    }

    private fun legacyString(value: Any?): String = when {
        value == null || value === JSONObject.NULL -> ""
        value is String -> value
        else -> value.toString()
    }

    private fun Any?.asLegacyLongOrNull(): Long? = when (this) {
        null, JSONObject.NULL -> null
        is Number -> toLong()
        is String -> toLongOrNull()
        else -> null
    }

    private fun <K, V> MutableMap<K, V>.putIfAbsentCompat(key: K, value: V): V? {
        val previous = this[key]
        if (previous == null) this[key] = value
        return previous
    }

    private data class PendingRecord(
        val sourceIndex: Int,
        val explicitId: String?,
        val canonicalSource: String?,
        val identicalRecordOrdinal: Int?,
        val title: String,
        val kind: LegacyJournalKind,
        val createdAtMillis: Long?
    )
}

internal sealed interface LegacyJournalDecodeResult {
    data class Decoded(
        val records: List<LegacyJournalRecord>,
        val diagnostics: List<LegacyJournalDiagnostic>
    ) : LegacyJournalDecodeResult

    data class Failure(val reason: LegacyJournalFailure) : LegacyJournalDecodeResult
}

internal data class LegacyJournalRecord(
    val id: String,
    val title: String,
    val kind: LegacyJournalKind,
    val createdAtMillis: Long?,
    val sourceIndex: Int
)

internal enum class LegacyJournalKind {
    FISHING,
    HUNTING
}

internal data class LegacyJournalDiagnostic(
    val code: LegacyJournalDiagnosticCode,
    val recordIndex: Int? = null,
    val relatedRecordIndex: Int? = null,
    val fieldNames: List<String> = emptyList()
)

internal enum class LegacyJournalDiagnosticCode {
    NON_OBJECT_ELEMENT_SKIPPED,
    FIELD_COERCED_TO_STRING,
    ID_GENERATED_FROM_CONTENT,
    IDENTICAL_UNIDENTIFIED_RECORD,
    GENERATED_ID_COLLISION_REHASHED,
    DUPLICATE_ID,
    TITLE_DEFAULTED,
    KIND_MISSING_DEFAULTED,
    KIND_UNKNOWN_DEFAULTED,
    CREATED_AT_MISSING,
    CREATED_AT_INVALID,
    UNKNOWN_FIELDS_IGNORED
}

internal enum class LegacyJournalFailure {
    EMPTY_PAYLOAD,
    INVALID_JSON,
    ROOT_IS_NOT_ARRAY
}
