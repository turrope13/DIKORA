package ru.dikora.app.data.backup

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/** Resolve existing directories to real paths, including aliases in ancestor components. */
internal fun checkedRestoreRoot(directory: File): Path {
    val path = directory.toPath()
    require(Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) { "Restore root must be an existing directory" }
    return path.toRealPath()
}

/**
 * Journal, snapshot and reference trees must not overlap. This protects against
 * accidental shared/nested roots, not malicious concurrent filesystem changes.
 * Caller still owns private directory permissions and exclusive isolation.
 */
internal fun requireDisjointRestoreRoots(vararg roots: Path) {
    for (i in roots.indices) {
        for (j in i + 1 until roots.size) {
            require(!roots[i].startsWith(roots[j]) && !roots[j].startsWith(roots[i])) {
                "Restore storage roots must be independent"
            }
        }
    }
}
