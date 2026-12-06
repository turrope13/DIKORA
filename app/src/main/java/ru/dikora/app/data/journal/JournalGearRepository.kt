package ru.dikora.app.data.journal

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Immutable, minimal historical copy of one inventory item used on an outing. */
data class JournalGearItemSnapshot(
    val id: String,
    val name: String,
    val category: String,
    val brand: String?,
    val model: String?
) {
    val brandModel: String
        get() = listOfNotNull(brand, model).joinToString(" ").ifBlank { "Без бренда и модели" }
}

/** Kit membership and the kit's then-current item details are retained independently of GEAR. */
data class JournalGearKitSnapshot(
    val id: String,
    val name: String,
    val items: List<JournalGearItemSnapshot>
)

data class JournalGearSelection(
    val outingId: String,
    /** Items explicitly selected in addition to an optional kit. */
    val items: List<JournalGearItemSnapshot>,
    val kit: JournalGearKitSnapshot?
)

sealed interface JournalGearListResult {
    data class Success(val records: Map<String, JournalGearSelection>) : JournalGearListResult
    data class Failure(val message: String) : JournalGearListResult
}

sealed interface JournalGearUpdateResult {
    data class Updated(val records: Map<String, JournalGearSelection>) : JournalGearUpdateResult
    data class Rejected(val message: String) : JournalGearUpdateResult
    data class WriteFailed(val message: String) : JournalGearUpdateResult
}

interface JournalGearStorage {
    fun load(): JournalGearListResult
    fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult
}

/** Local sidecar store keyed by stable JOURNAL outing IDs; it deliberately does not alter Room. */
class SharedPreferencesJournalGearStorage(context: Context) : JournalGearStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): JournalGearListResult = synchronized(STORAGE_LOCK) { loadUnsafe() }

    override fun update(
        transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>
    ): JournalGearUpdateResult = synchronized(STORAGE_LOCK) {
        val before = when (val loaded = loadUnsafe()) {
            is JournalGearListResult.Success -> loaded.records
            is JournalGearListResult.Failure -> return@synchronized JournalGearUpdateResult.Rejected(loaded.message)
        }
        val updated = try {
            transform(before).also(::validateRecords)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return@synchronized JournalGearUpdateResult.Rejected(error.message ?: "Изменение истории снаряжения отклонено.")
        }
        try {
            if (preferences.edit().putString(SNAPSHOT_KEY, updated.toJson().toString()).commit()) {
                JournalGearUpdateResult.Updated(updated)
            } else {
                val observed = loadUnsafe()
                if (observed is JournalGearListResult.Success && observed.records == updated) {
                    JournalGearUpdateResult.Updated(updated)
                } else {
                    JournalGearUpdateResult.WriteFailed("Не удалось подтвердить сохранение истории снаряжения.")
                }
            }
        } catch (error: Exception) {
            JournalGearUpdateResult.WriteFailed(error.message ?: "Не удалось сохранить историю снаряжения.")
        }
    }

    private fun loadUnsafe(): JournalGearListResult {
        return try {
            val raw = preferences.getString(SNAPSHOT_KEY, null)
                ?: return JournalGearListResult.Success(emptyMap())
            val root = JSONObject(raw)
            if (root.optInt("version", -1) != FORMAT_VERSION) throw JSONException("Неизвестная версия истории снаряжения.")
            val outings = root.optJSONArray("outings") ?: throw JSONException("Список связей с выездами отсутствует.")
            val records = linkedMapOf<String, JournalGearSelection>()
            for (index in 0 until outings.length()) {
                val value = outings.optJSONObject(index) ?: throw JSONException("Запись связи №${index + 1} имеет неверный формат.")
                val record = value.toSelection()
                if (records.put(record.outingId, record) != null) throw JSONException("Для выезда повторяется запись снаряжения.")
            }
            validateRecords(records)
            JournalGearListResult.Success(records)
        } catch (error: Exception) {
            JournalGearListResult.Failure(
                "Не удалось прочитать историю снаряжения. Исходные данные не изменены. " +
                    (error.message ?: "Проверь локальное хранилище.")
            )
        }
    }

    private fun Map<String, JournalGearSelection>.toJson(): JSONObject = JSONObject()
        .put("version", FORMAT_VERSION)
        .put("outings", JSONArray().apply {
            values.sortedBy(JournalGearSelection::outingId).forEach { record ->
                put(JSONObject()
                    .put("outingId", record.outingId)
                    .put("items", JSONArray().apply { record.items.forEach { put(it.toJson()) } })
                    .put("kit", record.kit?.toJson() ?: JSONObject.NULL))
            }
        })

    private fun JSONObject.toSelection(): JournalGearSelection {
        val outingId = requiredString("outingId")
        val itemsArray = optJSONArray("items") ?: throw JSONException("В записи выезда отсутствует список предметов.")
        val kitValue = opt("kit")
        val kit = when (kitValue) {
            JSONObject.NULL -> null
            is JSONObject -> kitValue.toKitSnapshot()
            else -> throw JSONException("Снимок комплекта имеет неверный формат.")
        }
        return JournalGearSelection(
            outingId = outingId,
            items = itemsArray.toItemSnapshots("предмета"),
            kit = kit
        )
    }

    private fun JSONObject.toKitSnapshot(): JournalGearKitSnapshot {
        val itemsArray = optJSONArray("items") ?: throw JSONException("В снимке комплекта отсутствует список предметов.")
        return JournalGearKitSnapshot(
            id = requiredString("id"),
            name = requiredString("name"),
            items = itemsArray.toItemSnapshots("предмета комплекта")
        )
    }

    private fun JSONArray.toItemSnapshots(label: String): List<JournalGearItemSnapshot> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: throw JSONException("Снимок $label №${index + 1} имеет неверный формат.")
            add(item.toItemSnapshot())
        }
    }

    private fun JSONObject.toItemSnapshot() = JournalGearItemSnapshot(
        id = requiredString("id"),
        name = requiredString("name"),
        category = requiredString("category"),
        brand = optionalString("brand"),
        model = optionalString("model")
    )

    private fun JournalGearItemSnapshot.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("category", category)
        .put("brand", brand ?: JSONObject.NULL)
        .put("model", model ?: JSONObject.NULL)

    private fun JournalGearKitSnapshot.toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })

    private fun JSONObject.requiredString(key: String): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? String)?.takeIf(String::isNotBlank)
            ?: throw JSONException("Поле $key имеет неверный формат.")
    }

    private fun validateRecords(records: Map<String, JournalGearSelection>) {
        require(records.all { (key, record) -> key == record.outingId && key.isNotBlank() }) { "Связь с выездом имеет неверный ID." }
        records.values.forEach { record ->
            require(record.items.isNotEmpty() || record.kit != null) { "Пустая запись снаряжения для выезда недопустима." }
            validateItems(record.items, "выезда")
            record.kit?.let { kit ->
                require(kit.id.isNotBlank() && kit.name.isNotBlank()) { "Снимок комплекта должен иметь ID и название." }
                validateItems(kit.items, "комплекта")
            }
        }
    }

    private fun validateItems(items: List<JournalGearItemSnapshot>, owner: String) {
        require(items.map(JournalGearItemSnapshot::id).distinct().size == items.size) { "В снимках $owner повторяется ID предмета." }
        require(items.all { it.id.isNotBlank() && it.name.isNotBlank() && it.category.isNotBlank() }) {
            "Снимок предмета $owner должен иметь ID, название и категорию."
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_journal_gear"
        private const val SNAPSHOT_KEY = "outing_gear_v1"
        private const val FORMAT_VERSION = 1
        private val STORAGE_LOCK = Any()
    }
}

