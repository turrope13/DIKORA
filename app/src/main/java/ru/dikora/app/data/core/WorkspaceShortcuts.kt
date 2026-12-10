package ru.dikora.app.data.core

import android.content.Context

enum class WorkspaceShortcut(val label: String) {
    PLANNER("Планировщик"), FIELD("Полевой режим"), AI("Помощник ИИ"),
    SEARCH("Поиск"), MAP("Места"), GEAR("Снаряжение"), SAFETY("Безопасность"),
    KNOWLEDGE("Энциклопедия"), WEATHER("Погода"), OFFLINE("Офлайн-центр")
}

val defaultWorkspaceShortcuts = listOf(WorkspaceShortcut.PLANNER, WorkspaceShortcut.FIELD, WorkspaceShortcut.AI, WorkspaceShortcut.SEARCH)

fun decodeWorkspaceShortcuts(raw: String?): List<WorkspaceShortcut> =
    raw?.split(",")?.mapNotNull { name -> WorkspaceShortcut.entries.firstOrNull { it.name == name } }
        ?.distinct()?.take(6)?.takeIf { it.isNotEmpty() } ?: defaultWorkspaceShortcuts

class WorkspaceShortcutStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dikora_workspace_v1", Context.MODE_PRIVATE)
    fun load(): List<WorkspaceShortcut> = decodeWorkspaceShortcuts(prefs.getString("shortcuts", null))
    fun save(values: List<WorkspaceShortcut>): Boolean {
        require(values.isNotEmpty() && values.size <= 6 && values.distinct().size == values.size)
        return prefs.edit().putString("shortcuts", values.joinToString(",") { it.name }).commit()
    }
}
