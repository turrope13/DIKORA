package ru.dikora.app.data.ai

import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class AiNetworkPolicyTest {
    @Test fun cloudCredentialOnlyGoesToExactApiEndpoint() {
        assertTrue(isApprovedCloudEndpoint(URL("https://openrouter.ai/api/v1/chat/completions")))
        for (address in listOf(
            "http://openrouter.ai/api/v1/chat/completions",
            "https://openrouter.ai/other",
            "https://openrouter.ai/api/v1/chat/completions?x=1",
            "https://openrouter.ai/api/v1/chat/completions#fragment",
            "https://openrouter.ai.evil.invalid/api/v1/chat/completions",
            "https://user@openrouter.ai/api/v1/chat/completions",
            "https://openrouter.ai:8443/api/v1/chat/completions"
        )) assertFalse(address, isApprovedCloudEndpoint(URL(address)))
    }

    @Test fun modelRedirectsRequireApprovedHttpsHost() {
        assertTrue(isApprovedModelDownloadUrl(URL("https://huggingface.co/Qwen/model")))
        assertTrue(isApprovedModelDownloadUrl(URL("https://cas-bridge.xethub.hf.co/file?signature=test")))
        assertTrue(isApprovedModelDownloadUrl(URL("https://cdn-lfs.huggingface.co/file")))
        for (address in listOf("http://huggingface.co/file", "https://hf.co.evil.invalid/file",
            "https://evil.invalid/file", "https://127.0.0.1/file", "https://user@hf.co/file", "https://hf.co:8443/file"))
            assertFalse(address, isApprovedModelDownloadUrl(URL(address)))
    }

    @Test fun resumedRangeMustMatchExpectedStartEndAndTotal() {
        assertTrue(isExpectedModelContentRange("bytes 100-999/1000", 100, 1000))
        for (value in listOf(null, "bytes 100-999/1001", "bytes 100-998/1000",
            "bytes 99-999/1000", "bytes 100-999/*", "bytes 100-999/1000 garbage"))
            assertFalse(isExpectedModelContentRange(value, 100, 1000))
        assertFalse(isExpectedModelContentRange("bytes 0-999/1000", 0, 1000))
    }

    @Test fun apiKeyRejectsHeaderControlCharacters() {
        assertTrue(isSafeCloudApiKey("sk-or-v1-example"))
        assertFalse(isSafeCloudApiKey("key\r\nInjected: value"))
        assertFalse(isSafeCloudApiKey("key with space"))
        assertFalse(isSafeCloudApiKey(""))
    }
}
