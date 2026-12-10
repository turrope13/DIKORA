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
            assertTrue(first.saveProfile(profile.copy(avatarFileName = name)) is CommunityWriteResult.Saved)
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
