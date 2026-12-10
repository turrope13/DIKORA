package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.planner.PlannerTripLink
import ru.dikora.app.data.planner.PlannerTripLinkType

class TripLinkIntegrityTest {
    private val safety = PlannerTripLink("p", PlannerTripLinkType.SAFETY_PLAN, "s")
    private val article = PlannerTripLink("p", PlannerTripLinkType.KNOWLEDGE_ARTICLE, "a")
    @Test fun unavailableSourcesAreNotEmpty() {
        val report = inspectTripLinks(listOf(safety, article), null, emptyList(), null, null)
        assertNull(report.missingOwners)
        assertEquals(1, report.missingSafetyTargets!!)
        assertNull(report.missingKnowledgeTargets)
        assertNull(report.inactiveKnowledgeTargets)
    }
    @Test fun duplicateTargetsAreAmbiguousNotMissing() {
        val report = inspectTripLinks(listOf(safety, article), listOf("p", "p"), listOf("s", "s"), listOf("a", "a"), setOf("a"))
        assertEquals(2, report.ambiguousOwners!!)
        assertEquals(1, report.ambiguousSafetyTargets!!)
        assertEquals(1, report.ambiguousKnowledgeTargets!!)
        assertEquals(0, report.missingOwners!!)
        assertEquals(0, report.inactiveKnowledgeTargets!!)
    }
    @Test fun duplicateLinksAndExclusiveConflictsAreDistinct() {
        val report = inspectTripLinks(listOf(safety, safety, safety.copy(targetId = "s2")), listOf("p"), listOf("s", "s2"), emptyList(), emptySet())
        assertEquals(2, report.links)
        assertEquals(1, report.duplicateLinks)
        assertEquals(1, report.conflictingSafetyOwners)
    }
    @Test fun inactiveArticleIsNotMissing() {
        val report = inspectTripLinks(listOf(article), listOf("p"), emptyList(), listOf("a"), setOf("a"))
        assertEquals(0, report.missingKnowledgeTargets!!)
        assertEquals(1, report.inactiveKnowledgeTargets!!)
    }
}
