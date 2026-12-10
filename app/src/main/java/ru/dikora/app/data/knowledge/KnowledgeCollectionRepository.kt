package ru.dikora.app.data.knowledge

import java.util.UUID

class KnowledgeCollectionRepository(
    private val storage: KnowledgeCollectionStorage,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    fun getAllCollections(): CollectionOperationResult<List<KnowledgeCollection>> = try {
        when (val loaded = storage.load()) {
            is CollectionLoadResult.Success -> CollectionOperationResult.Success(loaded.document.collections.toList())
            is CollectionLoadResult.Failure -> CollectionOperationResult.Failure(loaded.message)
        }
    } catch (error: Exception) {
        CollectionOperationResult.Failure(error.message ?: "Не удалось прочитать подборки.")
    }

    fun getCollection(collectionId: String): CollectionOperationResult<KnowledgeCollection> {
        if (collectionId.isBlank()) return CollectionOperationResult.Failure("ID подборки указан неверно.")
        return when (val all = getAllCollections()) {
            is CollectionOperationResult.Success -> all.value.firstOrNull { it.id == collectionId }
                ?.let { CollectionOperationResult.Success(it) }
                ?: CollectionOperationResult.Failure("Подборка не найдена.")
            is CollectionOperationResult.Failure -> all
            is CollectionOperationResult.Uncertain -> all
        }
    }

    /** Convenience for a new create attempt. On Uncertain, retry with that result's operationId. */
    fun createCollection(name: String, description: String? = null): CollectionOperationResult<KnowledgeCollection> {
        val id = try {
            newId()
        } catch (error: Exception) {
            return CollectionOperationResult.Failure(error.message ?: "Не удалось сформировать ID подборки.")
        }
        return createCollectionWithId(id, name, description)
    }

    /** Idempotent create/retry entry point. Reuse the same collectionId after an Uncertain outcome. */
    fun createCollectionWithId(
        collectionId: String,
        name: String,
        description: String? = null
    ): CollectionOperationResult<KnowledgeCollection> {
        val normalizedName = normalizeAndValidateName(name).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Название подборки некорректно.")
        }
        val normalizedDescription = normalizeAndValidateDescription(description).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Описание подборки некорректно.")
        }
        val collection = try {
            val now = clock()
            KnowledgeCollection(collectionId, normalizedName, normalizedDescription, now, now).also {
                validateCollectionDocument(CollectionDocument(collections = listOf(it)))
            }
        } catch (error: Exception) {
            return CollectionOperationResult.Failure(error.message ?: "Не удалось подготовить подборку.")
        }

        var result: KnowledgeCollection? = null
        return mutate(operationId = collectionId) { document ->
            val existing = document.collections.firstOrNull { it.id == collectionId }
            if (existing != null) {
                if (existing.name != normalizedName || existing.description != normalizedDescription) {
                    throw IllegalArgumentException("Этот ID уже использован для другой подборки.")
                }
                result = existing
                document
            } else {
                if (document.collections.size >= KNOWLEDGE_COLLECTIONS_MAX_COUNT) {
                    throw IllegalArgumentException("Можно создать не более $KNOWLEDGE_COLLECTIONS_MAX_COUNT подборок.")
                }
                result = collection
                document.copy(collections = document.collections + collection)
            }
        }.mapValue { requireNotNull(result) }
    }

    fun renameCollection(collectionId: String, name: String): CollectionOperationResult<KnowledgeCollection> {
        val normalizedName = normalizeAndValidateName(name).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Название подборки некорректно.")
        }
        return updateCollection(collectionId) { collection ->
            if (collection.name == normalizedName) collection
            else collection.copy(name = normalizedName, updatedAt = nextUpdatedAt(collection.updatedAt))
        }
    }

    fun updateDescription(collectionId: String, description: String?): CollectionOperationResult<KnowledgeCollection> {
        val normalizedDescription = normalizeAndValidateDescription(description).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Описание подборки некорректно.")
        }
        return updateCollection(collectionId) { collection ->
            if (collection.description == normalizedDescription) collection
            else collection.copy(description = normalizedDescription, updatedAt = nextUpdatedAt(collection.updatedAt))
        }
    }

    /** Updates both editable fields in one document mutation while preserving ID, article links and order. */
    fun updateDetails(
        collectionId: String,
        name: String,
        description: String?
    ): CollectionOperationResult<KnowledgeCollection> {
        val normalizedName = normalizeAndValidateName(name).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Название подборки некорректно.")
        }
        val normalizedDescription = normalizeAndValidateDescription(description).getOrElse {
            return CollectionOperationResult.Failure(it.message ?: "Описание подборки некорректно.")
        }
        return updateCollection(collectionId) { collection ->
            if (collection.name == normalizedName && collection.description == normalizedDescription) collection
            else collection.copy(
                name = normalizedName,
                description = normalizedDescription,
                updatedAt = nextUpdatedAt(collection.updatedAt)
            )
        }
    }

    fun deleteCollection(collectionId: String): CollectionOperationResult<Unit> {
        if (collectionId.isBlank()) return CollectionOperationResult.Failure("ID подборки указан неверно.")
        return mutate { document ->
            if (document.collections.none { it.id == collectionId }) throw IllegalArgumentException("Подборка не найдена.")
            document.copy(collections = document.collections.filterNot { it.id == collectionId })
        }.mapValue { Unit }
    }

    fun addArticle(collectionId: String, articleId: String): CollectionOperationResult<KnowledgeCollection> =
        addArticles(collectionId, listOf(articleId))

    /** Appends new IDs in their input order; duplicates are ignored and the whole batch is atomic. */
    fun addArticles(collectionId: String, articleIds: List<String>): CollectionOperationResult<KnowledgeCollection> {
        if (articleIds.any(String::isBlank)) {
            return CollectionOperationResult.Failure("ID статьи не может быть пустым или состоять только из пробелов.")
        }
        val uniqueInput = articleIds.distinct()
        return updateCollection(collectionId) { collection ->
            val existingIds = collection.articleIds.toHashSet()
            val additions = uniqueInput.filterNot(existingIds::contains)
            if (additions.isEmpty()) collection
            else {
                val updatedIds = collection.articleIds + additions
                if (updatedIds.size > KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT) {
                    throw IllegalArgumentException("В одной подборке может быть не более $KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT статей.")
                }
                collection.copy(articleIds = updatedIds, updatedAt = nextUpdatedAt(collection.updatedAt))
            }
        }
    }

    fun removeArticle(collectionId: String, articleId: String): CollectionOperationResult<KnowledgeCollection> {
        if (articleId.isBlank()) return CollectionOperationResult.Failure("ID статьи не может быть пустым или состоять только из пробелов.")
        return updateCollection(collectionId) { collection ->
            if (articleId !in collection.articleIds) collection
            else collection.copy(
                articleIds = collection.articleIds.filterNot { it == articleId },
                updatedAt = nextUpdatedAt(collection.updatedAt)
            )
        }
    }

    /** The supplied order must contain every current article ID exactly once. */
    fun reorderArticles(
        collectionId: String,
        orderedArticleIds: List<String>
    ): CollectionOperationResult<KnowledgeCollection> {
        if (orderedArticleIds.any(String::isBlank)) {
            return CollectionOperationResult.Failure("ID статьи не может быть пустым или состоять только из пробелов.")
        }
        if (orderedArticleIds.size > KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT) {
            return CollectionOperationResult.Failure("В одной подборке может быть не более $KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT статей.")
        }
        return updateCollection(collectionId) { collection ->
            if (orderedArticleIds.size != orderedArticleIds.distinct().size || orderedArticleIds.toSet() != collection.articleIds.toSet()) {
                throw IllegalArgumentException("Новый порядок должен содержать все статьи подборки ровно по одному разу.")
            }
            if (orderedArticleIds == collection.articleIds) collection
            else collection.copy(articleIds = orderedArticleIds.toList(), updatedAt = nextUpdatedAt(collection.updatedAt))
        }
    }

    private fun updateCollection(
        collectionId: String,
        transform: (KnowledgeCollection) -> KnowledgeCollection
    ): CollectionOperationResult<KnowledgeCollection> {
        if (collectionId.isBlank()) return CollectionOperationResult.Failure("ID подборки указан неверно.")
        var result: KnowledgeCollection? = null
        val write = mutate { document ->
            val existing = document.collections.firstOrNull { it.id == collectionId }
                ?: throw IllegalArgumentException("Подборка не найдена.")
            val updated = transform(existing)
            result = updated
            if (updated == existing) document else document.copy(
                collections = document.collections.map { if (it.id == collectionId) updated else it }
            )
        }
        return write.mapValue { requireNotNull(result) }
    }

    private fun mutate(
        operationId: String? = null,
        transform: (CollectionDocument) -> CollectionDocument
    ): CollectionOperationResult<CollectionDocument> = try {
        when (val write = storage.update(transform)) {
            is CollectionWriteResult.Updated -> CollectionOperationResult.Success(write.document)
            is CollectionWriteResult.NotWritten -> CollectionOperationResult.Failure(write.message)
            is CollectionWriteResult.Uncertain -> CollectionOperationResult.Uncertain(
                message = write.message,
                operationId = operationId,
                observedDocument = write.observedDocument
            )
        }
    } catch (error: Exception) {
        CollectionOperationResult.Uncertain(
            message = error.message ?: "Не удалось определить результат изменения подборок.",
            operationId = operationId
        )
    }

    private fun nextUpdatedAt(previous: Long): Long {
        if (previous == Long.MAX_VALUE) {
            throw IllegalStateException("Не удалось обновить дату: значение updatedAt уже достигло Long.MAX_VALUE.")
        }
        val current = clock()
        if (current < 0L) throw IllegalStateException("Системное время имеет неверное значение.")
        return if (current > previous) current else previous + 1L
    }

    private fun normalizeAndValidateName(name: String): Result<String> = runCatching {
        val normalized = name.trim()
        require(normalized.characterCount() in 1..KNOWLEDGE_COLLECTION_NAME_MAX_LENGTH) {
            "Название подборки должно содержать от 1 до $KNOWLEDGE_COLLECTION_NAME_MAX_LENGTH символов после удаления внешних пробелов."
        }
        normalized
    }

    private fun normalizeAndValidateDescription(description: String?): Result<String?> = runCatching {
        require(description == null || description.characterCount() <= KNOWLEDGE_COLLECTION_DESCRIPTION_MAX_LENGTH) {
            "Описание подборки не может быть длиннее $KNOWLEDGE_COLLECTION_DESCRIPTION_MAX_LENGTH символов."
        }
        description
    }

    private inline fun <T, R> CollectionOperationResult<T>.mapValue(transform: (T) -> R): CollectionOperationResult<R> = when (this) {
        is CollectionOperationResult.Success -> CollectionOperationResult.Success(transform(value))
        is CollectionOperationResult.Failure -> this
        is CollectionOperationResult.Uncertain -> this
    }
}
