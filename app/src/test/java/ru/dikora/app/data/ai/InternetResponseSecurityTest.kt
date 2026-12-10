package ru.dikora.app.data.ai

import java.io.IOException
import java.io.StringReader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InternetResponseSecurityTest {
    @Test
    fun boundedReaderAcceptsExactLimitAndRejectsOversize() = runBlocking {
        assertEquals("abcd", readBoundedWebResponse(StringReader("abcd"), 4))
        val failure = runCatching { readBoundedWebResponse(StringReader("abcde"), 4) }.exceptionOrNull()
        assertTrue(failure is IOException)
    }

    @Test
    fun nonApprovedEndpointIsRejectedBeforeNetworkAccess() = runBlocking {
        val report = InternetSearchEngine("https://example.invalid/w/api.php").searchLiveWeb("test", true)
        assertTrue(report.isError)
        assertTrue(report.results.isEmpty())
        assertTrue(report.statusMessage.contains("Wikipedia"))
    }
}
