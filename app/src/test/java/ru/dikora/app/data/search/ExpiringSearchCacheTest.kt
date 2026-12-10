package ru.dikora.app.data.search

import org.junit.Assert.*
import org.junit.Test

class ExpiringSearchCacheTest {
    @Test fun cachedReadsExpireAtExactBoundary() {
        val cache = ExpiringSearchCache<String>(30_000L)
        cache.put("data", 100L)
        assertEquals("data", cache.get(30_099L))
        assertNull(cache.get(30_100L))
        assertNull(cache.get(101L))
    }
    @Test fun rollbackAndExplicitInvalidationRemoveCache() {
        val cache = ExpiringSearchCache<String>(100L)
        cache.put("old", 20L)
        assertNull(cache.get(19L))
        cache.put("new", 30L)
        cache.clear()
        assertNull(cache.get(31L))
    }
    @Test fun unicodeWhitespaceNormalizesBeforeTrim() {
        assertEquals("лесное озеро", normalizeGlobalSearch("\u00a0Лесное\u00a0озеро\u00a0"))
    }
}
