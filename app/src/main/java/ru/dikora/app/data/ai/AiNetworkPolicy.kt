package ru.dikora.app.data.ai

import java.net.URL
import java.util.Locale

private fun URL.isSafeHttps(): Boolean =
    protocol.equals("https", ignoreCase = true) && userInfo == null &&
        (port == -1 || port == 443) && ref == null

internal fun isApprovedCloudEndpoint(url: URL): Boolean =
    url.isSafeHttps() && url.host.equals("openrouter.ai", ignoreCase = true) &&
        url.path == "/api/v1/chat/completions" && url.query == null

internal fun isApprovedModelDownloadUrl(url: URL): Boolean {
    val host = url.host.lowercase(Locale.ROOT)
    return url.isSafeHttps() && (host == "huggingface.co" || host.endsWith(".huggingface.co") ||
        host == "hf.co" || host.endsWith(".hf.co"))
}

internal fun isExpectedModelContentRange(value: String?, start: Long, total: Long): Boolean {
    if (start <= 0 || total <= start) return false
    return value == "bytes $start-${total - 1}/$total"
}

internal fun isSafeCloudApiKey(key: String): Boolean =
    key.length in 1..512 && key.all { it.code in 33..126 }
