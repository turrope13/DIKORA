package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.core.*
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestorePhotoBarrierTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun independentPhotoDeletesPreserveFilesUnderExclusiveLease() {
        val place = InternalPlacePhotoStorage(context)
        val gear = InternalGearPhotoStorage(context)
        val weather = WeatherPhotoStore(context)
        val community = CommunityPhotoStore(context)
        val journal = InternalJournalPhotoStore(context)
        val id = UUID.randomUUID().toString()
        val files = listOf(place.file("$id.jpg"), gear.file("$id.jpg"), weather.file("$id.jpg"),
            community.file("$id.img"), journal.file("$id.jpg"))
        try {
            files.forEach { it.parentFile?.mkdirs(); it.writeText("test") }
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                assertFalse(place.delete("$id.jpg"))
                assertFalse(gear.delete("$id.jpg"))
                assertFalse(weather.delete("$id.jpg"))
                assertFalse(community.delete("$id.img"))
                assertTrue(runCatching { journal.delete("$id.jpg") }.isFailure)
                assertTrue(files.all { it.readText() == "test" })
            }
            assertTrue(place.delete("$id.jpg"))
            assertTrue(gear.delete("$id.jpg"))
            assertTrue(weather.delete("$id.jpg"))
            assertTrue(community.delete("$id.img"))
            journal.delete("$id.jpg")
            assertTrue(files.none { it.exists() })
        } finally { files.forEach { it.delete() } }
    }

    @Test fun cleanupDoesNotRemoveTempFileDuringExclusiveLease() {
        val journal = InternalJournalPhotoStore(context)
        val file = File(context.filesDir, "journal_photos/${UUID.randomUUID()}.tmp")
        try {
            file.parentFile?.mkdirs()
            file.writeText("temp")
            file.setLastModified(System.currentTimeMillis() - 3_600_000L)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                assertEquals(0, journal.cleanupStaleTempFiles(1_800_000L))
                InternalJournalPhotoStore(context)
                assertTrue(file.exists())
            }
            journal.cleanupStaleTempFiles(1_800_000L)
            assertFalse(file.exists())
        } finally { file.delete() }
    }

    @Test fun workspaceSettingsRemainUnchangedDuringExclusiveLease() {
        val store = WorkspaceShortcutStore(context)
        val before = store.loadSettings()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertFalse(store.save(listOf(WorkspaceShortcut.MAP), WorkspaceDensity.COMFORT))
            assertEquals(before, store.loadSettings())
        }
    }
}
