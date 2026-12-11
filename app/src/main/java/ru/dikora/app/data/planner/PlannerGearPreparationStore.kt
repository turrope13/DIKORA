package ru.dikora.app.data.planner

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Per-plan flags only; GEAR item details remain sourced from the current catalog and its stable IDs. */
data class PlannerGearPreparationState(
    val isChecked: Boolean = false,
    val isPacked: Boolean = false,
    val isSelected: Boolean = false
)

data class PlannerGearPreparationKey(val planId: String, val gearItemId: String)

sealed interface PlannerGearPreparationLoadResult {
    data class Success(val states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>) : PlannerGearPreparationLoadResult
    data class Failure(val message: String) : PlannerGearPreparationLoadResult
}

/** Sidecar checklist state, separate from global stock and the existing PLANNER plan snapshot. */
class PlannerGearPreparationStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    )

    fun load(): PlannerGearPreparationLoadResult = synchronized(STORE_LOCK) { loadUnsafe() }

    fun setState(
        planId: String,
        gearItemId: String,
        state: PlannerGearPreparationState,
        expectedState: PlannerGearPreparationState? = null
    ): Result<Map<PlannerGearPreparationKey, PlannerGearPreparationState>> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(STORE_LOCK) {
            if (planId.isBlank() || gearItemId.isBlank()) {
                return@synchronized Result.failure(IllegalArgumentException("ID плана или предмета указан неверно."))
            }
            val current = when (val loaded = loadUnsafe()) {
                is PlannerGearPreparationLoadResult.Success -> loaded.states
                is PlannerGearPreparationLoadResult.Failure -> return@synchronized Result.failure(IllegalStateException(loaded.message))
            }
            val key = PlannerGearPreparationKey(planId, gearItemId)
            val actual = current[key] ?: PlannerGearPreparationState()
            if (expectedState != null && expectedState != actual) {
                return@synchronized Result.failure(IllegalStateException("Отметки уже изменились. Обнови подготовку."))
            }
            val updated = if (!state.isChecked && !state.isPacked && !state.isSelected) current - key else current + (key to state)
            // Even unchanged flags need confirmation: a previous failed commit may have changed memory only.
            val encoded = JSONArray().apply {
                updated.entries.sortedWith(compareBy({ it.key.planId }, { it.key.gearItemId })).forEach { (entryKey, entryState) ->
                    put(
                        JSONObject()
                            .put("planId", entryKey.planId)
                            .put("gearItemId", entryKey.gearItemId)
                            .put("isChecked", entryState.isChecked)
                            .put("isPacked", entryState.isPacked)
                            .put("isSelected", entryState.isSelected)
                    )
                }
            }.toString()
            val committed = runCatching { preferences.edit().putString(KEY_STATES, encoded).commit() }.getOrDefault(false)
            val observed = (loadUnsafe() as? PlannerGearPreparationLoadResult.Success)?.states
            if (committed && observed == updated) Result.success(updated)
            else Result.failure(IllegalStateException(
                "Не удалось подтвердить сохранение подготовки к выезду. Обнови данные перед повтором."
            ))
        }
    }

    private fun loadUnsafe(): PlannerGearPreparationLoadResult {
        return try {
            val raw = preferences.getString(KEY_STATES, null) ?: return PlannerGearPreparationLoadResult.Success(emptyMap())
            val array = JSONArray(raw)
            val states = linkedMapOf<PlannerGearPreparationKey, PlannerGearPreparationState>()
            for (index in 0 until array.length()) {
                val value = array.optJSONObject(index) ?: throw JSONException("Отметка подготовки №${index + 1} имеет неверный формат.")
                val key = PlannerGearPreparationKey(value.requiredString("planId"), value.requiredString("gearItemId"))
                val state = PlannerGearPreparationState(
                    isChecked = value.requiredBoolean("isChecked"),
                    isPacked = value.requiredBoolean("isPacked"),
                    isSelected = value.optionalBoolean("isSelected")
                )
                if (states.put(key, state) != null) throw JSONException("Для пары план/предмет повторяется отметка подготовки.")
                if (!state.isChecked && !state.isPacked && !state.isSelected) throw JSONException("Пустая отметка подготовки недопустима.")
            }
            PlannerGearPreparationLoadResult.Success(states)
        } catch (error: Exception) {
            PlannerGearPreparationLoadResult.Failure(
                "Не удалось прочитать локальные отметки подготовки. Исходные данные не изменены. " +
                    (error.message ?: "Проверь хранилище приложения.")
            )
        }
    }

    private fun JSONObject.requiredString(key: String): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.requiredBoolean(key: String): Boolean = (opt(key) as? Boolean)
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private fun JSONObject.optionalBoolean(key: String): Boolean = when (val value = opt(key)) {
        null, JSONObject.NULL -> false
        is Boolean -> value
        else -> throw JSONException("Поле $key имеет неверный формат.")
    }

    private companion object {
        const val PREFERENCES_NAME = "dikora_planner_gear_prep"
        const val KEY_STATES = "item_states_v1"
        val STORE_LOCK = Any()
    }
}
