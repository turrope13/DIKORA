package ru.dikora.app.data.journal

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InternalJournalPhotoStoreTest {
    private lateinit var context: Context
    private lateinit var store: InternalJournalPhotoStore
    private lateinit var journalPhotosDir: File
    private lateinit var testTempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        journalPhotosDir = File(context.filesDir, "journal_photos")
        journalPhotosDir.deleteRecursively()
        journalPhotosDir.mkdirs()

        testTempDir = File(context.cacheDir, "test_photos_source").apply { mkdirs() }
        store = InternalJournalPhotoStore(context)
    }

    @After
    fun tearDown() {
        journalPhotosDir.deleteRecursively()
        testTempDir.deleteRecursively()
    }

    @Test
    fun successfulCopyOfValidImage_createsFileInPrivateStorageAndCleansTemp() = runBlocking {
        val sampleImage = createValidImageFile(testTempDir, "valid_sample.png", Bitmap.CompressFormat.PNG)
        val uri = Uri.fromFile(sampleImage)

        val stored = store.copyIntoPrivateStorage(uri)

        assertNotNull(stored.localFileName)
        assertEquals("image/png", stored.mimeType)
        assertTrue(stored.localFileName.endsWith(".png"))
        
        val destinationFile = store.file(stored.localFileName)
        assertTrue(destinationFile.exists())
        assertTrue(destinationFile.length() > 0)
        assertEquals(journalPhotosDir.absolutePath, destinationFile.parentFile?.absolutePath)

        val leftoverTmp = journalPhotosDir.listFiles()?.filter { it.name.endsWith(".tmp") || it.name.endsWith(".finalizing") }.orEmpty()
        assertTrue("No temporary files must remain after success", leftoverTmp.isEmpty())
    }

    @Test
    fun copyExceeding20Megabytes_isRejectedDuringStream_andCleansUp() = runBlocking {
        val largeFile = File(testTempDir, "huge_file.bin")
        FileOutputStream(largeFile).use { out ->
            val chunk = ByteArray(64 * 1024)
            for (i in 0 until 336) {
                out.write(chunk)
            }
        }
        val uri = Uri.fromFile(largeFile)

        val exception = assertThrows(IOException::class.java) {
            runBlocking {
                store.copyIntoPrivateStorage(uri)
            }
        }

        assertTrue(exception.message?.contains("20 МБ") == true)
        val files = journalPhotosDir.listFiles().orEmpty()
        assertTrue("Storage directory must remain clean after size limit abort", files.isEmpty())
    }

    @Test
    fun emptyFile_isRejected_andCleansUp() = runBlocking {
        val emptyFile = File(testTempDir, "empty.png").apply { writeBytes(ByteArray(0)) }
        val uri = Uri.fromFile(emptyFile)

        val exception = assertThrows(IOException::class.java) {
            runBlocking {
                store.copyIntoPrivateStorage(uri)
            }
        }

        assertTrue(exception.message?.contains("пуст") == true)
        val files = journalPhotosDir.listFiles().orEmpty()
        assertTrue("Storage directory must remain clean after empty file rejection", files.isEmpty())
    }

    @Test
    fun invalidNonImageContent_isRejectedByImageDecoder_andCleansUp() = runBlocking {
        val fakeImage = File(testTempDir, "fake.jpg")
        fakeImage.writeText("This is plain text pretending to be a JPG file with corrupted bytes.")
        val uri = Uri.fromFile(fakeImage)

        val exception = assertThrows(IOException::class.java) {
            runBlocking {
                store.copyIntoPrivateStorage(uri)
            }
        }

        assertTrue(exception.message?.contains("не является допустимым изображением") == true ||
            exception.message?.contains("не поддерживается") == true)
        val files = journalPhotosDir.listFiles().orEmpty()
        assertTrue("Storage directory must remain clean after corrupted image rejection", files.isEmpty())
    }

    @Test
    fun fileAccess_blocksPathTraversalAttacks() {
        assertThrows(IllegalArgumentException::class.java) {
            store.file("../evil.jpg")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.file("/etc/passwd")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.file("subdir/photo.jpg")
        }
    }

    @Test
    fun delete_onlyDeletesWithinPrivateDirectoryAndIgnoresTraversal() {
        val safeFile = File(journalPhotosDir, "photo1.jpg").apply { writeText("data") }
        assertTrue(safeFile.exists())

        store.delete("photo1.jpg")
        assertFalse(safeFile.exists())

        val outsideFile = File(testTempDir, "outside.txt").apply { writeText("important") }
        store.delete("../test_photos_source/outside.txt")
        assertTrue("File outside journal_photos must not be deleted", outsideFile.exists())
    }

    // --- STAGE 42.2: Дополнительные тесты ---

    @Test
    fun pngWithMissingMimeAtSource_resolvesCorrectFormatAndMime() = runBlocking {
        val pngFile = createValidImageFile(testTempDir, "source_without_mime.png", Bitmap.CompressFormat.PNG)
        val uri = Uri.fromFile(pngFile)

        val stored = store.copyIntoPrivateStorage(uri)

        assertEquals("image/png", stored.mimeType)
        assertTrue(stored.localFileName.endsWith(".png"))
        assertTrue(store.file(stored.localFileName).exists())
    }

    @Test
    fun webpFormat_resolvesCorrectMimeAndExtension() = runBlocking {
        val webpFile = createValidImageFile(testTempDir, "sample.webp", Bitmap.CompressFormat.WEBP)
        val uri = Uri.fromFile(webpFile)

        val stored = store.copyIntoPrivateStorage(uri)

        assertEquals("image/webp", stored.mimeType)
        assertTrue(stored.localFileName.endsWith(".webp"))
        assertTrue(store.file(stored.localFileName).exists())
    }

    @Test
    fun exact20Megabytes_isAccepted() = runBlocking {
        val file20Mb = createPaddedJpegFile(testTempDir, "exact_20mb.jpg", InternalJournalPhotoStore.MAX_PHOTO_BYTES)
        assertEquals(InternalJournalPhotoStore.MAX_PHOTO_BYTES, file20Mb.length())
        val uri = Uri.fromFile(file20Mb)

        val stored = store.copyIntoPrivateStorage(uri)

        assertEquals("image/jpeg", stored.mimeType)
        assertTrue(stored.localFileName.endsWith(".jpg"))
        val target = store.file(stored.localFileName)
        assertTrue(target.exists())
        assertEquals(InternalJournalPhotoStore.MAX_PHOTO_BYTES, target.length())
    }

    @Test
    fun twentyMegabytesPlusOneByte_isRejected() = runBlocking {
        val file20MbPlus1 = createPaddedJpegFile(testTempDir, "20mb_plus_1.jpg", InternalJournalPhotoStore.MAX_PHOTO_BYTES + 1L)
        assertEquals(InternalJournalPhotoStore.MAX_PHOTO_BYTES + 1L, file20MbPlus1.length())
        val uri = Uri.fromFile(file20MbPlus1)

        val exception = assertThrows(IOException::class.java) {
            runBlocking {
                store.copyIntoPrivateStorage(uri)
            }
        }

        assertTrue(exception.message?.contains("20 МБ") == true)
        val files = journalPhotosDir.listFiles().orEmpty()
        assertTrue("No file must remain after 20 MB + 1 byte rejection", files.isEmpty())
    }

    @Test
    fun fileMethod_rejectsTmpExtension() {
        val validUuid = UUID.randomUUID().toString()
        val exception = assertThrows(IllegalArgumentException::class.java) {
            store.file("$validUuid.tmp")
        }
        assertTrue(exception.message?.contains("Недопустимое имя файла") == true)
    }

    @Test
    fun deleteMethod_ignoresTmpFiles() {
        val validUuid = UUID.randomUUID().toString()
        val tmpFile = File(journalPhotosDir, "$validUuid.tmp").apply { writeText("temporary active data") }
        assertTrue(tmpFile.exists())

        store.delete("$validUuid.tmp")
        assertTrue("Temporary .tmp file must NOT be deleted via delete()", tmpFile.exists())
    }

    @Test
    fun cleanupStaleTempFiles_deletesOrphanedTempFilesOlderThanThreshold() {
        val validUuid = UUID.randomUUID().toString()
        val oldTmp = File(journalPhotosDir, "$validUuid.tmp").apply {
            writeText("stale temp data")
            setLastModified(System.currentTimeMillis() - 3_600_000L) // 1 hour ago
        }
        assertTrue(oldTmp.exists())

        val cleaned = store.cleanupStaleTempFiles(maxAgeMs = 1_800_000L) // threshold 30 mins
        assertEquals(1, cleaned)
        assertFalse("Old orphaned .tmp file must be deleted", oldTmp.exists())
    }

    @Test
    fun cleanupStaleTempFiles_doesNotTouchActiveTempFilesOrNormalPhotos() {
        val validUuid = UUID.randomUUID().toString()
        val activeTmp = File(journalPhotosDir, "$validUuid.tmp").apply {
            writeText("active temp data")
            setLastModified(System.currentTimeMillis()) // fresh
        }
        val normalPhoto = File(journalPhotosDir, "${UUID.randomUUID()}.jpg").apply {
            writeText("persisted photo")
            setLastModified(System.currentTimeMillis() - 7_200_000L) // 2 hours ago
        }
        assertTrue(activeTmp.exists())
        assertTrue(normalPhoto.exists())

        val cleaned = store.cleanupStaleTempFiles(maxAgeMs = 1_800_000L)
        assertEquals(0, cleaned)
        assertTrue("Active temp file must remain untouched", activeTmp.exists())
        assertTrue("Normal user photo must remain untouched", normalPhoto.exists())
    }

    @Test
    fun collision_doesNotOverwriteExistingPhoto() {
        val existingName = "${UUID.randomUUID()}.jpg"
        val existingPhoto = File(journalPhotosDir, existingName).apply { writeText("original photo content") }
        val tempFile = File(journalPhotosDir, "${UUID.randomUUID()}.tmp").apply { writeText("new incoming content") }

        val exception = assertThrows(IOException::class.java) {
            store.finalizePhotoFile(tempFile, existingPhoto)
        }

        assertTrue(exception.message?.contains("Коллизия имени файла") == true)
        assertEquals("original photo content", existingPhoto.readText())
        assertTrue(tempFile.exists())
    }

    @Test
    fun fallbackFailure_doesNotLeavePartialTargetFile() {
        val tempFile = File(journalPhotosDir, "${UUID.randomUUID()}.tmp").apply { writeText("some photo content") }
        val invalidTarget = File(journalPhotosDir, "non_existent_subdir/${UUID.randomUUID()}.jpg")

        assertThrows(Exception::class.java) {
            store.finalizePhotoFile(tempFile, invalidTarget)
        }

        assertFalse("Target file must not exist after failed finalization", invalidTarget.exists())
        val stagingFiles = journalPhotosDir.listFiles()?.filter { it.name.endsWith(".finalizing") }.orEmpty()
        assertTrue("No leftover .finalizing files must remain", stagingFiles.isEmpty())
    }

    // --- Вспомогательные методы создания тестовых изображений ---

    private fun createValidImageFile(dir: File, name: String, format: Bitmap.CompressFormat, width: Int = 32, height: Int = 32): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val file = File(dir, name)
        FileOutputStream(file).use { out ->
            bitmap.compress(format, 90, out)
            out.flush()
        }
        bitmap.recycle()
        return file
    }

    private fun createPaddedJpegFile(dir: File, name: String, targetSize: Long): File {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val outStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outStream)
        bitmap.recycle()
        val validJpegBytes = outStream.toByteArray()

        val file = File(dir, name)
        FileOutputStream(file).use { out ->
            out.write(validJpegBytes)
            var remaining = targetSize - validJpegBytes.size
            val chunk = ByteArray(minOf(64 * 1024, remaining.toInt()).coerceAtLeast(1024))
            while (remaining > 0L) {
                val toWrite = minOf(chunk.size.toLong(), remaining).toInt()
                out.write(chunk, 0, toWrite)
                remaining -= toWrite
            }
            out.flush()
        }
        return file
    }
}
