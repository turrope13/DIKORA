package ru.dikora.app.ui.screens

import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerGearPreparationKey
import ru.dikora.app.data.planner.PlannerGearPreparationState
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.resolvePlannerGearReferences
import ru.dikora.app.data.planner.visiblePlannerOutings
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

enum class PlannerWorkspaceSection(val label: String) {
    UPCOMING("Ближайшие"),
    ALL("Все планы"),
    CALENDAR("Календарь"),
    PREPARATION("Подготовка"),
    COMPLETED("Завершённые"),
    CANCELLED("Отменённые"),
    FAVORITES("Избранное")
}

internal enum class PlannerPlanSort(val label: String) {
    DATE("По дате"), TITLE("По названию"), UPDATED("По изменению")
}

internal enum class PlannerPeriod(val label: String) {
    ANY("Любой период"), TODAY("Сегодня"), NEXT_7_DAYS("7 дней"), NEXT_30_DAYS("30 дней"), THIS_MONTH("Этот месяц"), PAST("Прошедшие")
}

internal data class PlannerPreparationProgress(
    val completedTasks: Int,
    val totalTasks: Int,
    val completedRequiredItems: Int,
    val totalRequiredItems: Int,
    val checkedGear: Int,
    val packedGear: Int,
    val selectedGear: Int,
    val missingGearCount: Int = 0,
    val unresolvedKitCount: Int = 0,
    val invalidChecklistCount: Int = 0
) {
    val completedWork: Int get() = completedTasks + completedRequiredItems + checkedGear + packedGear
    val totalWork: Int get() = totalTasks + totalRequiredItems + selectedGear * 2
    val fraction: Float get() = if (totalWork == 0 || unresolvedKitCount > 0 || invalidChecklistCount > 0) 0f else (completedWork.toFloat() / totalWork).coerceIn(0f, 1f)
    val percent: Int? get() = if (totalWork == 0 || unresolvedKitCount > 0 || invalidChecklistCount > 0) null
        else (completedWork.toLong() * 100 / totalWork).toInt().coerceIn(0, 100)
    val hasIncomplete: Boolean get() = completedWork < totalWork || missingGearCount > 0 || unresolvedKitCount > 0 || invalidChecklistCount > 0
}

/** Only fully evaluable plans contribute; unknown and empty checklists are not zero or 100%. */
internal fun averagePlannerPreparationProgress(progress: List<PlannerPreparationProgress>): Int? =
    progress.mapNotNull { it.percent }.takeIf { it.isNotEmpty() }?.average()?.toInt()

internal fun plannerPreparationProgress(
    plan: PlannerPlan,
    kits: List<GearKit>,
    items: List<GearItem>,
    states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>
): PlannerPreparationProgress {
    val validChecklist = plan.checklist.groupBy { it.id }.values.mapNotNull { rows ->
        rows.singleOrNull()?.takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
    }
    val checklistTasks = validChecklist.filter { it.kind == PlannerChecklistKind.TASK }
    val requiredItems = validChecklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val references = resolvePlannerGearReferences(plan, kits, items.map { it.id })
    val selectedIds = references.expectedIds + states.filterKeys { it.planId == plan.id }
        .filterValues { it.isSelected }.keys.map { it.gearItemId }
    val stockedIds = items.filter { it.quantity > 0 }.mapTo(hashSetOf()) { it.id }
    val available = selectedIds.intersect(references.availableIds).intersect(stockedIds)
    val packed = available.count { states[PlannerGearPreparationKey(plan.id, it)]?.isPacked == true }
    val checked = available.count { states[PlannerGearPreparationKey(plan.id, it)]?.isChecked == true }
    return PlannerPreparationProgress(
        completedTasks = checklistTasks.count { it.isCompleted },
        totalTasks = checklistTasks.size,
        completedRequiredItems = requiredItems.count { it.isCompleted },
        totalRequiredItems = requiredItems.size,
        checkedGear = checked,
        packedGear = packed,
        selectedGear = selectedIds.size,
        missingGearCount = selectedIds.size - available.size,
        unresolvedKitCount = references.unresolvedKitIds.size,
        invalidChecklistCount = plan.checklist.size - validChecklist.size
    )
}

internal fun plannerMatchesPeriod(plan: PlannerPlan, period: PlannerPeriod, today: LocalDate, zoneId: ZoneId): Boolean {
    val day = Instant.ofEpochMilli(plan.startsAt).atZone(zoneId).toLocalDate()
    return when (period) {
        PlannerPeriod.ANY -> true
        PlannerPeriod.TODAY -> day == today
        PlannerPeriod.NEXT_7_DAYS -> day >= today && day <= today.plusDays(6)
        PlannerPeriod.NEXT_30_DAYS -> day >= today && day <= today.plusDays(29)
        PlannerPeriod.THIS_MONTH -> YearMonth.from(day) == YearMonth.from(today)
        PlannerPeriod.PAST -> day < today
    }
}

internal fun plannerMatchesQuery(plan: PlannerPlan, placeName: String?, query: String): Boolean {
    val normalized = query.trim().lowercase(Locale.ROOT)
    if (normalized.isBlank()) return true
    return listOf(plan.title, placeName.orEmpty(), plan.notes, plan.goals)
        .any { normalized in it.lowercase(Locale.ROOT) }
}

internal fun plannerFactualOutingCount(plan: PlannerPlan, liveOutings: List<PlannerOutingSummary>): Int =
    visiblePlannerOutings(plan, liveOutings).distinctBy { it.id }.size
