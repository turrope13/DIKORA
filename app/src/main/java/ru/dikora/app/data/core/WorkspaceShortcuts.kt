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

enum class WorkspaceDensity(val label: String, val minimumHeight: Int) {
    COMPACT("Компактный", 48), STANDARD("Стандартный", 56), COMFORT("Крупные кнопки", 76)
}
fun decodeWorkspaceDensity(raw: String?): WorkspaceDensity =
    WorkspaceDensity.entries.firstOrNull { it.name == raw } ?: WorkspaceDensity.STANDARD

class WorkspaceShortcutStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dikora_workspace_v1", Context.MODE_PRIVATE)
    fun load(): List<WorkspaceShortcut> = decodeWorkspaceShortcuts(prefs.getString("shortcuts", null))
    fun loadDensity(): WorkspaceDensity = decodeWorkspaceDensity(prefs.getString("density", null))
    fun save(values: List<WorkspaceShortcut>, density: WorkspaceDensity = loadDensity()): Boolean {
        require(values.isNotEmpty() && values.size <= 6 && values.distinct().size == values.size)
        return prefs.edit().putString("shortcuts", values.joinToString(",") { it.name }).putString("density", density.name).commit()
    }
}

enum class WorkspacePreset(val label: String, val shortcuts: List<WorkspaceShortcut>) {
    GENERAL("Универсальный", defaultWorkspaceShortcuts),
    FISHING("Рыбалка", listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.WEATHER, WorkspaceShortcut.GEAR, WorkspaceShortcut.FIELD, WorkspaceShortcut.PLANNER, WorkspaceShortcut.KNOWLEDGE)),
    HUNTING("Охота", listOf(WorkspaceShortcut.SAFETY, WorkspaceShortcut.MAP, WorkspaceShortcut.GEAR, WorkspaceShortcut.WEATHER, WorkspaceShortcut.FIELD, WorkspaceShortcut.KNOWLEDGE)),
    TRAVEL("Путешествие", listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.PLANNER, WorkspaceShortcut.OFFLINE, WorkspaceShortcut.WEATHER, WorkspaceShortcut.SAFETY)),
    EXPEDITION("Экспедиция", listOf(WorkspaceShortcut.PLANNER, WorkspaceShortcut.FIELD, WorkspaceShortcut.SAFETY, WorkspaceShortcut.GEAR, WorkspaceShortcut.OFFLINE, WorkspaceShortcut.MAP))
}
