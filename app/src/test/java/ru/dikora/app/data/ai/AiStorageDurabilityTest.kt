package ru.dikora.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiStorageDurabilityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun freshPrefs() = context.getSharedPreferences("ai_storage_durability_test", Context.MODE_PRIVATE).also {
        it.edit().clear().commit()
    }

    @Test fun historyClearRequiresConfirmedCommitEvenWhenMemoryChanges() {
        val actual = freshPrefs()
        val normal = SharedPreferencesAiStorage(actual)
        assertTrue(normal.update { it.copy(conversations = listOf(AiConversation())) } is AiWriteResult.Saved)
        val failing = object : SharedPreferences by actual {
            override fun edit(): SharedPreferences.Editor {
                val delegate = actual.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        delegate.apply()
                        return false
                    }
                }
            }
        }
        assertTrue(SharedPreferencesAiStorage(failing).clearHistory() is AiWriteResult.Failure)
        assertTrue((normal.load() as AiLoadResult.Success).snapshot.conversations.isEmpty())
    }

    @Test fun malformedConsentAndProviderSettingsNeverBecomeImplicitConsent() {
        val prefs = freshPrefs()
        val store = SharedPreferencesAiStorage(prefs)
        assertTrue(store.update { it } is AiWriteResult.Saved)
        val key = SharedPreferencesAiStorage.SNAPSHOT_KEY
        val valid = requireNotNull(prefs.getString(key, null))
        for ((field, value) in listOf("isCloudConsentGranted" to "true", "downloadOverWifiOnly" to "false",
            "providerMode" to "unknown", "userCloudApiKey" to 123)) {
            val root = JSONObject(valid)
            root.getJSONObject("preferences").put(field, value)
            val bad = root.toString()
            prefs.edit().putString(key, bad).commit()
            assertTrue(field, store.load() is AiLoadResult.Failure)
            assertTrue(store.clearHistory() is AiWriteResult.Failure)
            assertEquals(bad, prefs.getString(key, null))
        }
        val invalidVersion = JSONObject(valid).put("schemaVersion", 1.5).toString()
        prefs.edit().putString(key, invalidVersion).commit()
        assertTrue(store.load() is AiLoadResult.Failure)
        val legacy = JSONObject(valid).apply {
            getJSONObject("preferences").apply {
                remove("isCloudConsentGranted")
                remove("downloadOverWifiOnly")
                remove("providerMode")
                remove("userCloudApiKey")
                remove("selectedModelId")
            }
        }
        prefs.edit().putString(key, legacy.toString()).commit()
        val loaded = (store.load() as AiLoadResult.Success).snapshot.preferences
        assertFalse(loaded.isCloudConsentGranted)
        assertTrue(loaded.downloadOverWifiOnly)
    }
}
