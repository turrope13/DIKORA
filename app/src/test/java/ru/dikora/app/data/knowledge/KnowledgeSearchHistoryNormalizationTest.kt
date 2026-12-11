package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeSearchHistoryNormalizationTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    @Before fun reset() {
        context.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE).edit().clear().commit()
    }
    @Test fun spacesAndCaseDoNotCreateDuplicateQueries() {
        val store = KnowledgeSearchHistoryStore(context)
        store.remember("Лес\u00a0  России").getOrThrow()
        assertEquals(listOf("лес России"), store.remember("лес России").getOrThrow())
        assertEquals(listOf("лес России"), store.load().getOrThrow())
    }
    @Test fun oversizedQueryDoesNotReplaceExistingHistory() {
        val store = KnowledgeSearchHistoryStore(context)
        store.remember("Лес").getOrThrow()
        assertTrue(store.remember("x".repeat(8193)).isFailure)
        assertEquals(listOf("Лес"), store.load().getOrThrow())
    }

    @Test fun oversizedOrOverfullDocumentRemainsUntouched() {
        val prefs = context.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE)
        val store = KnowledgeSearchHistoryStore(context)
        for (raw in listOf("x".repeat(10000), org.json.JSONArray((1..9).map { "query$it" }).toString())) {
            prefs.edit().putString("queries_v1", raw).commit()
            assertTrue(store.load().isFailure)
            assertTrue(store.remember("Лес").isFailure)
            assertTrue(store.clear().isFailure)
            assertEquals(raw, prefs.getString("queries_v1", null))
        }
    }

    @Test fun exclusiveAdmissionBlocksHistoryWritesButAllowsReads() {
        val store = KnowledgeSearchHistoryStore(context)
        store.remember("Лес").getOrThrow()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(store.remember("Озеро").isFailure)
            assertTrue(store.clear().isFailure)
            assertEquals(listOf("Лес"), store.load().getOrThrow())
        }
        assertEquals(listOf("Озеро", "Лес"), store.remember("Озеро").getOrThrow())
    }

    @Test fun historyLimitRetainsMostRecentQueries() {
        val store = KnowledgeSearchHistoryStore(context)
        repeat(10) { store.remember("Запрос $it").getOrThrow() }
        assertEquals((9 downTo 2).map { "Запрос $it" }, store.load().getOrThrow())
    }
}
