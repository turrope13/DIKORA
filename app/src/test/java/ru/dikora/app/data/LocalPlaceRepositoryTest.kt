package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalPlaceRepositoryTest {
    private lateinit var context: Context
    private lateinit var store: LocalStore
    private lateinit var photoStorage: FakePlacePhotoStorage
    private lateinit var repository: LocalPlaceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        store = LocalStore(context)
        photoStorage = FakePlacePhotoStorage()
        repository = LocalPlaceRepository(store, photoStorage)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun readsPreMapPlacesAndPreservesLegacyFieldsAfterEditing() = runBlocking {
        val legacyJson = """[{"id":"place-legacy","name":"Тихая заводь","note":"Подъезд с востока","createdAt":1700000000000}]"""
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
            .edit().putString("saved_places", legacyJson).commit()

        val old = (store.loadPlaces() as PlaceLoadResult.Success).places.single()
        assertEquals("place-legacy", old.id)
        assertEquals("Тихая заводь", old.name)
        assertEquals("Подъезд с востока", old.description)
        assertEquals(1_700_000_000_000L, old.createdAt)
        assertEquals(PlaceCategory.OTHER, old.category)
        assertTrue(old.isPrivate)

        val result = repository.savePlace(
            PlaceDraft(
                id = old.id,
                name = old.name,
                description = old.description,
                category = PlaceCategory.FISHING,
                latitude = 60.17,
                longitude = 24.94,
                createdAt = old.createdAt,
                photoFileNames = emptyList(),
                isFavorite = true
            )
        )
        assertTrue(result.isSuccess)

        val reopened = LocalStore(context).places().single()
        assertEquals("place-legacy", reopened.id)
        assertEquals(old.name, reopened.name)
        assertEquals(old.description, reopened.description)
        assertEquals(old.createdAt, reopened.createdAt)
        assertEquals(PlaceCategory.FISHING, reopened.category)
        assertEquals(60.17, reopened.latitude!!, 0.0)
        assertEquals(24.94, reopened.longitude!!, 0.0)
        assertTrue(reopened.isFavorite)
        assertTrue(reopened.isPrivate)
    }

    @Test
    fun invalidCoordinatesDoNotWriteAPlace() = runBlocking {
        val result = repository.savePlace(
            PlaceDraft(
                id = null,
                name = "Неверная точка",
                description = "",
                category = PlaceCategory.OTHER,
                latitude = 91.0,
                longitude = 24.0,
                createdAt = null,
                photoFileNames = emptyList(),
                isFavorite = false
            )
        )

        assertTrue(result.isFailure)
        assertTrue(store.places().isEmpty())
    }

    @Test
    fun malformedLegacyPayloadIsNotOverwrittenBySaveAttempt() = runBlocking {
        val prefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        prefs.edit().putString("saved_places", "not-json").commit()

        val result = repository.savePlace(
            PlaceDraft(null, "Новая точка", "", PlaceCategory.OTHER, null, null, null, emptyList(), false)
        )

        assertTrue(result.isFailure)
        assertEquals("not-json", prefs.getString("saved_places", null))
    }

    @Test
    fun concurrentAtomicUpdatesDoNotOverwriteEachOther() {
        val workers = 4
        val writesPerWorker = 15
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workers)
        try {
            val futures = (0 until workers).map { worker ->
                executor.submit {
                    start.await()
                    repeat(writesPerWorker) { index ->
                        val entry = PlaceEntry(
                            id = "$worker-$index",
                            name = "Место $worker-$index",
                            note = "",
                            createdAt = index.toLong()
                        )
                        check(store.updatePlaces { current -> current + entry } is PlaceUpdateResult.Updated)
                    }
                }
            }
            start.countDown()
            futures.forEach { it.get() }
            assertEquals(workers * writesPerWorker, store.places().size)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun deletingPlaceDoesNotRemovePhotoStillReferencedByAnotherPlace() = runBlocking {
        val sharedPhoto = "shared.jpg"
        val first = PlaceEntry("place-1", "Первое", "", 1, photoFileNames = listOf(sharedPhoto))
        val second = PlaceEntry("place-2", "Второе", "", 2, photoFileNames = listOf(sharedPhoto))
        assertTrue(store.updatePlaces { listOf(first, second) } is PlaceUpdateResult.Updated)

        assertTrue(repository.deletePlace(first.id).isSuccess)

        assertTrue(photoStorage.deleted.isEmpty())
        assertEquals(listOf(sharedPhoto), store.places().single().photoFileNames)
    }

    @Test
    fun photoCleanupFailureIsReportedAfterPlaceMetadataIsDeleted() = runBlocking {
        val original = PlaceEntry("place-1", "Берег", "", 1, photoFileNames = listOf("photo-1.jpg"))
        assertTrue(store.updatePlaces { listOf(original) } is PlaceUpdateResult.Updated)
        photoStorage.deleteSucceeds = false

        val result = repository.deletePlace(original.id)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().photosLeftBehind)
        assertTrue(store.places().isEmpty())
    }

    @Test
    fun deletingPlaceRemovesItsPhotoOnlyAfterStorageCommit() = runBlocking {
        val original = PlaceEntry(
            id = "place-1", name = "Берег", note = "", createdAt = 1,
            photoFileNames = listOf("photo-1.jpg")
        )
        assertTrue(store.updatePlaces { listOf(original) } is PlaceUpdateResult.Updated)
        assertTrue(repository.deletePlace(original.id).isSuccess)
        assertTrue(store.places().isEmpty())
        assertEquals(setOf("photo-1.jpg"), photoStorage.deleted)
    }

    @Test
    fun rejectsDirectoryAndTraversalPhotoNamesWithoutChangingStoredData() {
        val existing = PlaceEntry("p1", "Место", "", 1, photoFileNames = listOf("photo.jpg"))
        assertTrue(store.updatePlaces { listOf(existing) } is PlaceUpdateResult.Updated)
        for (invalid in listOf(".", "..", "../photo.jpg", "sub/photo.jpg", "sub\\photo.jpg", "", "a\u0000.jpg")) {
            assertFalse(isSafeLocalPhotoName(invalid))
            assertTrue(store.updatePlaces { listOf(existing.copy(photoFileNames = listOf(invalid))) } is PlaceUpdateResult.Rejected)
            assertEquals(listOf(existing), store.places())
            val storage = InternalPlacePhotoStorage(context)
            assertFalse(storage.delete(invalid))
            assertTrue(runCatching { storage.file(invalid) }.isFailure)
        }
        assertTrue(isSafeLocalPhotoName("photo.jpg"))
    }

    @Test
    fun failedDiskCommitCannotAuthorizePhotoDeletionEvenWhenMemoryChanged() = runBlocking {
        val existing = PlaceEntry("p1", "Место", "", 1, photoFileNames = listOf("photo.jpg"))
        assertTrue(store.updatePlaces { listOf(existing) } is PlaceUpdateResult.Updated)
        val actual = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val failing = object : SharedPreferences by actual {
            override fun edit(): SharedPreferences.Editor {
                val delegate = actual.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        // Model Android's memory update preceding a failed disk write.
                        delegate.apply()
                        return false
                    }
                }
            }
        }
        val failingStore = LocalStore(failing)
        val repo = LocalPlaceRepository(failingStore, photoStorage)
        assertTrue(repo.deletePlace(existing.id).isFailure)
        assertTrue(photoStorage.deleted.isEmpty())
        assertTrue(failingStore.places().isEmpty())
    }

    @Test
    fun exceptionAfterMetadataWriteDoesNotDeleteNewlyReferencedPhoto() = runBlocking {
        val actual = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val throwing = object : SharedPreferences by actual {
            override fun edit(): SharedPreferences.Editor {
                val delegate = actual.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        delegate.apply()
                        throw IllegalStateException("Injected write exception")
                    }
                }
            }
        }
        val repo = LocalPlaceRepository(LocalStore(throwing), photoStorage)
        val draft = PlaceDraft(null, "Место", "", PlaceCategory.OTHER, null, null, null, emptyList(), false)
        val result = repo.savePlace(draft, listOf(Uri.parse("content://test/new")))
        assertTrue(result.isFailure)
        assertEquals(listOf("picked-new.jpg"), store.places().single().photoFileNames)
        assertTrue(photoStorage.deleted.isEmpty())
    }

    private class FakePlacePhotoStorage : PlacePhotoStorage {
        val deleted = mutableSetOf<String>()
        var deleteSucceeds = true
        override suspend fun copyFrom(uri: Uri): String = "picked-${uri.lastPathSegment}.jpg"
        override fun delete(fileName: String): Boolean {
            if (deleteSucceeds) deleted += fileName
            return deleteSucceeds
        }
        override fun file(fileName: String): File = File("/private/$fileName")
    }
}
