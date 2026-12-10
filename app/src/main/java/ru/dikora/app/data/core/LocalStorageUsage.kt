package ru.dikora.app.data.core

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class LocalStorageUsage(val observedBytes: Long, val regularFiles: Int, val inspectedEntries: Int,
    val skippedEntries: Int, val complete: Boolean)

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

    fun visit(file: File, depth: Int) {
        checkCancellation()
        if (visited >= maxEntries) { complete = false; return }
        visited++
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: java.io.IOException) { skipped++; complete = false; return }
          catch (_: SecurityException) { skipped++; complete = false; return }
        when {
            attributes.isSymbolicLink -> { skipped++; complete = false }
            attributes.isRegularFile -> {
                val size = attributes.size()
                if (size < 0 || bytes > Long.MAX_VALUE - size) { skipped++; complete = false }
                else { bytes += size; files++ }
            }
            attributes.isDirectory -> {
                if (depth >= 64) { skipped++; complete = false; return }
                try {
                    Files.newDirectoryStream(file.toPath()).use { children ->
                        for (child in children) {
                            if (visited >= maxEntries) { complete = false; break }
                            visit(child.toFile(), depth + 1)
                        }
                    }
                } catch (_: java.io.IOException) { skipped++; complete = false }
                  catch (_: java.nio.file.DirectoryIteratorException) { skipped++; complete = false }
                  catch (_: SecurityException) { skipped++; complete = false }
            }
            else -> { skipped++; complete = false }
        }
    }

    visit(root, 0)
    return LocalStorageUsage(bytes, files, visited, skipped, complete)
}
