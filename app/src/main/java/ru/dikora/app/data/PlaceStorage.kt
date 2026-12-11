package ru.dikora.app.data

/** A stored media reference must be a single filename, never a directory or traversal. */
internal fun isSafeLocalPhotoName(name: String): Boolean =
    name.isNotBlank() && name != "." && name != ".." &&
        '/' !in name && '\\' !in name && '\u0000' !in name && java.io.File(name).name == name

/** Legacy-compatible category values for locally stored places. */
enum class PlaceCategory(val label: String) {
    FISHING("Рыбалка"),
    HUNTING("Охота"),
    UNIVERSAL("Универсальное"),
    CAMP("Лагерь"),
    PARKING("Стоянка"),
    OTHER("Другое");

    companion object {
        fun fromStoredValue(value: String?): PlaceCategory =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}

/** `note` remains the persisted legacy field and is exposed as the place description. */
data class PlaceEntry(
    val id: String,
    val name: String,
    val note: String,
    val createdAt: Long,
    val category: PlaceCategory = PlaceCategory.OTHER,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val photoFileNames: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val isPrivate: Boolean = true
) {
    val description: String get() = note
}

sealed interface PlaceLoadResult {
    data class Success(val places: List<PlaceEntry>) : PlaceLoadResult
    data class Failure(val message: String) : PlaceLoadResult
}

/** Storage abstraction allows moving MAP to Room later without changing its repository/UI. */
sealed interface PlaceUpdateResult {
    data class Updated(val places: List<PlaceEntry>) : PlaceUpdateResult
    data class Rejected(val message: String) : PlaceUpdateResult
    data class WriteFailed(val message: String) : PlaceUpdateResult
}

interface PlaceStorage {
    fun loadPlaces(): PlaceLoadResult

    /** Atomically reads, transforms, and persists the list for this storage implementation. */
    fun updatePlaces(transform: (List<PlaceEntry>) -> List<PlaceEntry>): PlaceUpdateResult
}
