package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class StoredNumbersTest {
    @Test fun exactIntegersRemainCompatible() {
        assertEquals(Long.MAX_VALUE, StoredNumbers.exactLong(Long.MAX_VALUE)!!)
        assertEquals(Long.MIN_VALUE, StoredNumbers.exactLong(Long.MIN_VALUE)!!)
        assertEquals(42L, StoredNumbers.exactLong(42.0)!!)
    }
    @Test fun invalidNumbersAreRejected() {
        listOf(1.5, Double.NaN, Double.POSITIVE_INFINITY, Long.MAX_VALUE.toDouble(), "42", null).forEach {
            assertNull(StoredNumbers.exactLong(it))
        }
    }
    @Test fun intOverflowDoesNotWrap() {
        assertNull(StoredNumbers.exactInt(Int.MAX_VALUE.toLong()+1))
        assertNull(StoredNumbers.exactInt(Int.MIN_VALUE.toLong()-1))
        assertEquals(Int.MAX_VALUE, StoredNumbers.exactInt(Int.MAX_VALUE)!!)
    }
}