/** Captures only chosen inventory rows and kit members, retaining their then-current labels. */
class JournalGearRepository(private val storage: JournalGearStorage) {
    suspend fun loadAll(): JournalGearListResult = withContext(Dispatchers.IO) { storage.load() }

    suspend fun load(outingId: String): JournalGearListResult = withContext(Dispatchers.IO) {
        require(outingId.isNotBlank()) { "ID выезда указан неверно." }
        when (val loaded = storage.load()) {
            is JournalGearListResult.Success -> JournalGearListResult.Success(
                loaded.records.filterKeys { it == outingId }
            )
            is JournalGearListResult.Failure -> loaded
        }
    }

    suspend fun saveSelection(
        outingId: String,
        selectedItemIds: Set<String>,
        selectedKitId: String?,
        catalog: GearSnapshot
    ): Result<JournalGearSelection?> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            capture {
                require(outingId.isNotBlank()) { "ID выезда указан неверно." }
                require(selectedItemIds.none(String::isBlank)) { "ID предмета указан неверно." }
                require(catalog.items.map(GearItem::id).distinct().size == catalog.items.size) { "В GEAR повторяется ID предмета." }
                require(catalog.kits.map(GearKit::id).distinct().size == catalog.kits.size) { "В GEAR повторяется ID комплекта." }
                var saved: JournalGearSelection? = null
                when (val update = storage.update { records ->
                    val old = records[outingId]
                    val oldItems = old?.items.orEmpty().associateBy(JournalGearItemSnapshot::id)
                    val catalogItems = catalog.items.associateBy(GearItem::id)
                    val itemSnapshots = selectedItemIds.map { id ->
                        oldItems[id] ?: catalogItems[id]?.toJournalSnapshot()
                        ?: error("Выбранный предмет отсутствует в GEAR и не имеет сохранённого снимка.")
                    }
                    val oldKit = old?.kit
                    val kitSnapshot = if (selectedKitId == null) {
                        null
                    } else if (oldKit?.id == selectedKitId) {
                        oldKit
                    } else {
                        val kit = catalog.kits.singleOrNull { it.id == selectedKitId }
                            ?: error("Выбранный комплект больше не найден в GEAR.")
                        val members = kit.itemIds.map { itemId ->
                            catalogItems[itemId]?.toJournalSnapshot()
                                ?: error("В комплекте есть отсутствующий предмет; снимок не сохранён.")
                        }
                        JournalGearKitSnapshot(kit.id, kit.name, members)
                    }
                    val record = if (itemSnapshots.isEmpty() && kitSnapshot == null) null
                    else JournalGearSelection(outingId, itemSnapshots, kitSnapshot)
                    saved = record
                    if (record == null) records - outingId else records + (outingId to record)
                }) {
                    is JournalGearUpdateResult.Updated -> saved
                    is JournalGearUpdateResult.Rejected -> error(update.message)
                    is JournalGearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    suspend fun removeOuting(outingId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withLock {
            capture {
                require(outingId.isNotBlank()) { "ID выезда указан неверно." }
                when (val update = storage.update { records -> records - outingId }) {
                    is JournalGearUpdateResult.Updated -> Unit
                    is JournalGearUpdateResult.Rejected -> error(update.message)
                    is JournalGearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    private inline fun <T> capture(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        val mutationMutex = Mutex()
    }
}

private fun GearItem.toJournalSnapshot() = JournalGearItemSnapshot(
    id = id,
    name = name,
    category = category.label,
    brand = brand,
    model = model
)
