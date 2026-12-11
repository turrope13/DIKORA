package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class AiProductPriceIntegrityTest {
    @Test fun totalsRequireKnownNonnegativeDeliveryAndCannotOverflow() {
        val item = ProductSearchResult("Test", "Test", 100, 20, "Test", "https://example.org/", true)
        assertEquals(120, item.totalPriceRub)
        assertNull(item.copy(deliveryCostRub = null).totalPriceRub)
        assertNull(item.copy(deliveryCostRub = -1).totalPriceRub)
        assertNull(item.copy(priceRub = Int.MAX_VALUE).totalPriceRub)
        assertNull(item.copy(priceRub = -1).totalPriceRub)
    }
}
