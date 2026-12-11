package ru.dikora.app.data.planner

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerTripLinksStoreTest {
    private lateinit var context: Context
    private lateinit var store: PlannerTripLinksStore
    private lateinit var prefs: android.content.SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = context.getSharedPreferences(PlannerTripLinksStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = PlannerTripLinksStore(context)
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test
    fun concurrentStoresKeepAllIndependentSafetyAndKnowledgeLinks() = runBlocking {
        val expected = (1..16).map { index ->
            PlannerTripLink(
                "plan-${index % 2}",
                if (index <= 2) PlannerTripLinkType.SAFETY_PLAN else PlannerTripLinkType.KNOWLEDGE_ARTICLE,
                "target-$index"
            )
        }
        val results = expected.flatMap { link ->
            List(2) {
                async(Dispatchers.IO) {
                    PlannerTripLinksStore(context).setLinked(link.planId, link.type, link.targetId, true)
                }
            }
        }.awaitAll()

        assertTrue(results.all { it is PlannerTripLinksWriteResult.Saved })
        val reopened = (PlannerTripLinksStore(context).load() as PlannerTripLinksLoadResult.Success).links
        assertEquals(expected.size, reopened.size)
        assertEquals(expected.toSet(), reopened.toSet())
    }

    @Test
    fun safetyReplacementAndKnowledgeDeduplicationRemainIsolatedByPlan() {
        val safety = PlannerTripLinkType.SAFETY_PLAN
        val knowledge = PlannerTripLinkType.KNOWLEDGE_ARTICLE
        fun link(plan: String, type: PlannerTripLinkType, target: String) {
            assertTrue(store.setLinked(plan, type, target, true) is PlannerTripLinksWriteResult.Saved)
        }
        link("a", safety, "old")
        link("b", safety, "old")
        link("a", knowledge, "article")
        link("a", knowledge, "article")
        link("a", safety, "new")
        val reopened = PlannerTripLinksStore(context)
        val links = (reopened.load() as PlannerTripLinksLoadResult.Success).links
        assertEquals(setOf(
            PlannerTripLink("a", safety, "new"),
            PlannerTripLink("b", safety, "old"),
            PlannerTripLink("a", knowledge, "article")
        ), links.toSet())
        assertEquals(3, links.size)
        assertTrue(reopened.setLinked("a", knowledge, "article", false) is PlannerTripLinksWriteResult.Saved)
        assertEquals(links.filterNot { it.type == knowledge }, (store.load() as PlannerTripLinksLoadResult.Success).links)
    }

    @Test
    fun corruptedDocumentIsNotOverwrittenByLinkOrUnlink() {
        val damaged = "{broken"
        prefs.edit().putString(PlannerTripLinksStore.KEY_LINKS, damaged).commit()
        assertTrue(store.load() is PlannerTripLinksLoadResult.Failure)
        for (linked in listOf(true, false)) {
            assertTrue(store.setLinked("a", PlannerTripLinkType.SAFETY_PLAN, "target", linked) is PlannerTripLinksWriteResult.Failure)
            assertEquals(damaged, prefs.getString(PlannerTripLinksStore.KEY_LINKS, null))
        }
    }

    @Test
    fun coercedSchemaVersionsAreRejectedAndPreserved() {
        for (raw in listOf("""{"schemaVersion":"1","links":[]}""", """{"schemaVersion":1.5,"links":[]}""")) {
            prefs.edit().putString(PlannerTripLinksStore.KEY_LINKS, raw).commit()
            assertTrue(store.load() is PlannerTripLinksLoadResult.Failure)
            assertTrue(store.setLinked("plan", PlannerTripLinkType.KNOWLEDGE_ARTICLE, "article", true) is PlannerTripLinksWriteResult.Failure)
            assertEquals(raw, prefs.getString(PlannerTripLinksStore.KEY_LINKS, null))
        }
    }

    @Test
    fun invalidIdsDoNotCreateDocument() {
        assertTrue(store.setLinked("", PlannerTripLinkType.KNOWLEDGE_ARTICLE, "article", true) is PlannerTripLinksWriteResult.Failure)
        assertTrue(store.setLinked("plan", PlannerTripLinkType.SAFETY_PLAN, "x".repeat(121), true) is PlannerTripLinksWriteResult.Failure)
        assertEquals(PlannerTripLinksLoadResult.Success(emptyList()), store.load())
        assertTrue(!prefs.contains(PlannerTripLinksStore.KEY_LINKS))
    }
}
