package ru.dikora.app.data.search

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class BoundedSearchResultsTest {
    @Test fun matchesStableFullSort() {
        val random = Random(42)
        val rows = List(2000) { it to random.nextInt(20) }
        val order = compareBy<Pair<Int, Int>> { it.second }
        val bucket = BoundedSearchResults(40, order)
        rows.forEach(bucket::add)
        assertEquals(rows.sortedWith(order).take(40), bucket.sorted())
        assertTrue(bucket.truncated)
    }
    @Test fun exactCapacityIsNotTruncated() {
        val bucket = BoundedSearchResults(2, compareBy<Int> { it })
        bucket.add(2)
        bucket.add(1)
        assertFalse(bucket.truncated)
        assertEquals(listOf(1, 2), bucket.sorted())
        bucket.add(3)
        assertTrue(bucket.truncated)
        assertEquals(listOf(1, 2), bucket.sorted())
    }
    @Test fun emptyBucketReturnsEmptyList() {
        val bucket = BoundedSearchResults(1, compareBy<Int> { it })
        assertTrue(bucket.sorted().isEmpty())
        assertFalse(bucket.truncated)
    }
}
