package ru.dikora.app.data.knowledge

import java.util.UUID

const val KNOWLEDGE_COLLECTIONS_SCHEMA_VERSION = 1
const val KNOWLEDGE_COLLECTION_NAME_MAX_LENGTH = 80
const val KNOWLEDGE_COLLECTION_DESCRIPTION_MAX_LENGTH = 500
const val KNOWLEDGE_COLLECTIONS_MAX_COUNT = 100
const val KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT = 500

/** A user-owned ordered list of stable article IDs; article contents and personal records are not copied. */
data class KnowledgeCollection(
    val id: String,
    val name: String,
    val description: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val articleIds: List<String> = emptyList()
)

data class CollectionDocument(
    val schemaVersion: Int = KNOWLEDGE_COLLECTIONS_SCHEMA_VERSION,
    val collections: List<KnowledgeCollection> = emptyList()
)

sealed interface CollectionLoadResult {
    data class Success(val document: CollectionDocument) : CollectionLoadResult
    data class Failure(val message: String) : CollectionLoadResult
}

/** Storage-level outcome; Uncertain explicitly means the attempted write may have taken effect. */
sealed interface CollectionWriteResult {
    data class Updated(val document: CollectionDocument) : CollectionWriteResult
    data class NotWritten(val message: String, val observedDocument: CollectionDocument? = null) : CollectionWriteResult
    data class Uncertain(val message: String, val observedDocument: CollectionDocument? = null) : CollectionWriteResult
}

/** Public repository outcome so callers can distinguish a safe failure from an indeterminate write. */
sealed interface CollectionOperationResult<out T> {
    data class Success<T>(val value: T) : CollectionOperationResult<T>
    data class Failure(val message: String) : CollectionOperationResult<Nothing>
    data class Uncertain(
        val message: String,
        val operationId: String? = null,
        val observedDocument: CollectionDocument? = null
    ) : CollectionOperationResult<Nothing>
}

/** Validates persisted and in-memory documents without modifying user data. */
internal fun validateCollectionDocument(document: CollectionDocument) {
    require(document.schemaVersion == KNOWLEDGE_COLLECTIONS_SCHEMA_VERSION) {
        "Версия хранилища подборок не поддерживается."
    }
    require(document.collections.size <= KNOWLEDGE_COLLECTIONS_MAX_COUNT) {
        "Можно сохранить не более $KNOWLEDGE_COLLECTIONS_MAX_COUNT подборок."
    }
    val collectionIds = mutableSetOf<String>()
    document.collections.forEach { collection ->
        require(isCanonicalUuid(collection.id)) { "ID подборки имеет неверный формат." }
        require(collectionIds.add(collection.id)) { "Обнаружены повторяющиеся ID подборок." }
        require(collection.name == collection.name.trim() && collection.name.characterCount() in 1..KNOWLEDGE_COLLECTION_NAME_MAX_LENGTH) {
            "Название подборки должно содержать от 1 до $KNOWLEDGE_COLLECTION_NAME_MAX_LENGTH символов без внешних пробелов."
        }
        require(collection.description == null || collection.description.characterCount() <= KNOWLEDGE_COLLECTION_DESCRIPTION_MAX_LENGTH) {
            "Описание подборки не может быть длиннее $KNOWLEDGE_COLLECTION_DESCRIPTION_MAX_LENGTH символов."
        }
        require(collection.createdAt >= 0L && collection.updatedAt >= collection.createdAt) {
            "Даты подборки имеют неверный формат или порядок."
        }
        require(collection.articleIds.size <= KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT) {
            "В одной подборке может быть не более $KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT статей."
        }
        val articleIds = mutableSetOf<String>()
        collection.articleIds.forEach { articleId ->
            require(articleId.isNotBlank()) { "ID статьи не может быть пустым или состоять только из пробелов." }
            require(articleIds.add(articleId)) { "В подборке обнаружены повторяющиеся ID статей." }
        }
    }
}

internal fun String.characterCount(): Int = codePointCount(0, length)

private fun isCanonicalUuid(value: String): Boolean = try {
    UUID.fromString(value).toString() == value
} catch (_: IllegalArgumentException) {
    false
}
