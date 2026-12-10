package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.ai.*
import ru.dikora.app.data.community.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.weather.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreExtendedStoreBarrierTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun weatherAndSafetyRejectBeforeTransform() {
        val weather = SharedPreferencesWeatherStorage(context)
        val safety = SharedPreferencesSafetyStorage(context)
        val w = weather.load()
        val s = safety.load()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(weather.update { throw AssertionError("transform") } is WeatherWriteResult.Failure)
            assertTrue(safety.update { throw AssertionError("transform") } is SafetyWriteResult.Failure)
            assertEquals(w, weather.load())
            assertEquals(s, safety.load())
        }
        assertTrue(weather.update { it } is WeatherWriteResult.Updated)
        assertTrue(safety.update { it } is SafetyWriteResult.Success)
    }

    @Test fun communityAndAiRejectBeforeTransform() {
        val community = SharedPreferencesCommunityStorage(context)
        val ai = SharedPreferencesAiStorage(context)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(community.update { throw AssertionError("transform") } is CommunityWriteResult.Failure)
            assertTrue(ai.update { throw AssertionError("transform") } is AiWriteResult.Failure)
            assertTrue(ai.clearHistory() is AiWriteResult.Failure)
        }
    }

    @Test fun knowledgePersonalAndCollectionsRejectBeforeTransform() {
        val personal = SharedPreferencesKnowledgePersonalStorage(context)
        val collections = SharedPreferencesKnowledgeCollectionStorage(context)
        val before = personal.load()
        val collectionBefore = collections.load()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(personal.update { throw AssertionError("transform") } is KnowledgeWriteResult.Failure)
            assertTrue(collections.update { throw AssertionError("transform") } is CollectionWriteResult.NotWritten)
            assertEquals(before, personal.load())
            assertEquals(collectionBefore, collections.load())
        }
    }
}
