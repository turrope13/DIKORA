package ru.dikora.app.data.core

enum class WorkspaceMode { SAFETY_REVIEW, ACTIVE_OUTING, PREPARATION, PLANNING, EXPLORE, UNKNOWN }

data class WorkspaceContext(val mode: WorkspaceMode, val shortcuts: List<WorkspaceShortcut>)

fun deriveWorkspaceContext(safetyKnown: Boolean, overdue: Int?, journalKnown: Boolean, active: Int, plannerKnown: Boolean, hasPlan: Boolean, incomplete: Boolean): WorkspaceContext {
    val mode = when {
        !safetyKnown || overdue == null || overdue != 0 -> WorkspaceMode.SAFETY_REVIEW
        !journalKnown || active !in 0..1 -> WorkspaceMode.UNKNOWN
        active == 1 -> WorkspaceMode.ACTIVE_OUTING
        !plannerKnown -> WorkspaceMode.UNKNOWN
        incomplete -> WorkspaceMode.PREPARATION
        hasPlan -> WorkspaceMode.PLANNING
        else -> WorkspaceMode.EXPLORE
    }
    val shortcuts = when (mode) {
        WorkspaceMode.SAFETY_REVIEW -> listOf(WorkspaceShortcut.SAFETY)
        WorkspaceMode.ACTIVE_OUTING -> listOf(WorkspaceShortcut.FIELD, WorkspaceShortcut.MAP, WorkspaceShortcut.SAFETY)
        WorkspaceMode.PREPARATION -> listOf(WorkspaceShortcut.PLANNER, WorkspaceShortcut.GEAR, WorkspaceShortcut.OFFLINE)
        WorkspaceMode.PLANNING -> listOf(WorkspaceShortcut.PLANNER, WorkspaceShortcut.WEATHER, WorkspaceShortcut.MAP)
        WorkspaceMode.EXPLORE -> listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.KNOWLEDGE, WorkspaceShortcut.PLANNER)
        WorkspaceMode.UNKNOWN -> emptyList()
    }
    return WorkspaceContext(mode, shortcuts)
}
