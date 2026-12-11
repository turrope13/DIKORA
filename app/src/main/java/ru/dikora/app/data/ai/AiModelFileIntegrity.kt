package ru.dikora.app.data.ai

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest

internal data class ModelFileStamp(val size: Long, val modifiedMillis: Long, val fileKey: Any?)

internal fun modelFileStamp(file: File): ModelFileStamp? = try {
    val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    if (!attrs.isRegularFile || file.parentFile?.let { Files.isSymbolicLink(it.toPath()) } == true) null
    else ModelFileStamp(attrs.size(), attrs.lastModifiedTime().toMillis(), attrs.fileKey())
} catch (_: Exception) {
    null
}

/** Caller owns the stream. Exact size, progress and an expected cryptographic digest are required. */
internal fun verifyModelContent(input: InputStream, expectedBytes: Long, expectedHash: String): Boolean {
    if (expectedBytes <= 0 || !expectedHash.matches(Regex("[0-9a-fA-F]{64}"))) return false
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    var remaining = expectedBytes
    while (remaining > 0) {
        val requested = minOf(remaining, buffer.size.toLong()).toInt()
        val count = input.read(buffer, 0, requested)
        if (count <= 0 || count > requested) return false
        digest.update(buffer, 0, count)
        remaining -= count
    }
    if (input.read() != -1) return false
    return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        .equals(expectedHash, ignoreCase = true)
}
