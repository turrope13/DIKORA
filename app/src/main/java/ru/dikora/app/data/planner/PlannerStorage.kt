package ru.dikora.app.data.planner

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface PlannerStorage {
    fun load(): PlannerLoadResult
    fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult
}

/** Isolated offline document. It has no reads or writes to MAP, JOURNAL, GEAR, or Room. */
class SharedPreferencesPlannerStorage(context: Context) : PlannerStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): PlannerLoadResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return PlannerUpdateResult.Rejected("Локальная запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(STORAGE_LOCK) {
                val before = when (val loaded = loadUnsafe()) {
                    is PlannerLoadResult.Success -> loaded.plans
                    is PlannerLoadResult.Failure -> return@synchronized PlannerUpdateResult.Rejected(loaded.message)
                }
                val updated = try {
                    transform(before).also(::validate)
                } catch (error: Exception) {
                    return@synchronized PlannerUpdateResult.Rejected(error.message ?: "Изменение плана отклонено.")
                }
                try {
                    val json = JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
                    val committed = preferences.edit().putString(SNAPSHOT_KEY, json).commit()
                    val observed = loadUnsafe()
                    if (committed && observed is PlannerLoadResult.Success && observed.plans == updated) {
                        PlannerUpdateResult.Updated(updated)
                    } else if (committed) {
                        PlannerUpdateResult.WriteFailed("Сохранение PLANNER не подтверждено повторным чтением. Проверь данные перед повтором.")
                    } else {
                        PlannerUpdateResult.WriteFailed("Запись на диск не подтверждена. Проверь данные перед повтором.")
                    }
                } catch (error: Exception) {
                    PlannerUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить планы.")
                }
            }
        }
    }

    private fun loadUnsafe(): PlannerLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val plans = if (raw == null) emptyList() else {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    add(array.optJSONObject(index)?.toPlan() ?: throw JSONException("План №${index + 1} имеет неверный формат."))
                }
            }
        }
        validate(plans)
        PlannerLoadResult.Success(plans)
    } catch (error: Exception) {
        PlannerLoadResult.Failure("Не удалось прочитать локальные планы. Исходные данные не изменены. ${error.message ?: "Проверь хранилище Planner."}")
    }

    private fun JSONObject.toPlan(): PlannerPlan {
        val checklistArray = optJSONArray("checklist") ?: throw JSONException("В плане отсутствует чек-лист.")
        val kits = optJSONArray("gearKitIds") ?: throw JSONException("В плане отсутствует список комплектов.")
        val outings = optJSONArray("linkedOutingIds") ?: throw JSONException("В плане отсутствует список связей с выездами.")
        return PlannerPlan(
            id = requiredString("id"),
            title = requiredString("title"),
            type = enumValue("type"),
            startsAt = requiredLong("startsAt"),
            durationMinutes = requiredInt("durationMinutes"),
            placeId = optionalString("placeId"),
            notes = requiredString("notes", allowBlank = true),
            goals = requiredString("goals", allowBlank = true),
            status = enumValue("status"),
            gearKitIds = stringList(kits, "ID комплекта"),
            checklist = buildList {
                for (index in 0 until checklistArray.length()) {
                    val item = checklistArray.optJSONObject(index) ?: throw JSONException("Пункт чек-листа имеет неверный формат.")
                    if (!item.has("isCompleted") || item.opt("isCompleted") !is Boolean) throw JSONException("Статус пункта чек-листа повреждён.")
                    add(PlannerChecklistEntry(
                        id = item.requiredString("id"),
                        title = item.requiredString("title"),
                        kind = item.enumValue("kind"),
                        isCompleted = item.getBoolean("isCompleted")
                    ))
                }
            },
            linkedOutingIds = stringList(outings, "ID выезда"),
            createdAt = requiredLong("createdAt"),
            updatedAt = requiredLong("updatedAt")
        )
    }

    private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String): T = try {
        enumValueOf(requiredString(key))
    } catch (error: IllegalArgumentException) {
        throw JSONException("Неизвестное значение поля $key.")
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private fun JSONObject.requiredInt(key: String): Int {
        val value = requiredLong(key)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Число вне допустимого диапазона.")
        return value.toInt()
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.stringList(array: JSONArray, label: String): List<String> = buildList {
        for (index in 0 until array.length()) add(array.opt(index) as? String ?: throw JSONException("$label имеет неверный формат."))
    }

    private fun PlannerPlan.toJson() = JSONObject()
        .put("id", id).put("title", title).put("type", type.name).put("startsAt", startsAt)
        .put("durationMinutes", durationMinutes).put("placeId", placeId ?: JSONObject.NULL)
        .put("notes", notes).put("goals", goals).put("status", status.name)
        .put("gearKitIds", JSONArray(gearKitIds))
        .put("checklist", JSONArray().apply { checklist.forEach { item ->
            put(JSONObject().put("id", item.id).put("title", item.title).put("kind", item.kind.name).put("isCompleted", item.isCompleted))
        } })
        .put("linkedOutingIds", JSONArray(linkedOutingIds))
        .put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun validate(plans: List<PlannerPlan>) {
        require(plans.map { it.id }.distinct().size == plans.size) { "У планов повторяется ID." }
        plans.forEach { plan ->
            require(plan.id.isNotBlank() && plan.title.isNotBlank()) { "У плана должны быть ID и название." }
            require(plan.startsAt > 0L && plan.durationMinutes in 1..525_600) { "Дата или длительность плана указана неверно." }
            require(plan.startsAt <= Long.MAX_VALUE - plan.durationMinutes * 60_000L) { "Дата окончания выезда выходит за допустимый диапазон." }
            require(plan.placeId == null || plan.placeId.isNotBlank()) { "ID места указан неверно." }
            require(plan.createdAt > 0L && plan.updatedAt >= plan.createdAt) { "Временные метки плана указаны неверно." }
            require(plan.gearKitIds.none(String::isBlank) && plan.gearKitIds.distinct().size == plan.gearKitIds.size) { "Список комплектов повреждён." }
            require(plan.linkedOutingIds.none(String::isBlank) && plan.linkedOutingIds.distinct().size == plan.linkedOutingIds.size) { "Связи с выездами повреждены." }
            require(plan.checklist.map { it.id }.distinct().size == plan.checklist.size) { "В чек-листе повторяется ID пункта." }
            require(plan.checklist.all { it.id.isNotBlank() && it.title.isNotBlank() }) { "Пункты чек-листа должны иметь ID и название." }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_planner"
        private const val SNAPSHOT_KEY = "plans_v1"
        private val STORAGE_LOCK = Any()
    }
}
