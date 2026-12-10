package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class AiStreamingIntegrityTest {
    @Test fun directDeliveryPreservesAllTokensBeyondReplayCapacity() = runBlocking {
        val received = mutableListOf<String>()
        val stream = AiResponseStream { token -> yield(); received.add(token); Unit }
        val expected = (0..199).map(Int::toString)
        expected.forEach { stream.emitToken(it) }
        assertEquals(expected, received)
    }

    @Test fun cancelledStreamNeverDeliversAdditionalTokens() = runBlocking {
        val received = mutableListOf<String>()
        val stream = AiResponseStream { received.add(it); Unit }
        stream.emitToken("first")
        stream.cancel()
        val failure = runCatching { stream.emitToken("second") }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals(listOf("first"), received)
    }

    @Test fun resetOrPrivacyChangeRejectsStaleResult() {
        val original = AiConversation()
        val before = AiSnapshot(conversations = listOf(original))
        requireAiRequestUnchanged(before, original, before, original)
        val reset = original.copy(contextResetAt = original.createdAt + 1)
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, before.copy(conversations = listOf(reset)), reset) }.isFailure)
        val disabled = before.copy(preferences = before.preferences.copy(providerMode = AiProviderMode.DISABLED))
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, disabled, original) }.isFailure)
        val permission = before.copy(preferences = before.preferences.copy(usePersonalData = true))
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, permission, original) }.isFailure)
    }
}
