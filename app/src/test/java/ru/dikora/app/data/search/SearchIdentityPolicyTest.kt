package ru.dikora.app.data.search

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class SearchIdentityPolicyTest {
    private data class Row(val id: String, val title: String)

    @Test fun allCopiesOfAmbiguousIdentityAreExcludedBeforeMatching() {
        val rows = listOf(Row("a", "matches"), Row("b", "valid"), Row("a", "different"), Row("a", "third"))
        assertEquals(mapOf("b" to rows[1]), uniqueSearchRecords(rows, Row::id))
    }

    @Test fun identicalDuplicatesAreAlsoAmbiguous() {
        val row = Row("a", "same")
        assertTrue(uniqueSearchRecords(listOf(row, row), Row::id).isEmpty())
    }

    @Test fun blankKeysRejectedAndRemainingOrderPreserved() {
        val rows = listOf(Row("z", "first"), Row(" ", "invalid"), Row("", "invalid"), Row("a", "last"))
        assertEquals(listOf("z", "a"), uniqueSearchRecords(rows, Row::id).keys.toList())
    }

    @Test fun cancellationPropagatesDuringIdentityScan() {
        var count = 0
        assertThrows(CancellationException::class.java) {
            uniqueSearchRecords(listOf(Row("a", "one"), Row("b", "two")), Row::id) {
                if (++count == 2) throw CancellationException()
            }
        }
    }
}
