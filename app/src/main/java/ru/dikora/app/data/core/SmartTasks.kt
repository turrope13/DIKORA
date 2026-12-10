package ru.dikora.app.data.core

enum class SmartTaskKind { RETURN_CHECK, SAFETY_UNAVAILABLE, JOURNAL_UNAVAILABLE, ACTIVE_OUTINGS, PREPARATION, GEAR_REPAIR, GEAR_WORN, GEAR_UNAVAILABLE, PREPARATION_UNAVAILABLE }
data class SmartTask(val kind: SmartTaskKind, val count: Int? = null)
fun smartTasks(overdue: Int?, active: Int?, incomplete: Int?, repair: Int?, worn: Int?): List<SmartTask> = buildList {
    fun addCount(kind: SmartTaskKind, count: Int?) { if (count != null && count > 0) add(SmartTask(kind, count)) }
    if (overdue == null) add(SmartTask(SmartTaskKind.SAFETY_UNAVAILABLE))
    else addCount(SmartTaskKind.RETURN_CHECK, overdue)
    if (active == null) add(SmartTask(SmartTaskKind.JOURNAL_UNAVAILABLE))
    else addCount(SmartTaskKind.ACTIVE_OUTINGS, active)
    if (incomplete == null) add(SmartTask(SmartTaskKind.PREPARATION_UNAVAILABLE))
    else addCount(SmartTaskKind.PREPARATION, incomplete)
    if (repair == null || worn == null) add(SmartTask(SmartTaskKind.GEAR_UNAVAILABLE))
    addCount(SmartTaskKind.GEAR_REPAIR, repair)
    addCount(SmartTaskKind.GEAR_WORN, worn)
}
