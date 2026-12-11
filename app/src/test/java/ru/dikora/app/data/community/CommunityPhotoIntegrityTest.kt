package ru.dikora.app.data.community

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityPhotoIntegrityTest {
    @Test fun firstDraftCanBeSavedWithoutExplicitInitialization() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesCommunityStorage(context)
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        val draft = CommunityDraft(title = "First draft", body = "Local note")
        val result = repository.saveDraft(draft)
        assertTrue(result.toString(), result is CommunityWriteResult.Saved)
        val reopened = SharedPreferencesCommunityStorage(context)
        val persisted = (reopened.load() as CommunityLoadResult.Success).snapshot
        assertEquals(draft.id, persisted.drafts.single().id)
        val edited = repository.saveProfile(persisted.profile.copy(displayName = "Explorer"))
        assertTrue(edited.toString(), edited is CommunityWriteResult.Saved)
        val after = (reopened.load() as CommunityLoadResult.Success).snapshot
        assertEquals(persisted.profile.createdAt, after.profile.createdAt)
        assertEquals("Explorer", after.profile.displayName)
        assertEquals(persisted.drafts, after.drafts)
    }

    @Test fun stalePrivacyConfirmationCannotPrepareEditedDraft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesCommunityStorage(context)
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        val draft = CommunityDraft(title = "Test", body = "Original")
        val first = (repository.saveDraft(draft) as CommunityWriteResult.Saved).snapshot.drafts.single { it.id == draft.id }
        val edited = (repository.saveDraft(first.copy(body = "Edited")) as CommunityWriteResult.Saved).snapshot.drafts.single { it.id == draft.id }
        assertTrue(repository.markReady(draft.id, true, true, first.updatedAt) is CommunityWriteResult.Failure)
        assertEquals(edited, (repository.load() as CommunityLoadResult.Success).snapshot.drafts.single { it.id == draft.id })
    }

    @Test fun lowPrecisionCoordinatesRequireExplicitConfirmation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
        val draft = CommunityDraft(title = "Test", body = "55.12 37.12")
        val saved = (repository.saveDraft(draft) as CommunityWriteResult.Saved).snapshot.drafts.single { it.id == draft.id }
        assertTrue(repository.markReady(draft.id, false, false, saved.updatedAt) is CommunityWriteResult.Failure)
        assertTrue(repository.markReady(draft.id, false, true, saved.updatedAt) is CommunityWriteResult.Saved)
    }

    @Test fun persistedPreparedDraftUsesSamePrivacyRulesAsRepository() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesCommunityStorage(context)
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        val draft = CommunityDraft(title = "Test", body = "55.12 37.12")
        val saved = (repository.saveDraft(draft) as CommunityWriteResult.Saved).snapshot
        val prepared = saved.drafts.single { it.id == draft.id }.copy(
            status = CommunityDraftStatus.READY_FOR_PUBLICATION,
            visibility = CommunityVisibility.PREPARED
        )
        assertTrue(storage.update { it.copy(drafts = listOf(prepared)) } is CommunityWriteResult.Failure)
        assertEquals(saved, (storage.load() as CommunityLoadResult.Success).snapshot)
        val confirmed = prepared.copy(coordinateDisclosureConfirmed = true)
        assertTrue(storage.update { it.copy(drafts = listOf(confirmed)) } is CommunityWriteResult.Saved)
        assertEquals(confirmed, (storage.load() as CommunityLoadResult.Success).snapshot.drafts.single())
    }

    @Test fun malformedSchemaAndDirectoryDeletionAreRejected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesCommunityStorage(context)
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        assertTrue(repository.initialize() is CommunityWriteResult.Saved)
        val prefs = context.getSharedPreferences(SharedPreferencesCommunityStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = SharedPreferencesCommunityStorage.SNAPSHOT_KEY
        val raw = org.json.JSONObject(requireNotNull(prefs.getString(key, null))).put("schemaVersion", 1.5).toString()
        prefs.edit().putString(key, raw).commit()
        assertTrue(storage.load() is CommunityLoadResult.Failure)
        assertTrue(repository.initialize() is CommunityWriteResult.Failure)
        assertEquals(raw, prefs.getString(key, null))
        val photos = CommunityPhotoStore(context)
        val folder = photos.file(UUID.randomUUID().toString() + ".img")
        folder.parentFile?.mkdirs()
        assertTrue(folder.mkdirs())
        try {
            assertFalse(photos.delete(folder.name))
            assertTrue(folder.isDirectory)
        } finally { folder.delete() }
    }

    @Test fun avatarAndDraftShareFileUntilLastReferenceRemoved() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesCommunityStorage(context)
        val photos = CommunityPhotoStore(context)
        val first = CommunityRepository(storage, photos)
        val second = CommunityRepository(storage, photos)
        val name = "${UUID.randomUUID()}.img"
        val file = photos.file(name).apply { parentFile?.mkdirs(); writeText("fixture") }
        try {
            val profile = (first.load() as CommunityLoadResult.Success).snapshot.profile
            val draft = CommunityDraft(title = "Test", body = "Test", photoFileNames = listOf(name))
            val initialSave = first.saveProfile(profile.copy(avatarFileName = name))
            assertTrue(initialSave.toString(), initialSave is CommunityWriteResult.Saved)
            assertTrue(second.saveDraft(draft) is CommunityWriteResult.Saved)
            assertTrue(first.saveProfile(profile.copy(avatarFileName = null)) is CommunityWriteResult.Saved)
            assertTrue(file.exists())
            assertFalse(second.discardUnreferencedPhoto(name))
            assertTrue(second.deleteDraft(draft.id) is CommunityWriteResult.Saved)
            assertFalse(file.exists())
        } finally {
            file.delete()
        }
    }
}
