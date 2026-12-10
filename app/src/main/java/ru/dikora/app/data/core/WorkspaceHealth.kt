package ru.dikora.app.data.core

enum class WorkspaceModule {
    JOURNAL, PLACES, GEAR, PLANNER, PREPARATION, VISITS, SAFETY, KNOWLEDGE, WEATHER, COMMUNITY, AI
}

enum class WorkspaceState { LOADING, READY, DEGRADED, UNAVAILABLE }

data class WorkspaceHealth(val states: Map<WorkspaceModule, WorkspaceState>) {
    fun state(module: WorkspaceModule): WorkspaceState = states[module] ?: WorkspaceState.LOADING
    val readyCount: Int get() = WorkspaceModule.entries.count { state(it) == WorkspaceState.READY }
    val loadingCount: Int get() = WorkspaceModule.entries.count { state(it) == WorkspaceState.LOADING }
    val attentionModules: List<WorkspaceModule> get() = WorkspaceModule.entries.filter {
        state(it) == WorkspaceState.DEGRADED || state(it) == WorkspaceState.UNAVAILABLE
    }
    fun canUse(vararg modules: WorkspaceModule): Boolean =
        modules.isNotEmpty() && modules.all { state(it) == WorkspaceState.READY }
}

fun workspaceState(loaded: Boolean, failed: Boolean, degraded: Boolean = false): WorkspaceState =
    when {
        failed -> WorkspaceState.UNAVAILABLE
        !loaded -> WorkspaceState.LOADING
        degraded -> WorkspaceState.DEGRADED
        else -> WorkspaceState.READY
    }
