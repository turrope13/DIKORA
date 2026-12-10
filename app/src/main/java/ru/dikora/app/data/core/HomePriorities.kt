package ru.dikora.app.data.core

enum class HomeAction {
    CHECK_RETURN, CHECK_SAFETY_SOURCE, CHECK_JOURNAL_SOURCE, RESOLVE_ACTIVE_OUTINGS,
    RESUME_OUTING, PREPARE_TRIP, OPEN_TODAY_PLAN, OPEN_NEXT_PLAN, CREATE_PLAN
}

data class HomeContext(
    val health: WorkspaceHealth,
    val overdueCount: Int?,
    val activeOutingIds: List<String>,
    val incompletePlanIds: List<String>,
    val todayPlanIds: List<String>,
    val nextPlanId: String?
)

data class HomePriority(val action: HomeAction, val targetId: String? = null, val count: Int? = null)

fun prioritizeHome(context: HomeContext): List<HomePriority> = buildList {
    val health = context.health
    if (health.state(WorkspaceModule.SAFETY) == WorkspaceState.UNAVAILABLE) {
        add(HomePriority(HomeAction.CHECK_SAFETY_SOURCE))
    } else if (health.canUse(WorkspaceModule.SAFETY) && (context.overdueCount ?: 0) > 0) {
        add(HomePriority(HomeAction.CHECK_RETURN, count = context.overdueCount))
    }
    if (health.state(WorkspaceModule.JOURNAL) == WorkspaceState.UNAVAILABLE) {
        add(HomePriority(HomeAction.CHECK_JOURNAL_SOURCE))
    } else if (health.canUse(WorkspaceModule.JOURNAL)) {
        val active = context.activeOutingIds.distinct()
        if (active.size > 1) add(HomePriority(HomeAction.RESOLVE_ACTIVE_OUTINGS, count = active.size))
        else active.singleOrNull()?.let { add(HomePriority(HomeAction.RESUME_OUTING, it)) }
    }
    if (health.canUse(WorkspaceModule.PLANNER, WorkspaceModule.GEAR, WorkspaceModule.PREPARATION)) {
        val incomplete = context.incompletePlanIds.distinct()
        incomplete.firstOrNull()?.let { add(HomePriority(HomeAction.PREPARE_TRIP, it, incomplete.size)) }
    }
    if (health.canUse(WorkspaceModule.PLANNER)) {
        val today = context.todayPlanIds.distinct()
        val target = today.firstOrNull() ?: context.nextPlanId
        if (target != null && none { it.targetId == target && it.action == HomeAction.PREPARE_TRIP }) {
            add(HomePriority(if (today.isNotEmpty()) HomeAction.OPEN_TODAY_PLAN else HomeAction.OPEN_NEXT_PLAN, target))
        } else if (target == null && context.incompletePlanIds.isEmpty()) {
            add(HomePriority(HomeAction.CREATE_PLAN))
        }
    }
}

/** Only a confirmed empty journal permits starting a new outing from Home. */
enum class HomeOutingMode { LOADING, REVIEW, RESUME, CREATE }

fun homeOutingMode(state: WorkspaceState, activeIds: List<String>): HomeOutingMode = when {
    state == WorkspaceState.LOADING -> HomeOutingMode.LOADING
    state != WorkspaceState.READY -> HomeOutingMode.REVIEW
    activeIds.distinct().size > 1 -> HomeOutingMode.REVIEW
    activeIds.isNotEmpty() -> HomeOutingMode.RESUME
    else -> HomeOutingMode.CREATE
}
