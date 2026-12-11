package ru.dikora.app.data.gear

import ru.dikora.app.data.isSafeLocalPhotoName

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

interface GearStorage {
    fun load(): GearLoadResult
    fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult
}

/** Separate, local-only store; it never reads or writes MAP/JOURNAL preference keys or Room. */
class SharedPreferencesGearStorage(context: Context) : GearStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): GearLoadResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return GearUpdateResult.Rejected("Локальная запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(STORAGE_LOCK) {
                val before = when (val result = loadUnsafe()) {
                    is GearLoadResult.Success -> result.snapshot
                    is GearLoadResult.Failure -> return@synchronized GearUpdateResult.Rejected(result.message)
                }
                val updated = try {
                    transform(before).also(::validateSnapshot)
                } catch (error: Exception) {
                    return@synchronized GearUpdateResult.Rejected(error.message ?: "Изменение снаряжения отклонено.")
                }
                try {
                    val committed = persistUnsafe(updated)
                    val observed = loadUnsafe()
                    if (committed && observed is GearLoadResult.Success && observed.snapshot == updated) {
                        GearUpdateResult.Updated(updated)
                    } else if (committed) {
                        GearUpdateResult.WriteFailed("Сохранение GEAR не подтверждено повторным чтением. Проверь данные перед повтором.")
                    } else {
                        GearUpdateResult.WriteFailed("Запись на диск не подтверждена. Проверь данные перед повтором.")
                    }
                } catch (error: Exception) {
                    GearUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить DALVETER GEAR.")
                }
            }
        }
    }

    private fun loadUnsafe(): GearLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) {
            GearSnapshot()
        } else {
            val root = JSONObject(raw)
            val itemsArray = root.optJSONArray("items") ?: throw JSONException("Список снаряжения отсутствует.")
            val kitsArray = root.optJSONArray("kits") ?: throw JSONException("Список комплектов отсутствует.")
            GearSnapshot(
                items = buildList {
                    for (index in 0 until itemsArray.length()) {
                        add(itemsArray.optJSONObject(index)?.toGearItem()
                            ?: throw JSONException("Предмет №${index + 1} имеет неверный формат."))
                    }
                },
                kits = buildList {
                    for (index in 0 until kitsArray.length()) {
                        add(kitsArray.optJSONObject(index)?.toGearKit()
                            ?: throw JSONException("Комплект №${index + 1} имеет неверный формат."))
                    }
                }
            )
        }
        validateSnapshot(snapshot)
        GearLoadResult.Success(snapshot)
    } catch (error: Exception) {
        GearLoadResult.Failure(
            "Не удалось прочитать локальный инвентарь GEAR. Исходные данные не изменены. " +
                (error.message ?: "Проверь хранилище приложения.")
        )
    }

    private fun persistUnsafe(snapshot: GearSnapshot): Boolean {
        val root = JSONObject()
            .put("items", JSONArray().apply { snapshot.items.forEach { put(it.toJson()) } })
            .put("kits", JSONArray().apply { snapshot.kits.forEach { put(it.toJson()) } })
        return preferences.edit().putString(SNAPSHOT_KEY, root.toString()).commit()
    }

    private fun JSONObject.toGearItem(): GearItem = GearItem(
        id = requiredString("id"),
        name = requiredString("name"),
        category = GearCategory.fromStored(requiredString("category")),
        direction = storedEnum<GearDirection>("direction"),
        photoFileName = optionalString("photoFileName"),
        brand = optionalString("brand"),
        model = optionalString("model"),
        purchasedAt = optionalLong("purchasedAt"),
        condition = GearCondition.fromStored(requiredString("condition")),
        cost = optionalDouble("cost"),
        quantity = requiredInt("quantity"),
        description = requiredString("description", allowBlank = true),
        notes = requiredString("notes", allowBlank = true),
        createdAt = requiredLong("createdAt"),
        updatedAt = requiredLong("updatedAt")
    )

    private fun JSONObject.toGearKit(): GearKit {
        val members = optJSONArray("itemIds") ?: throw JSONException("В комплекте отсутствует список предметов.")
        if (!has("isBuiltIn") || opt("isBuiltIn") !is Boolean) throw JSONException("Признак встроенного комплекта повреждён.")
        return GearKit(
            id = requiredString("id"),
            name = requiredString("name"),
            itemIds = buildList {
                for (index in 0 until members.length()) {
                    val member = members.opt(index) as? String
                        ?: throw JSONException("ID предмета в комплекте имеет неверный формат.")
                    add(member)
                }
            },
            isBuiltIn = getBoolean("isBuiltIn")
        )
    }

    private inline fun <reified T : Enum<T>> JSONObject.storedEnum(key: String): T = try {
        enumValueOf(requiredString(key))
    } catch (error: IllegalArgumentException) {
        throw JSONException("Неизвестное значение поля $key: ${error.message ?: "неверный enum"}.")
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank)
            ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private fun JSONObject.optionalLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun JSONObject.requiredInt(key: String): Int {
        val value = requiredLong(key)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Поле $key вне диапазона.")
        return value.toInt()
    }

    private fun JSONObject.optionalDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toDouble() ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun GearItem.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("category", category.name)
        .put("direction", direction.name)
        .put("photoFileName", photoFileName ?: JSONObject.NULL)
        .put("brand", brand ?: JSONObject.NULL)
        .put("model", model ?: JSONObject.NULL)
        .put("purchasedAt", purchasedAt ?: JSONObject.NULL)
        .put("condition", condition.name)
        .put("cost", cost ?: JSONObject.NULL)
        .put("quantity", quantity)
        .put("description", description)
        .put("notes", notes)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)

    private fun GearKit.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("itemIds", JSONArray(itemIds))
        .put("isBuiltIn", isBuiltIn)

    private fun validateSnapshot(snapshot: GearSnapshot) {
        require(snapshot.items.map { it.id }.distinct().size == snapshot.items.size) { "У предметов повторяется ID." }
        require(snapshot.kits.map { it.id }.distinct().size == snapshot.kits.size) { "У комплектов повторяется ID." }
        require(snapshot.kits.map { it.name.trim().lowercase(Locale.ROOT) }.distinct().size == snapshot.kits.size) {
            "Названия комплектов должны быть уникальными."
        }
        val itemIds = snapshot.items.mapTo(mutableSetOf()) { it.id }
        snapshot.items.forEach { item ->
            require(item.id.isNotBlank() && item.name.isNotBlank()) { "У каждого предмета должны быть ID и название." }
            require(item.category.isAvailableFor(item.direction)) { "Категория не подходит выбранному направлению." }
            require(item.quantity > 0) { "Количество должно быть больше нуля." }
            require(item.cost == null || (item.cost.isFinite() && item.cost >= 0.0)) { "Стоимость указана неверно." }
            require(item.createdAt > 0L && item.updatedAt >= item.createdAt) { "Даты предмета указаны неверно." }
            require(item.photoFileName == null || isSafePhotoName(item.photoFileName)) { "Имя фото предмета недопустимо." }
        }
        snapshot.kits.forEach { kit ->
            require(kit.id.isNotBlank() && kit.name.isNotBlank()) { "У каждого комплекта должны быть ID и название." }
            require(kit.itemIds.distinct().size == kit.itemIds.size) { "В комплекте повторяется предмет." }
            require(kit.itemIds.all(itemIds::contains)) { "Комплект ссылается на отсутствующий предмет." }
            val preset = GearSnapshot.DEFAULT_KITS.firstOrNull { it.id == kit.id }
            require(kit.isBuiltIn == (preset != null)) { "Признак встроенного комплекта не соответствует его ID." }
            if (preset != null) require(kit.name == preset.name) { "Название встроенного комплекта нельзя менять." }
        }
    }

    private fun isSafePhotoName(name: String): Boolean =
        isSafeLocalPhotoName(name) && !name.endsWith(".tmp")

    companion object {
        const val PREFERENCES_NAME = "dikora_gear"
        private const val SNAPSHOT_KEY = "snapshot_v1"
        private val STORAGE_LOCK = Any()
    }
}
