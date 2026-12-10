package ru.dikora.app.data.planner

import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.journal.OutingKind
import java.util.Locale
import java.util.UUID

enum class PlannerTripType(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), REST("Отдых");

    fun toJournalKind(): OutingKind = when (this) {
        FISHING -> OutingKind.FISHING
        HUNTING -> OutingKind.HUNTING
        REST -> OutingKind.REST
    }
}

enum class PlannerStatus(val label: String) {
    DRAFT("Черновик"), PLANNED("Запланирована"), PREPARING("Подготовка"), IN_PROGRESS("В процессе"), COMPLETED("Завершена"), CANCELLED("Отменена")
}

enum class PlannerChecklistKind { TASK, REQUIRED_ITEM }

data class PlannerChecklistEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val kind: PlannerChecklistKind,
    val isCompleted: Boolean = false
)

data class PlannerPlan(
    val id: String,
    val title: String,
    val type: PlannerTripType,
    val startsAt: Long,
    val durationMinutes: Int,
    val placeId: String?,
    val notes: String,
    val goals: String,
    val status: PlannerStatus,
    val gearKitIds: List<String>,
    val checklist: List<PlannerChecklistEntry>,
    val linkedOutingIds: List<String>,
    val createdAt: Long,
    val updatedAt: Long
)

data class PlannerPlanDraft(
    val id: String? = null,
    val title: String,
    val type: PlannerTripType,
    val startsAt: Long,
    val durationMinutes: Int,
    val placeId: String?,
    val notes: String,
    val goals: String,
    val status: PlannerStatus,
    val gearKitIds: Set<String>,
    val checklist: List<PlannerChecklistEntry> = emptyList(),
    val expectedUpdatedAt: Long? = null
)

data class PlannerJournalLaunch(
    val planId: String,
    val title: String,
    val type: PlannerTripType,
    val placeId: String?,
    val placeName: String?,
    val goals: String = "",
    val notes: String = ""
)

data class PlannerOutingSummary(
    val id: String,
    val title: String,
    val startedAt: Long,
    val status: String,
    val finalComment: String? = null,
    val note: String? = null,
    val completedAt: Long? = null
)

sealed interface PlannerLoadResult {
    data class Success(val plans: List<PlannerPlan>) : PlannerLoadResult
    data class Failure(val message: String) : PlannerLoadResult
}

sealed interface PlannerUpdateResult {
    data class Updated(val plans: List<PlannerPlan>) : PlannerUpdateResult
    data class Rejected(val message: String) : PlannerUpdateResult
    data class WriteFailed(val message: String) : PlannerUpdateResult
}

fun filterPlannerPlans(
    plans: List<PlannerPlan>,
    type: PlannerTripType? = null,
    status: PlannerStatus? = null,
    now: Long = System.currentTimeMillis()
): Pair<List<PlannerPlan>, List<PlannerPlan>> {
    val filtered = plans.filter { (type == null || it.type == type) && (status == null || it.status == status) }
    val comparator = compareBy<PlannerPlan> { it.startsAt }.thenBy { it.title.lowercase(Locale.ROOT) }
    return filtered.filter { it.startsAt >= now }.sortedWith(comparator) to
        filtered.filter { it.startsAt < now }.sortedWith(comparator.reversed())
}

/** Link records can outlive deleted JOURNAL rows; only IDs present in the live journal are displayed. */
fun activePlannerGearItems(kit: GearKit, currentGearItems: List<GearItem>): List<GearItem> =
    currentGearItems.filter { item -> item.id in kit.itemIds }

fun visiblePlannerOutings(plan: PlannerPlan, liveOutings: List<PlannerOutingSummary>): List<PlannerOutingSummary> {
    val liveById = liveOutings.associateBy { it.id }
    return plan.linkedOutingIds.mapNotNull(liveById::get)
}

internal fun PlannerPlanDraft.toPlan(existing: PlannerPlan?, now: Long = System.currentTimeMillis()): PlannerPlan = PlannerPlan(
    id = existing?.id ?: UUID.randomUUID().toString(),
    title = title.trim(),
    type = type,
    startsAt = startsAt,
    durationMinutes = durationMinutes,
    placeId = placeId,
    notes = notes.trim(),
    goals = goals.trim(),
    status = status,
    gearKitIds = gearKitIds.distinct().toList(),
    checklist = checklist.toList(),
    linkedOutingIds = existing?.linkedOutingIds.orEmpty(),
    createdAt = existing?.createdAt ?: now,
    updatedAt = nextPlannerVersion(existing?.updatedAt, now)
)

internal fun nextPlannerVersion(previous: Long?, now: Long = System.currentTimeMillis()): Long {
    require(previous != Long.MAX_VALUE) { "Версия плана исчерпана." }
    return maxOf(now, previous?.plus(1L) ?: now)
}
