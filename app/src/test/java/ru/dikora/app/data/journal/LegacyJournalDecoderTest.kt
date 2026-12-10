package ru.dikora.app.data.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegacyJournalDecoderTest {
    @Test
    fun decodesLegacyRecordAndPreservesExistingId() {
        val result = decode(
            """[{"id":"legacy-1","title":"Старый выезд","kind":"HUNTING","createdAt":1700000000000}]"""
        )

        assertEquals(1, result.records.size)
        val record = result.records.single()
        assertEquals("legacy-1", record.id)
        assertEquals("Старый выезд", record.title)
        assertEquals(LegacyJournalKind.HUNTING, record.kind)
        assertEquals(1_700_000_000_000L, record.createdAtMillis)
        assertTrue(result.diagnostics.isEmpty())
    }

    @Test
    fun missingIdGetsDeterministicContentBasedId() {
        val result = decode("""[{"title":"Поездка","kind":"FISHING","createdAt":100}]""")

        assertTrue(result.records.single().id.startsWith("legacy-v1-"))
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.ID_GENERATED_FROM_CONTENT
        })
    }

    @Test
    fun blankIdGetsDeterministicContentBasedId() {
        val payload = """[{"id":"  ","title":"Поездка","kind":"FISHING","createdAt":100}]"""
        val result = decode(payload)

        assertTrue(result.records.single().id.startsWith("legacy-v1-"))
        assertEquals(result.records, decode(payload).records)
    }

    @Test
    fun repeatedDecodingProducesIdenticalRecordsAndDiagnostics() {
        val payload = """[{"title":"Озеро","kind":"FISHING","createdAt":1700}]"""

        assertEquals(decode(payload), decode(payload))
    }

    @Test
    fun generatedIdDoesNotDependOnObjectKeyOrderOrWhitespace() {
        val first = decode("""[{"title":"Тихое место","kind":"FISHING","createdAt":100}]""")
        val reordered = decode("""[ { "createdAt" : 100, "kind" : "FISHING", "title" : "Тихое место" } ]""")

        assertEquals(first.records.single().id, reordered.records.single().id)
    }

    @Test
    fun differentRecordsWithSameTitleAndDateDoNotShareGeneratedId() {
        val result = decode(
            """[{"title":"Озеро","kind":"FISHING","createdAt":1700},{"title":"Озеро","kind":"HUNTING","createdAt":1700}]"""
        )

        assertEquals(2, result.records.size)
        assertNotEquals(result.records[0].id, result.records[1].id)
    }

    @Test
    fun identicalUnidentifiedRecordsRemainSeparateAndGetDistinctIds() {
        val payload = """[{"title":"Озеро","kind":"FISHING","createdAt":1700},{"title":"Озеро","kind":"FISHING","createdAt":1700}]"""
        val result = decode(payload)

        assertEquals(2, result.records.size)
        assertNotEquals(result.records[0].id, result.records[1].id)
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.IDENTICAL_UNIDENTIFIED_RECORD &&
                it.recordIndex == 1 && it.relatedRecordIndex == 0
        })
    }

    @Test
    fun malformedJsonReturnsExplicitFailure() {
        val result = LegacyJournalDecoder.decode("[{\"id\":\"broken\"")

        assertEquals(
            LegacyJournalDecodeResult.Failure(LegacyJournalFailure.INVALID_JSON),
            result
        )
    }

    @Test
    fun nonObjectElementsAreReportedInsteadOfSilentlyDropped() {
        val result = decode("""[{"id":"kept","title":"Есть","kind":"FISHING","createdAt":1},null,42]""")

        assertEquals(1, result.records.size)
        val skipped = result.diagnostics.filter {
            it.code == LegacyJournalDiagnosticCode.NON_OBJECT_ELEMENT_SKIPPED
        }
        assertEquals(listOf(1, 2), skipped.map { it.recordIndex })
    }

    @Test
    fun repeatedExplicitIdsArePreservedAndDiagnosedInSourceOrder() {
        val result = decode(
            """[{"id":"same-id","title":"Первая","kind":"FISHING","createdAt":1},{"id":"same-id","title":"Вторая","kind":"HUNTING","createdAt":2}]"""
        )

        assertEquals(listOf("same-id", "same-id"), result.records.map { it.id })
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.DUPLICATE_ID &&
                it.recordIndex == 1 && it.relatedRecordIndex == 0
        })
    }

    @Test
    fun emptyRawPayloadIsAnErrorButEmptyArrayIsAValidEmptyJournal() {
        assertEquals(
            LegacyJournalDecodeResult.Failure(LegacyJournalFailure.EMPTY_PAYLOAD),
            LegacyJournalDecoder.decode("  \n")
        )
        assertEquals(emptyList<LegacyJournalRecord>(), decode("[]").records)
    }

    @Test
    fun missingDateAndUnknownFieldsAreExplicitlyDiagnosed() {
        val result = decode("""[{"id":"legacy-2","title":"Поездка","kind":"UNKNOWN","extra":"value"}]""")

        val record = result.records.single()
        assertEquals(null, record.createdAtMillis)
        assertEquals(LegacyJournalKind.FISHING, record.kind)
        assertFalse(result.diagnostics.isEmpty())
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.CREATED_AT_MISSING
        })
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.KIND_UNKNOWN_DEFAULTED
        })
        assertTrue(result.diagnostics.any {
            it.code == LegacyJournalDiagnosticCode.UNKNOWN_FIELDS_IGNORED &&
                it.fieldNames == listOf("extra")
        })
    }

    private fun decode(payload: String): LegacyJournalDecodeResult.Decoded =
        when (val result = LegacyJournalDecoder.decode(payload)) {
            is LegacyJournalDecodeResult.Decoded -> result
            is LegacyJournalDecodeResult.Failure -> error("Expected decode success, got ${result.reason}")
        }
}
