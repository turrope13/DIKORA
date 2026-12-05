package ru.dikora.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Small offline-first persistence boundary. Can be replaced by Room repositories later. */
class LocalStore(context: Context) {
    private val preferences = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)

    var isDarkTheme: Boolean
        get() = preferences.getBoolean(KEY_DARK_THEME, false)
        set(value) { preferences.edit().putBoolean(KEY_DARK_THEME, value).apply() }

    var hasCompletedWelcome: Boolean
        get() = preferences.getBoolean(KEY_WELCOME, false)
        set(value) { preferences.edit().putBoolean(KEY_WELCOME, value).apply() }

    fun trips(): List<TripEntry> = readArray(KEY_TRIPS) { item ->
        TripEntry(
            id = item.optString("id"),
            title = item.optString("title"),
            kind = TripKind.valueOf(item.optString("kind", TripKind.FISHING.name)),
            createdAt = item.optLong("createdAt")
        )
    }

    fun addTrip(title: String, kind: TripKind): List<TripEntry> {
        val updated = listOf(TripEntry(UUID.randomUUID().toString(), title, kind, System.currentTimeMillis())) + trips()
        writeArray(KEY_TRIPS, updated.map { it.toJson() })
        return updated
    }

    fun places(): List<PlaceEntry> = readArray(KEY_PLACES) { item ->
        PlaceEntry(item.optString("id"), item.optString("name"), item.optString("note"), item.optLong("createdAt"))
    }

    fun addPlace(name: String, note: String): List<PlaceEntry> {
        val updated = listOf(PlaceEntry(UUID.randomUUID().toString(), name, note, System.currentTimeMillis())) + places()
        writeArray(KEY_PLACES, updated.map { it.toJson() })
        return updated
    }

    private fun <T> readArray(key: String, mapper: (JSONObject) -> T): List<T> {
        val json = JSONArray(preferences.getString(key, "[]"))
        return buildList {
            for (index in 0 until json.length()) {
                runCatching { mapper(json.getJSONObject(index)) }.getOrNull()?.let(::add)
            }
        }
    }

    private fun writeArray(key: String, values: List<JSONObject>) {
        preferences.edit().putString(key, JSONArray(values).toString()).apply()
    }

    private fun TripEntry.toJson() = JSONObject().put("id", id).put("title", title).put("kind", kind.name).put("createdAt", createdAt)
    private fun PlaceEntry.toJson() = JSONObject().put("id", id).put("name", name).put("note", note).put("createdAt", createdAt)

    private companion object {
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_WELCOME = "welcome_complete"
        const val KEY_TRIPS = "journal_entries"
        const val KEY_PLACES = "saved_places"
    }
}

enum class TripKind(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота")
}

data class TripEntry(val id: String, val title: String, val kind: TripKind, val createdAt: Long)
data class PlaceEntry(val id: String, val name: String, val note: String, val createdAt: Long)
