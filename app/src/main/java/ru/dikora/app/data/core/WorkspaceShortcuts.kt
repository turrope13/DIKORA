package ru.dikora.app.data.core

import ru.dikora.app.data.backup.withRestoreDocumentWrite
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

/** Editing preserves explicit order and never introduces a duplicate. */
fun moveWorkspaceShortcut(values: List<WorkspaceShortcut>, index: Int, offset: Int): List<WorkspaceShortcut> {
    if (index !in values.indices || offset !in listOf(-1, 1)) return values
    val target = index + offset
    if (target !in values.indices) return values
    return values.toMutableList().apply { add(target, removeAt(index)) }.toList()
}

fun workspaceShortcutColumns(widthDp: Float, fontScale: Float, density: WorkspaceDensity): Int {
    if (!widthDp.isFinite() || !fontScale.isFinite() || widthDp <= 0f || fontScale <= 0f ||
        fontScale >= 1.3f || density == WorkspaceDensity.COMFORT) return 1
    val effectiveWidth = widthDp / fontScale.coerceAtLeast(1f)
    return when {
        effectiveWidth >= 600f -> 3
        effectiveWidth >= 320f -> 2
        else -> 1
    }
}

/** Dialog content width, not the physical screen width. */
fun workspaceShortcutEditorStacked(widthDp: Float, fontScale: Float): Boolean =
    !widthDp.isFinite() || widthDp < 320f || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

/** User density is a minimum; large accessibility text takes precedence. */
fun workspaceShortcutMinimumHeight(density: WorkspaceDensity, fontScale: Float): Int =
    maxOf(density.minimumHeight, when {
        !fontScale.isFinite() || fontScale <= 0f || fontScale >= 2f -> 80
        fontScale >= 1.3f -> 64
        else -> 48
    })

enum class WorkspaceDensity(val label: String, val minimumHeight: Int) {
    COMPACT("Компактный", 48), STANDARD("Стандартный", 56), COMFORT("Крупные кнопки", 76)
}
fun decodeWorkspaceDensity(raw: String?): WorkspaceDensity =
    WorkspaceDensity.entries.firstOrNull { it.name == raw } ?: WorkspaceDensity.STANDARD

class WorkspaceShortcutStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dikora_workspace_v1", Context.MODE_PRIVATE)
    fun load(): List<WorkspaceShortcut> = decodeWorkspaceShortcuts(prefs.getString("shortcuts", null))
    fun loadDensity(): WorkspaceDensity = decodeWorkspaceDensity(prefs.getString("density", null))
    fun loadSettings(): Pair<List<WorkspaceShortcut>, WorkspaceDensity> {
        val snapshot = prefs.all
        return decodeWorkspaceShortcuts(snapshot["shortcuts"] as? String) to
            decodeWorkspaceDensity(snapshot["density"] as? String)
    }
    fun save(values: List<WorkspaceShortcut>, density: WorkspaceDensity = loadDensity()): Boolean = withRestoreDocumentWrite({ false }) {
        require(values.isNotEmpty() && values.size <= 6 && values.distinct().size == values.size)
        prefs.edit().putString("shortcuts", values.joinToString(",") { it.name }).putString("density", density.name).commit()
    }
}

enum class WorkspacePreset(val label: String, val shortcuts: List<WorkspaceShortcut>) {
    GENERAL("Универсальный", defaultWorkspaceShortcuts),
    FISHING("Рыбалка", listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.WEATHER, WorkspaceShortcut.GEAR, WorkspaceShortcut.FIELD, WorkspaceShortcut.PLANNER, WorkspaceShortcut.KNOWLEDGE)),
    HUNTING("Охота", listOf(WorkspaceShortcut.SAFETY, WorkspaceShortcut.MAP, WorkspaceShortcut.GEAR, WorkspaceShortcut.WEATHER, WorkspaceShortcut.FIELD, WorkspaceShortcut.KNOWLEDGE)),
    TRAVEL("Путешествие", listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.PLANNER, WorkspaceShortcut.OFFLINE, WorkspaceShortcut.WEATHER, WorkspaceShortcut.SAFETY)),
    EXPEDITION("Экспедиция", listOf(WorkspaceShortcut.PLANNER, WorkspaceShortcut.FIELD, WorkspaceShortcut.SAFETY, WorkspaceShortcut.GEAR, WorkspaceShortcut.OFFLINE, WorkspaceShortcut.MAP))
}
