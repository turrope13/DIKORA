package ru.dikora.app.data.storage

import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import java.io.File
import java.io.IOException

internal object StorageCapacity {
    fun allocatableBytes(context: Context, directory: File): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(StorageManager::class.java)
            if (manager != null) {
                try {
                    return manager.getAllocatableBytes(manager.getUuidForPath(directory)).coerceAtLeast(0L)
                } catch (_: IOException) {
                    // Fall back to the currently available filesystem capacity.
                } catch (_: SecurityException) {
                    // Storage service may be restricted.
                }
            }
        }
        return immediateBytes(directory)
    }

    @android.annotation.SuppressLint("UsableSpace")
    fun immediateBytes(directory: File): Long = directory.usableSpace.coerceAtLeast(0L)
}
