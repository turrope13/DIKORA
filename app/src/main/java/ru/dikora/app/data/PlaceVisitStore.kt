package ru.dikora.app.data

import android.content.Context
import ru.dikora.app.data.backup.withRestoreDocumentWrite

/** Stable-ID edge between a MAP place and a JOURNAL outing. No outing/place payloads are duplicated. */
data class PlaceVisitLink(
    val outingId: String,
    val placeId: String?,
    /** Non-null only while coordinating a link change with the existing Room outing row. */
    val pendingUpdatedAt: Long? = null
)

sealed interface PlaceVisitLoadResult {
    data class Success(val links: List<PlaceVisitLink>) : PlaceVisitLoadResult
    data class Failure(val message: String) : PlaceVisitLoadResult
}

sealed interface PlaceVisitMutationResult {
    data object Updated : PlaceVisitMutationResult
    data class Failure(val message: String) : PlaceVisitMutationResult
}

sealed interface PlaceLinkChange {
    /** Preserve the current link without reading or changing a damaged link store. */
    data object Keep : PlaceLinkChange
    /** Set a saved-place ID, or null to explicitly remove the link. */
    data class Set(val placeId: String?) : PlaceLinkChange
}

private data class MutablePlaceVisitLink(
    var activePlaceId: String? = null,
    var pendingUpdatedAt: Long? = null,
    var pendingPlaceId: String? = null
)

class PlaceVisitStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): PlaceVisitLoadResult = synchronized(STORE_LOCK) { loadUnsafe() }

    /**
     * Writes a pending edge before the Room operation. The exact updatedAt acts as a commit marker:
     * readers only expose the pending edge when Room contains that same version.
     */
    fun prepareChange(
        outingId: String,
        currentUpdatedAt: Long?,
        nextUpdatedAt: Long,
        placeId: String?
    ): PlaceVisitMutationResult = withRestoreDocumentWrite({ PlaceVisitMutationResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            if (outingId.isBlank() || nextUpdatedAt <= 0L || (currentUpdatedAt != null && nextUpdatedAt <= currentUpdatedAt)) {
                return@synchronized PlaceVisitMutationResult.Failure("Некорректные данные связи места с выездом.")
            }
            if (placeId != null && placeId.isBlank()) {
                return@synchronized PlaceVisitMutationResult.Failure("ID места не может быть пустым.")
            }
            val links = when (val result = loadUnsafe()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> return@synchronized PlaceVisitMutationResult.Failure(result.message)
            }

            val previousPending = links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt != null }
            val previousActive = links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt == null }
            val retained = links.filterNot { it.outingId == outingId }
            val active = when {
                previousPending != null && currentUpdatedAt != null && previousPending.pendingUpdatedAt == currentUpdatedAt ->
                    previousPending.placeId?.let { PlaceVisitLink(outingId, it) }
                else -> previousActive
            }
            val updated = buildList {
                addAll(retained)
                active?.let(::add)
                add(PlaceVisitLink(outingId, placeId, nextUpdatedAt))
            }
            persistUnsafe(updated)
        }
    }

    /** Resolves a crash-left pending edge against the exact version currently stored in Room. */
    fun reconcileOuting(outingId: String, currentUpdatedAt: Long): PlaceVisitMutationResult = withRestoreDocumentWrite({ PlaceVisitMutationResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            val links = when (val result = loadUnsafe()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> return@synchronized PlaceVisitMutationResult.Failure(result.message)
            }
            val pending = links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt != null }
                ?: return@synchronized PlaceVisitMutationResult.Updated
            val updated = buildList {
                addAll(links.filterNot { it.outingId == outingId })
                if (pending.pendingUpdatedAt == currentUpdatedAt) {
                    pending.placeId?.let { add(PlaceVisitLink(outingId, it)) }
                } else {
                    links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt == null }?.let(::add)
                }
            }
            persistUnsafe(updated)
        }
    }

    /** Promotes a matching pending edge; safe to retry after process death. */
    fun finishChange(outingId: String, expectedUpdatedAt: Long): PlaceVisitMutationResult = withRestoreDocumentWrite({ PlaceVisitMutationResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            val links = when (val result = loadUnsafe()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> return@synchronized PlaceVisitMutationResult.Failure(result.message)
            }
            val pending = links.firstOrNull {
                it.outingId == outingId && it.pendingUpdatedAt == expectedUpdatedAt
            } ?: return@synchronized PlaceVisitMutationResult.Updated
            val updated = buildList {
                addAll(links.filterNot { it.outingId == outingId })
                pending.placeId?.let { add(PlaceVisitLink(outingId, it)) }
            }
            persistUnsafe(updated)
        }
    }

    /** Removes only the uncommitted pending edge; the last committed edge remains intact. */
    fun rollbackChange(outingId: String, expectedUpdatedAt: Long): PlaceVisitMutationResult = withRestoreDocumentWrite({ PlaceVisitMutationResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            val links = when (val result = loadUnsafe()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> return@synchronized PlaceVisitMutationResult.Failure(result.message)
            }
            persistUnsafe(links.filterNot {
                it.outingId == outingId && it.pendingUpdatedAt == expectedUpdatedAt
            })
        }
    }

    /** Called after Room deletion. A leftover edge is harmless because history joins only live outings. */
    fun removeOuting(outingId: String): PlaceVisitMutationResult = withRestoreDocumentWrite({ PlaceVisitMutationResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            val links = when (val result = loadUnsafe()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> return@synchronized PlaceVisitMutationResult.Failure(result.message)
            }
            persistUnsafe(links.filterNot { it.outingId == outingId })
        }
    }

    /** Returns only links whose place and outing still exist; stale IDs cannot create history rows. */
    fun linkedOutingIds(
        links: List<PlaceVisitLink>,
        placeId: String,
        livePlaceIds: Set<String>,
        liveOutingVersions: Map<String, Long>
    ): List<String> {
        if (placeId !in livePlaceIds) return emptyList()
        return liveOutingVersions.entries
            .filter { (outingId, version) -> effectivePlaceId(links, outingId, version) == placeId }
            .map { it.key }
    }

    fun effectivePlaceId(
        links: List<PlaceVisitLink>,
        outingId: String,
        outingUpdatedAt: Long
    ): String? {
        val pending = links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt != null }
        if (pending != null && pending.pendingUpdatedAt == outingUpdatedAt) return pending.placeId
        return links.firstOrNull { it.outingId == outingId && it.pendingUpdatedAt == null }?.placeId
    }

    private fun loadUnsafe(): PlaceVisitLoadResult = try {
        val grouped = mutableMapOf<String, MutablePlaceVisitLink>()
        preferences.all.forEach { (key, rawValue) ->
            if (!key.startsWith(ENTRY_PREFIX)) return@forEach
            val body = key.removePrefix(ENTRY_PREFIX)
            val outingId: String
            val target: MutablePlaceVisitLink
            when {
                body.endsWith(ACTIVE_SUFFIX) -> {
                    outingId = body.removeSuffix(ACTIVE_SUFFIX)
                    target = grouped.getOrPut(outingId) { MutablePlaceVisitLink() }
                    if (target.activePlaceId != null) throw IllegalStateException("Повторяется активная связь.")
                    target.activePlaceId = (rawValue as? String)?.takeIf(String::isNotBlank)
                        ?: throw IllegalStateException("Некорректный ID места в активной связи.")
                }
                body.endsWith(PENDING_AT_SUFFIX) -> {
                    outingId = body.removeSuffix(PENDING_AT_SUFFIX)
                    target = grouped.getOrPut(outingId) { MutablePlaceVisitLink() }
                    if (target.pendingUpdatedAt != null) throw IllegalStateException("Повторяется версия ожидающей связи.")
                    target.pendingUpdatedAt = (rawValue as? Number)?.toLong()?.takeIf { it > 0L }
                        ?: throw IllegalStateException("Некорректная версия ожидающей связи.")
                }
                body.endsWith(PENDING_PLACE_SUFFIX) -> {
                    outingId = body.removeSuffix(PENDING_PLACE_SUFFIX)
                    target = grouped.getOrPut(outingId) { MutablePlaceVisitLink() }
                    if (target.pendingPlaceId != null) throw IllegalStateException("Повторяется ID ожидающего места.")
                    target.pendingPlaceId = (rawValue as? String)?.takeIf(String::isNotBlank)
                        ?: throw IllegalStateException("Некорректный ID ожидающего места.")
                }
                else -> throw IllegalStateException("Неизвестный ключ связи MAP и JOURNAL.")
            }
            if (outingId.isBlank()) throw IllegalStateException("У связи отсутствует ID выезда.")
        }

        val links = buildList {
            grouped.forEach { (outingId, item) ->
                if (item.pendingPlaceId != null && item.pendingUpdatedAt == null) {
                    throw IllegalStateException("У ожидающей связи отсутствует версия выезда.")
                }
                item.activePlaceId?.let { add(PlaceVisitLink(outingId, it)) }
                item.pendingUpdatedAt?.let { add(PlaceVisitLink(outingId, item.pendingPlaceId, it)) }
            }
        }
        PlaceVisitLoadResult.Success(links)
    } catch (error: Exception) {
        PlaceVisitLoadResult.Failure(
            "Не удалось прочитать связи MAP и JOURNAL. Исходные данные не изменены. " +
                (error.message ?: "Проверьте хранилище связей.")
        )
    }

    private fun persistUnsafe(links: List<PlaceVisitLink>): PlaceVisitMutationResult {
        val invalid = links.any { link ->
            link.outingId.isBlank() ||
                (link.pendingUpdatedAt == null && (link.placeId == null || link.placeId.isBlank())) ||
                (link.pendingUpdatedAt != null && link.pendingUpdatedAt <= 0L) ||
                (link.placeId != null && link.placeId.isBlank())
        }
        if (invalid) return PlaceVisitMutationResult.Failure("Некорректная связь, изменение не сохранено.")
        return try {
            val editor = preferences.edit()
            preferences.all.keys.filter { it.startsWith(ENTRY_PREFIX) }.forEach { key -> editor.remove(key) }
            links.forEach { link ->
                if (link.pendingUpdatedAt == null) {
                    editor.putString(key(link.outingId, ACTIVE_SUFFIX), requireNotNull(link.placeId))
                } else {
                    editor.putLong(key(link.outingId, PENDING_AT_SUFFIX), link.pendingUpdatedAt)
                    link.placeId?.let { editor.putString(key(link.outingId, PENDING_PLACE_SUFFIX), it) }
                }
            }
            if (editor.commit()) {
                PlaceVisitMutationResult.Updated
            } else {
                val observed = loadUnsafe()
                if (observed is PlaceVisitLoadResult.Success && observed.links.toSet() == links.toSet()) {
                    PlaceVisitMutationResult.Updated
                } else {
                    PlaceVisitMutationResult.Failure("Не удалось подтвердить сохранение связи. Повтори попытку.")
                }
            }
        } catch (error: Exception) {
            PlaceVisitMutationResult.Failure(error.message ?: "Не удалось сохранить связь.")
        }
    }

    private fun key(outingId: String, suffix: String) = "$ENTRY_PREFIX$outingId$suffix"

    companion object {
        const val PREFERENCES_NAME = "dikora_place_visits"
        private const val ENTRY_PREFIX = "link_v1:"
        private const val ACTIVE_SUFFIX = ":active"
        private const val PENDING_AT_SUFFIX = ":pendingAt"
        private const val PENDING_PLACE_SUFFIX = ":pendingPlace"
        private val STORE_LOCK = Any()
    }
}
