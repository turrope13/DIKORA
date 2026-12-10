package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
    @Test fun historyLimitRetainsMostRecentQueries() {
        val store = KnowledgeSearchHistoryStore(context)
        repeat(10) { store.remember("Запрос $it").getOrThrow() }
        assertEquals((9 downTo 2).map { "Запрос $it" }, store.load().getOrThrow())
    }
}
