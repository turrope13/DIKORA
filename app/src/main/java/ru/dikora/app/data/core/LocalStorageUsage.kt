package ru.dikora.app.data.core

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class LocalStorageUsage(val observedBytes: Long, val regularFiles: Int, val inspectedEntries: Int,
    val skippedEntries: Int, val complete: Boolean,
    val entryLimitReached: Boolean = false, val depthLimitReached: Boolean = false,
    val rootUnavailable: Boolean = false)

/** A bounded, read-only snapshot of logical file sizes; never follows symbolic links.
 * The root itself is included in the entry budget. A partial result is only an observed subtotal.
 */
fun inspectLocalStorage(root: File, maxEntries: Int = 20_000, checkCancellation: () -> Unit = {}): LocalStorageUsage {
    require(maxEntries in 1..100_000)
    var bytes = 0L
    var files = 0
    var visited = 0
    var skipped = 0
    var complete = true
    var entryLimitReached = false
    var depthLimitReached = false
    var rootUnavailable = false

    fun visit(file: File, depth: Int) {
        checkCancellation()
        if (visited >= maxEntries) { complete = false; entryLimitReached = true; return }
        visited++
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: java.io.IOException) { skipped++; complete = false; if (depth == 0) rootUnavailable = true; return }
          catch (_: SecurityException) { skipped++; complete = false; if (depth == 0) rootUnavailable = true; return }
        when {
            attributes.isSymbolicLink -> { skipped++; complete = false; if (depth == 0) rootUnavailable = true }
            attributes.isRegularFile -> {
                val size = attributes.size()
                if (size < 0 || bytes > Long.MAX_VALUE - size) { skipped++; complete = false }
                else { bytes += size; files++ }
            }
            attributes.isDirectory -> {
                if (depth >= 64) { skipped++; complete = false; depthLimitReached = true; return }
                try {
                    Files.newDirectoryStream(file.toPath()).use { children ->
                        for (child in children) {
                            checkCancellation()
                            if (visited >= maxEntries) { complete = false; entryLimitReached = true; break }
                            visit(child.toFile(), depth + 1)
                        }
                    }
                } catch (_: java.io.IOException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
                  catch (_: java.nio.file.DirectoryIteratorException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
                  catch (_: SecurityException) { skipped++; complete = false; if (depth == 0 && visited == 1) rootUnavailable = true }
            }
            else -> { skipped++; complete = false; if (depth == 0) rootUnavailable = true }
        }
    }

    visit(root, 0)
    return LocalStorageUsage(bytes, files, visited, skipped, complete, entryLimitReached, depthLimitReached, rootUnavailable)
}
