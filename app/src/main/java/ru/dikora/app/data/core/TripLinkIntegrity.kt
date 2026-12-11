package ru.dikora.app.data.core

import ru.dikora.app.data.planner.PlannerTripLink
import ru.dikora.app.data.planner.PlannerTripLinkType

data class TripLinkIntegrity(
    val links: Int,
    val missingOwners: Int?,
    val missingSafetyTargets: Int?,
    val missingKnowledgeTargets: Int?,
    val inactiveKnowledgeTargets: Int?,
    val ambiguousOwners: Int?,
    val ambiguousSafetyTargets: Int?,
    val ambiguousKnowledgeTargets: Int?,
    val duplicateLinks: Int,
    val conflictingSafetyOwners: Int,
    val sharedSafetyTargets: Int = 0,
    val invalidIdentityLinks: Int = 0
)

/** Null source means unreadable, never an empty set. Counts links, not unique target IDs. */
fun inspectTripLinks(links: List<PlannerTripLink>, planIds: Collection<String>?,
    safetyIds: Collection<String>?, knowledgeIds: Collection<String>?,
    inactiveKnowledgeIds: Set<String>?): TripLinkIntegrity {
    val distinct = links.distinct()
    val safety = distinct.filter { it.type == PlannerTripLinkType.SAFETY_PLAN }
    val knowledge = distinct.filter { it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE }
    val plans = planIds?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    val safetyCounts = safetyIds?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    val knowledgeCounts = knowledgeIds?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    return TripLinkIntegrity(distinct.size,
        plans?.let { counts -> distinct.count { it.planId.isBlank() || counts[it.planId] == null } },
        safetyCounts?.let { counts -> safety.count { it.targetId.isBlank() || counts[it.targetId] == null } },
        knowledgeCounts?.let { counts -> knowledge.count { it.targetId.isBlank() || counts[it.targetId] == null } },
        if (knowledgeCounts == null || inactiveKnowledgeIds == null) null else knowledge.count {
            it.targetId.isNotBlank() && knowledgeCounts[it.targetId] == 1 && it.targetId in inactiveKnowledgeIds
        },
        plans?.let { counts -> distinct.count { (counts[it.planId] ?: 0) > 1 } },
        safetyCounts?.let { counts -> safety.count { (counts[it.targetId] ?: 0) > 1 } },
        knowledgeCounts?.let { counts -> knowledge.count { (counts[it.targetId] ?: 0) > 1 } },
        links.size - distinct.size,
        safety.filter { it.planId.isNotBlank() }.groupBy { it.planId }.count { (_, rows) -> rows.size > 1 },
        safety.filter { it.planId.isNotBlank() && it.targetId.isNotBlank() }
            .groupBy { it.targetId }.count { (_, rows) -> rows.map { it.planId }.distinct().size > 1 },
        distinct.count { it.planId.isBlank() || it.targetId.isBlank() })
}
