package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/** Lightweight settings/places store; the JOURNAL data path continues to use Room. */
class LocalStore internal constructor(private val preferences: SharedPreferences) : PlaceStorage {
    constructor(context: Context) : this(context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE))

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

    /** Kept for callers using the previous LocalStore API. Throws rather than hiding corrupt data. */
    fun places(): List<PlaceEntry> = when (val loaded = loadPlaces()) {
        is PlaceLoadResult.Success -> loaded.places
        is PlaceLoadResult.Failure -> throw IllegalStateException(loaded.message)
    }

    /** Kept for compatibility with the former add-only places screen. */
    fun addPlace(name: String, note: String): List<PlaceEntry> {
        val newPlace = PlaceEntry(UUID.randomUUID().toString(), name, note, System.currentTimeMillis())
        return when (val update = updatePlaces { current -> listOf(newPlace) + current }) {
            is PlaceUpdateResult.Updated -> update.places
            is PlaceUpdateResult.Rejected -> error(update.message)
            is PlaceUpdateResult.WriteFailed -> error(update.message)
        }
    }

    override fun loadPlaces(): PlaceLoadResult = synchronized(PLACE_LOCK) { loadPlacesUnsafe() }

    override fun updatePlaces(transform: (List<PlaceEntry>) -> List<PlaceEntry>): PlaceUpdateResult = withRestoreDocumentWrite({ PlaceUpdateResult.Rejected("Запись временно заблокирована.") }) {
        synchronized(PLACE_LOCK) {
            val current = when (val loaded = loadPlacesUnsafe()) {
                is PlaceLoadResult.Success -> loaded.places
                is PlaceLoadResult.Failure -> return@synchronized PlaceUpdateResult.Rejected(loaded.message)
            }
            val updated = try {
                transform(current)
            } catch (error: Exception) {
                return@synchronized PlaceUpdateResult.Rejected(error.message ?: "Изменение места отклонено.")
            }
            val encoded = try {
                require(updated.all { place -> place.photoFileNames.all(::isSafeLocalPhotoName) }) {
                    "Имя файла фотографии недопустимо."
                }
                JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
            } catch (error: Exception) {
                return@synchronized PlaceUpdateResult.Rejected(error.message ?: "Не удалось подготовить запись мест.")
            }
            try {
                // From this point onward even an exception may leave changed metadata.
                val committed = preferences.edit().putString(KEY_PLACES, encoded).commit()
                val observed = loadPlacesUnsafe()
                if (committed && observed is PlaceLoadResult.Success && observed.places == updated) {
                    PlaceUpdateResult.Updated(updated)
                } else {
                    PlaceUpdateResult.WriteFailed("Запись мест на диск не подтверждена. Проверь данные перед повтором.")
                }
            } catch (error: Exception) {
                PlaceUpdateResult.WriteFailed("Результат записи мест не подтверждён: " + (error.message ?: "ошибка хранилища"))
            }
        }
    }

    private fun loadPlacesUnsafe(): PlaceLoadResult = try {
        val raw = preferences.getString(KEY_PLACES, "[]") ?: "[]"
        val array = JSONArray(raw)
        val places = buildList {
            for (index in 0 until array.length()) {
                val item = array.opt(index) as? JSONObject
                    ?: throw JSONException("Запись места №${index + 1} не является объектом.")
                add(item.toPlaceEntry())
            }
        }
        PlaceLoadResult.Success(places)
    } catch (error: Exception) {
        PlaceLoadResult.Failure(
            "Не удалось прочитать сохранённые места. Исходные данные не изменены. " +
                (error.message ?: "Проверьте данные приложения.")
        )
    }

    private fun JSONObject.toPlaceEntry(): PlaceEntry {
        val latitude = optionalCoordinate("latitude")
        val longitude = optionalCoordinate("longitude")
        require((latitude == null) == (longitude == null)) {
            "У места должна быть сохранена пара координат."
        }
        require(latitude == null || CoordinateValidator.isValid(latitude, longitude!!)) {
            "У места сохранены координаты вне допустимого диапазона."
        }

        val photoArray = if (!has("photoFileNames") || isNull("photoFileNames")) {
            null
        } else {
            optJSONArray("photoFileNames") ?: throw JSONException("Список фотографий имеет неверный формат.")
        }
        val photoNames = if (photoArray == null) {
            emptyList()
        } else {
            buildList {
                for (index in 0 until photoArray.length()) {
                    val fileName = photoArray.opt(index) as? String
                        ?: throw JSONException("Имя фотографии должно быть строкой.")
                    require(isSafeLocalPhotoName(fileName)) {
                        "Имя файла фотографии недопустимо."
                    }
                    add(fileName)
                }
            }
        }

        val storedCategory = optString("category").takeIf(String::isNotBlank)
        val category = if (storedCategory == null) {
            PlaceCategory.OTHER
        } else {
            PlaceCategory.entries.firstOrNull { it.name == storedCategory }
                ?: throw JSONException("Неизвестная категория места.")
        }
        listOf("isFavorite", "isPrivate").forEach { key ->
            if (has(key) && opt(key) !is Boolean) throw JSONException("Поле $key имеет неверный формат.")
        }
        require(optBoolean("isPrivate", true)) { "Публикация мест MAP не поддерживается." }

        return PlaceEntry(
            id = optString("id"),
            name = optString("name"),
            note = optString("note"),
            createdAt = optLong("createdAt"),
            category = category,
            latitude = latitude,
            longitude = longitude,
            photoFileNames = photoNames,
            isFavorite = optBoolean("isFavorite", false),
            isPrivate = optBoolean("isPrivate", true)
        )
    }

    private fun JSONObject.optionalCoordinate(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        val number = when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull()
            else -> null
        } ?: throw JSONException("Координата $key имеет неверный формат.")
        require(number.isFinite()) { "Координата $key не является конечным числом." }
        return number
    }

    private fun PlaceEntry.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("note", note)
        .put("createdAt", createdAt)
        .put("category", category.name)
        .put("latitude", latitude ?: JSONObject.NULL)
        .put("longitude", longitude ?: JSONObject.NULL)
        .put("photoFileNames", JSONArray(photoFileNames))
        .put("isFavorite", isFavorite)
        .put("isPrivate", isPrivate)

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

    private companion object {
        val PLACE_LOCK = Any()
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
