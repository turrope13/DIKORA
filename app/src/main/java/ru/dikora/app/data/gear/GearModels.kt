package ru.dikora.app.data.gear

import java.util.Locale
import java.util.UUID

enum class GearDirection(val label: String) {
    FISHING("Рыбалка"),
    HUNTING("Охота"),
    UNIVERSAL("Универсальное"),
    CAMP_REST("Лагерь и отдых")
}

enum class GearCategory(val label: String, private val fishingOnly: Boolean = false, private val huntingOnly: Boolean = false) {
    RODS("Удилища", fishingOnly = true),
    REELS("Катушки", fishingOnly = true),
    LINES("Лески и шнуры", fishingOnly = true),
    LURES("Приманки", fishingOnly = true),
    HOOKS_RIGS("Крючки и оснастка", fishingOnly = true),
    BOATS_MOTORS("Лодки и моторы", fishingOnly = true),
    WEAPON_GEAR("Оружейное снаряжение", huntingOnly = true),
    OPTICS("Оптика", huntingOnly = true),
    CLOTHING("Одежда и обувь"),
    BAGS("Рюкзаки и сумки"),
    TOOLS("Инструменты"),
    CAMPING("Туристическое снаряжение"),
    ELECTRONICS("Электроника"),
    OTHER("Прочее");

    fun isAvailableFor(direction: GearDirection): Boolean = when (direction) {
        GearDirection.FISHING -> !huntingOnly
        GearDirection.HUNTING -> !fishingOnly
        GearDirection.UNIVERSAL, GearDirection.CAMP_REST -> !fishingOnly && !huntingOnly
    }

    companion object {
        fun fromStored(value: String): GearCategory = entries.firstOrNull { it.name == value }
            ?: throw IllegalArgumentException("Неизвестная категория снаряжения.")
    }
}

enum class GearCondition(val label: String) {
    NEW("Новое"),
    EXCELLENT("Отличное"),
    GOOD("Хорошее"),
    WORN("Изношенное"),
    REPAIR("Требует ремонта");

    companion object {
        fun fromStored(value: String): GearCondition = entries.firstOrNull { it.name == value }
            ?: throw IllegalArgumentException("Неизвестное состояние снаряжения.")
    }
}

data class GearItem(
    val id: String,
    val name: String,
    val category: GearCategory,
    val direction: GearDirection,
    val photoFileName: String?,
    val brand: String?,
    val model: String?,
    val purchasedAt: Long?,
    val condition: GearCondition,
    val cost: Double?,
    val quantity: Int,
    val description: String,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class GearDraft(
    val id: String?,
    val name: String,
    val category: GearCategory,
    val direction: GearDirection,
    val photoFileName: String?,
    val brand: String,
    val model: String,
    val purchasedAt: Long?,
    val condition: GearCondition,
    val cost: Double?,
    val quantity: Int,
    val description: String,
    val notes: String,
    val expectedUpdatedAt: Long? = null,
    val expectedKitIds: Set<String>? = null
)

data class GearKit(
    val id: String,
    val name: String,
    val itemIds: List<String>,
    val isBuiltIn: Boolean
)

data class GearSnapshot(
    val items: List<GearItem> = emptyList(),
    val kits: List<GearKit> = DEFAULT_KITS
) {
    companion object {
        val DEFAULT_KITS = listOf(
            GearKit("builtin:summer-fishing", "Летняя рыбалка", emptyList(), true),
            GearKit("builtin:winter-fishing", "Зимняя рыбалка", emptyList(), true),
            GearKit("builtin:autumn-hunting", "Осенняя охота", emptyList(), true),
            GearKit("builtin:hike", "Поход", emptyList(), true)
        )
    }
}

enum class GearSort(val label: String) {
    NAME("По названию"),
    RECENT("По дате добавления"),
    PURCHASED("По дате покупки"),
    COST("По стоимости"),
    UPDATED("По последнему изменению")
}

data class GearKitDraft(val id: String?, val name: String, val itemIds: Set<String>)
data class GearDeleteOutcome(val kitsUpdated: List<String>, val photosLeftBehind: Int)
data class GearSaveOutcome(val item: GearItem, val photosLeftBehind: Int)

sealed interface GearLoadResult {
    data class Success(val snapshot: GearSnapshot) : GearLoadResult
    data class Failure(val message: String) : GearLoadResult
}

sealed interface GearUpdateResult {
    data class Updated(val snapshot: GearSnapshot) : GearUpdateResult
    data class Rejected(val message: String) : GearUpdateResult
    data class WriteFailed(val message: String) : GearUpdateResult
}

fun filterGear(
    items: List<GearItem>,
    query: String = "",
    direction: GearDirection? = null,
    category: GearCategory? = null,
    sort: GearSort = GearSort.NAME,
    condition: GearCondition? = null,
    favoritesOnly: Boolean = false,
    favoriteIds: Set<String> = emptySet()
): List<GearItem> {
    fun normalize(value: String) = value.trim().lowercase(Locale.ROOT).replace('ё', 'е').replace(Regex("\\s+"), " ")
    val normalized = normalize(query)
    val byName = compareBy<GearItem> { it.name.lowercase(Locale.ROOT) }
    return items.asSequence()
        .filter { item -> direction == null || item.direction == direction ||
            (direction != GearDirection.UNIVERSAL && item.direction == GearDirection.UNIVERSAL) }
        .filter { item -> category == null || item.category == category }
        .filter { item -> condition == null || item.condition == condition }
        .filter { item -> !favoritesOnly || item.id in favoriteIds }
        .filter { item ->
            normalized.isBlank() || listOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.description, item.notes)
                .any { normalize(it).contains(normalized) }
        }
        .let { sequence ->
            when (sort) {
                GearSort.NAME -> sequence.sortedWith(byName)
                GearSort.RECENT -> sequence.sortedWith(compareByDescending<GearItem> { it.createdAt }.then(byName))
                GearSort.PURCHASED -> sequence.sortedWith(compareByDescending<GearItem> { it.purchasedAt ?: Long.MIN_VALUE }.then(byName))
                GearSort.COST -> sequence.sortedWith(compareBy<GearItem> { it.cost ?: Double.POSITIVE_INFINITY }.then(byName))
                GearSort.UPDATED -> sequence.sortedWith(compareByDescending<GearItem> { it.updatedAt }.then(byName))
            }
        }
        .toList()
}

internal fun GearDraft.toItem(existing: GearItem?, photoFileName: String?): GearItem {
    val now = System.currentTimeMillis()
    require(existing?.updatedAt != Long.MAX_VALUE) { "Версия предмета исчерпана." }
    return GearItem(
        id = existing?.id ?: UUID.randomUUID().toString(),
        name = name.trim(),
        category = category,
        direction = direction,
        photoFileName = photoFileName,
        brand = brand.trim().takeIf(String::isNotEmpty),
        model = model.trim().takeIf(String::isNotEmpty),
        purchasedAt = purchasedAt,
        condition = condition,
        cost = cost,
        quantity = quantity,
        description = description.trim(),
        notes = notes.trim(),
        createdAt = existing?.createdAt ?: now,
        updatedAt = maxOf(now, existing?.updatedAt?.plus(1L) ?: now)
    )
}
