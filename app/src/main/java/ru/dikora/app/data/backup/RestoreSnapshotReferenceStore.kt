package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID

internal data class RestoreSnapshotReferences(
    val baseline: RestoreSnapshotReference,
    val candidate: RestoreSnapshotReference
) {
    val operationId: UUID get() = baseline.operationId
}

/**
 * Experimental write-once reference record. The caller must supply a private root
 * independent of the snapshot generations, and hold exclusive isolation.
 * A failed creation deliberately leaves any partial file intact. No repair or
 * regeneration from a snapshot manifest is permitted here.
 */
internal class RestoreSnapshotReferenceStore(private val root: File) {
    internal fun storageRoot() = checkedRestoreRoot(root)

    private val hashPattern = Regex("[0-9a-f]{64}")

    fun persist(
        references: RestoreSnapshotReferences,
        snapshots: RestoreSnapshotStore,
        checkCancellation: () -> Unit = {}
    ): RestoreSnapshotReferences = synchronized(lock) {
        require(valid(references)) { "Invalid snapshot reference pair" }
        val path = pathFor(references.operationId)
        checkCancellation()
        requireDisjointRestoreRoots(storageRoot(), snapshots.storageRoot())
        check(snapshots.verify(references.baseline, checkCancellation).verified) { "Baseline unavailable" }
        check(snapshots.verify(references.candidate, checkCancellation).verified) { "Candidate unavailable" }
        val bytes = encode(references)
        checkCancellation()
        FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) {
                checkCancellation()
                if (output.write(buffer) <= 0) throw IOException("Reference write stalled")
            }
            output.force(true)
        }
        val observed = read(references.operationId, checkCancellation)
        if (observed != references) throw IOException("Reference readback failed")
        observed
    }

    /** Missing, malformed, oversized or noncanonical records fail closed. */
    fun read(operationId: UUID, checkCancellation: () -> Unit = {}): RestoreSnapshotReferences = synchronized(lock) {
        checkCancellation()
        val path = pathFor(operationId)
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw IOException("Reference record unavailable")
        val bytes = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
            val buffer = ByteArray(513)
            var size = 0
            while (size < buffer.size) {
                checkCancellation()
                val count = input.read(buffer, size, buffer.size - size)
                if (count < 0) break
                if (count == 0) throw IOException("Reference read stalled")
                size += count
            }
            if (size > 512) throw IOException("Reference record too large")
            buffer.copyOf(size)
        }
        val fields = bytes.toString(Charsets.UTF_8).split('|')
        if (fields.size != 5 || fields[0] != "1" || fields[1] != operationId.toString())
            throw IOException("Reference record identity mismatch")
        val references = RestoreSnapshotReferences(
            RestoreSnapshotReference(operationId, RestoreSnapshotKind.BASELINE, fields[2]),
            RestoreSnapshotReference(operationId, RestoreSnapshotKind.CANDIDATE, fields[3])
        )
        if (!valid(references) || !bytes.contentEquals(encode(references)))
            throw IOException("Reference record invalid")
        references
    }

    private fun valid(pair: RestoreSnapshotReferences): Boolean =
        pair.baseline.operationId == pair.candidate.operationId &&
            pair.baseline.kind == RestoreSnapshotKind.BASELINE &&
            pair.candidate.kind == RestoreSnapshotKind.CANDIDATE &&
            hashPattern.matches(pair.baseline.manifestSha256) &&
            hashPattern.matches(pair.candidate.manifestSha256)

    private fun pathFor(id: UUID): java.nio.file.Path {
        val path = root.toPath()
        require(Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) { "Private reference root required" }
        return path.resolve(id.toString() + ".refs")
    }

    private fun encode(pair: RestoreSnapshotReferences): ByteArray {
        val payload = "1|${pair.operationId}|${pair.baseline.manifestSha256}|${pair.candidate.manifestSha256}"
        val hash = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "$payload|$hash".toByteArray(Charsets.UTF_8)
    }

    private companion object { val lock = Any() }
}
