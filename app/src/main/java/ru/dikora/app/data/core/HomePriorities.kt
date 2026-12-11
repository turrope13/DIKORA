package ru.dikora.app.data.core

enum class HomeAction {
    CHECK_RETURN, CHECK_RETURN_APPROACHING, CHECK_RETURN_TIME_MISSING, CHECK_SAFETY_SOURCE, CHECK_JOURNAL_SOURCE, RESOLVE_ACTIVE_OUTINGS,
    RESUME_OUTING, PREPARE_TRIP, OPEN_TODAY_PLAN, OPEN_NEXT_PLAN, CREATE_PLAN
}

data class HomeContext(
    val health: WorkspaceHealth,
    val overdueCount: Int?,
    val activeOutingIds: List<String>,
    val incompletePlanIds: List<String>,
    val todayPlanIds: List<String>,
    val nextPlanId: String?,
    val approachingReturns: Int? = 0,
    val missingReturnTimes: Int? = 0
)

data class HomePriority(val action: HomeAction, val targetId: String? = null, val count: Int? = null)

fun prioritizeHome(context: HomeContext): List<HomePriority> = buildList {
    val health = context.health
    if (health.state(WorkspaceModule.SAFETY) in setOf(WorkspaceState.UNAVAILABLE, WorkspaceState.DEGRADED) ||
        (health.canUse(WorkspaceModule.SAFETY) && (context.overdueCount == null || context.overdueCount < 0))) {
        add(HomePriority(HomeAction.CHECK_SAFETY_SOURCE))
    } else if (health.canUse(WorkspaceModule.SAFETY)) {
        fun safetyAction(action: HomeAction, count: Int?) {
            if (count != null && count > 0) add(HomePriority(action, count = count))
        }
        safetyAction(HomeAction.CHECK_RETURN, context.overdueCount)
        safetyAction(HomeAction.CHECK_RETURN_APPROACHING, context.approachingReturns)
        safetyAction(HomeAction.CHECK_RETURN_TIME_MISSING, context.missingReturnTimes)
        if (context.approachingReturns == null || context.approachingReturns < 0 ||
            context.missingReturnTimes == null || context.missingReturnTimes < 0) {
            add(HomePriority(HomeAction.CHECK_SAFETY_SOURCE))
        }
    }
    if (health.state(WorkspaceModule.JOURNAL) in setOf(WorkspaceState.UNAVAILABLE, WorkspaceState.DEGRADED) ||
        (health.canUse(WorkspaceModule.JOURNAL) &&
            (context.activeOutingIds.any { it.isBlank() } ||
                context.activeOutingIds.size != context.activeOutingIds.distinct().size))) {
        add(HomePriority(HomeAction.CHECK_JOURNAL_SOURCE))
    } else if (health.canUse(WorkspaceModule.JOURNAL)) {
        val active = context.activeOutingIds.distinct()
        if (active.size > 1) add(HomePriority(HomeAction.RESOLVE_ACTIVE_OUTINGS, count = active.size))
        else active.singleOrNull()?.let { add(HomePriority(HomeAction.RESUME_OUTING, it)) }
    }
    if (health.canUse(WorkspaceModule.PLANNER, WorkspaceModule.GEAR, WorkspaceModule.PREPARATION)) {
        val incomplete = context.incompletePlanIds.filter { it.isNotBlank() }.distinct()
        incomplete.firstOrNull()?.let { add(HomePriority(HomeAction.PREPARE_TRIP, it, incomplete.size)) }
    }
    if (health.canUse(WorkspaceModule.PLANNER)) {
        val today = context.todayPlanIds.filter { it.isNotBlank() }.distinct()
        val target = today.firstOrNull() ?: context.nextPlanId?.takeIf { it.isNotBlank() }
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
    activeIds.any { it.isBlank() } || activeIds.size > 1 -> HomeOutingMode.REVIEW
    activeIds.isNotEmpty() -> HomeOutingMode.RESUME
    else -> HomeOutingMode.CREATE
}
