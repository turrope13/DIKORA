package ru.dikora.app.data.export

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalExportRequestValidationTest {
    @Test fun requestRejectsCoercedIdsAndPrivacyFlags() {
        val request = LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", "article", "export", true)
        assertEquals(request, LocalExportRequest.decode(request.encode()))
        for ((key, value) in listOf("recordId" to 123, "suggestedFileName" to true,
            "requiresStoredPersonalRow" to "true", "requiresStoredPersonalRow" to JSONObject.NULL)) {
            assertNull(LocalExportRequest.decode(JSONObject(request.encode()).put(key, value).toString()))
        }
        val legacy = JSONObject(request.encode()).apply { remove("requiresStoredPersonalRow") }
        assertEquals(request.copy(requiresStoredPersonalRow = false), LocalExportRequest.decode(legacy.toString()))
    }
}
