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
    @Test fun sharedSafetyTargetIsSeparateFromMultipleTargetsPerOwner() {
        val report = inspectTripLinks(listOf(safety, safety, safety.copy(planId = "q")),
            listOf("p", "q"), listOf("s"), emptyList(), emptySet())
        assertEquals(1, report.sharedSafetyTargets)
        assertEquals(0, report.conflictingSafetyOwners)
        assertEquals(1, report.duplicateLinks)
        assertEquals(0, report.missingSafetyTargets)
    }

    @Test fun blankIdsCannotBeBothMissingAndAmbiguousOrInactive() {
        val bad = article.copy(planId = "", targetId = "")
        val report = inspectTripLinks(listOf(bad), listOf("", ""), emptyList(),
            listOf("", ""), setOf(""))
        assertEquals(1, report.invalidIdentityLinks)
        assertEquals(1, report.missingOwners)
        assertEquals(1, report.missingKnowledgeTargets)
        assertEquals(0, report.ambiguousOwners)
        assertEquals(0, report.ambiguousKnowledgeTargets)
        assertEquals(0, report.inactiveKnowledgeTargets)
    }

    @Test fun invalidIdentityIsVisibleEvenWhenSourcesUnavailable() {
        val report = inspectTripLinks(listOf(safety.copy(planId = ""), safety.copy(targetId = "")),
            null, null, null, null)
        assertEquals(2, report.invalidIdentityLinks)
        assertNull(report.missingOwners)
        assertNull(report.missingSafetyTargets)
        assertEquals(0, report.sharedSafetyTargets)
    }

    @Test fun inactiveArticleIsNotMissing() {
        val report = inspectTripLinks(listOf(article), listOf("p"), emptyList(), listOf("a"), setOf("a"))
        assertEquals(0, report.missingKnowledgeTargets!!)
        assertEquals(1, report.inactiveKnowledgeTargets!!)
    }
}
