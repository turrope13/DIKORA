package ru.dikora.app.data.backup

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.UUID

/** Single-process journal foundation. Not a writer barrier or restore authorization. */
internal class RestoreOperationJournal(private val directory: File) {
    internal fun storageRoot() = checkedRestoreRoot(directory)
    private val file = AtomicFile(File(directory, "restore-operation.state"))

    data class Record(val id: UUID, val state: RestoreJournalPhase)

    fun read(): Record? = synchronized(lock) { readLocked() }

    fun begin(): Record = synchronized(lock) {
        val previous = readLocked()
        check(previous == null || previous.state.isTerminal) { "Unfinished restore operation" }
        Record(UUID.randomUUID(), RestoreJournalPhase.PREPARING).also { persist(it) }
    }

    fun transition(expected: Record, next: RestoreJournalPhase): Record = synchronized(lock) {
        check(readLocked() == expected) { "Stale restore operation" }
        check(expected.state.canTransitionTo(next)) { "Invalid restore transition" }
        expected.copy(state = next).also { persist(it) }
    }

    private fun readLocked(): Record? {
        // AtomicFile may discard an unfinished .new file during openRead.
        // Without a committed base or legacy backup, its presence is ambiguous.
        val base = file.baseFile
        validateJournalPaths()
        if (!base.exists() && !File(base.path + ".bak").exists() && File(base.path + ".new").exists()) {
            throw IOException("Uncommitted restore journal")
        }
        val input = try {
            file.openRead()
        } catch (e: java.io.FileNotFoundException) {
            if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists() ||
                File(file.baseFile.path + ".new").exists()) throw e
            return null
        }
        val bytes = input.use {
            val buffer = ByteArray(257)
            var size = 0
            while (size < buffer.size) {
                val count = it.read(buffer, size, buffer.size - size)
                if (count < 0) break
                if (count == 0) throw IOException("Journal read stalled")
                size += count
            }
            if (size > 256) throw IOException("Journal too large")
            buffer.copyOf(size)
        }
        val fields = bytes.toString(Charsets.UTF_8).split('|')
        if (fields.size != 3 || fields[0] != "1") throw IOException("Invalid restore journal")
        return try {
            val id = UUID.fromString(fields[1])
            if (id.toString() != fields[1]) throw IOException("Noncanonical restore identifier")
            Record(id, RestoreJournalPhase.valueOf(fields[2]))
        } catch (e: IllegalArgumentException) {
            throw IOException("Invalid restore journal", e)
        }
    }

    private fun validateJournalPaths() {
        val noFollow = java.nio.file.LinkOption.NOFOLLOW_LINKS
        val root = directory.toPath()
        val files = listOf(file.baseFile, File(file.baseFile.path + ".bak"), File(file.baseFile.path + ".new"))
        if (java.nio.file.Files.exists(root, noFollow) && !java.nio.file.Files.isDirectory(root, noFollow))
            throw IOException("Invalid restore journal directory")
        for (candidate in files) {
            val path = candidate.toPath()
            if (java.nio.file.Files.exists(path, noFollow) && !java.nio.file.Files.isRegularFile(path, noFollow))
                throw IOException("Invalid restore journal file")
        }
    }

    private fun persist(record: Record) {
        validateJournalPaths()
        val stream = file.startWrite()
        try {
            stream.write("1|${record.id}|${record.state.name}".toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
        if (readLocked() != record) throw IOException("Restore journal write not confirmed")
    }

    private companion object {
        val lock = Any()
    }
}
