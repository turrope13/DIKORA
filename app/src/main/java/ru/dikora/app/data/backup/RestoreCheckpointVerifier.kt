package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest

internal data class RestoreCheckpointFile(val name: String, val size: Long, val sha256: String)

internal data class RestoreCheckpointVerification(val verified: Boolean, val reason: String? = null)

/**
 * Read-only verification of an isolated flat checkpoint directory against trusted metadata.
 * Does not establish writer exclusion, durable storage, or permission to apply a restore.
 * Callers must hold the future operation guard across verification and use.
 */
internal fun verifyRestoreCheckpoint(
    directory: File,
    expected: List<RestoreCheckpointFile>,
    maxTotalBytes: Long,
    checkCancellation: () -> Unit = {}
): RestoreCheckpointVerification {
    fun failure(reason: String) = RestoreCheckpointVerification(false, reason)
    if (expected.isEmpty() || expected.size > 64 || maxTotalBytes <= 0L) return failure("Invalid checkpoint limits")
    val names = HashSet<String>()
    var total = 0L
    for (entry in expected) {
        if (!entry.name.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) ||
            !names.add(entry.name) || entry.size < 0L ||
            !entry.sha256.matches(Regex("[0-9a-f]{64}")) || entry.size > maxTotalBytes - total) {
            return failure("Invalid checkpoint manifest")
        }
        total += entry.size
    }
    return try {
        checkCancellation()
        val root = directory.toPath()
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return failure("Checkpoint directory unavailable")
        val actual = HashSet<String>()
        Files.newDirectoryStream(root).use { children ->
            for (child in children) {
                checkCancellation()
                val name = child.fileName.toString()
                if (name !in names || !actual.add(name)) return failure("Unexpected checkpoint entry")
            }
        }
        if (actual != names) return failure("Missing checkpoint entry")
        val buffer = ByteArray(64 * 1024)
        for (entry in expected) {
            checkCancellation()
            val path = root.resolve(entry.name)
            val before = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            if (!before.isRegularFile || before.size() != entry.size) return failure("Checkpoint file size or type mismatch")
            val digest = MessageDigest.getInstance("SHA-256")
            var remaining = entry.size
            Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
                while (remaining > 0) {
                    checkCancellation()
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (count <= 0) return failure("Incomplete checkpoint file")
                    digest.update(buffer, 0, count)
                    remaining -= count.toLong()
                }
                checkCancellation()
                if (input.read() != -1) return failure("Checkpoint file grew")
            }
            val after = Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            if (!after.isRegularFile || after.size() != before.size() ||
                after.lastModifiedTime() != before.lastModifiedTime() || after.fileKey() != before.fileKey()) {
                return failure("Checkpoint file changed during verification")
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (hash != entry.sha256) return failure("Checkpoint checksum mismatch")
        }
        RestoreCheckpointVerification(true)
    } catch (_: IOException) {
        failure("Checkpoint cannot be read")
    } catch (_: java.nio.file.DirectoryIteratorException) {
        failure("Checkpoint directory cannot be read")
    } catch (_: SecurityException) {
        failure("Checkpoint access denied")
    }
}
