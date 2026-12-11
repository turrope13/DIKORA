package ru.dikora.app.data.knowledge


class KnowledgeRepository(
    private val catalogStorage: KnowledgeCatalogStorage,
    private val personalStorage: KnowledgePersonalStorage,
    private val catalogProvider: KnowledgeCatalogProvider
) {
    private val articleOrder = KnowledgeArticleOrder()

    fun load(): KnowledgeLoadResult {
        return try {
        var syncWarning: String? = null
        val (storedCatalogState, syncedCatalog) = synchronized(catalogUpdateLock) {
            val stored = catalogStorage.load()
            stored to syncBundledCatalog(stored) { syncWarning = it }
        }
        val catalog = when (val synced = syncedCatalog) {
            is KnowledgeCatalogLoadResult.Success -> synced.catalog
            is KnowledgeCatalogLoadResult.Failure -> return KnowledgeLoadResult.Failure(synced.message)
        } ?: return KnowledgeLoadResult.Failure("Встроенный каталог знаний пуст.")
        val personalResult = readValidatedPersonal()
        val personalRecords = (personalResult as? KnowledgePersonalLoadResult.Success)?.records.orEmpty()
        val personal = personalRecords.associateBy { it.articleId }
        val ids = catalog.articles.map { it.id }
        if (ids.any { it.isBlank() } || ids.toSet().size != ids.size) {
            return KnowledgeLoadResult.Failure("Каталог содержит пустые или неоднозначные ID материалов.")
        }
        val entries = articleOrder.sorted(catalog).map { article ->
            KnowledgeEntry(article, personal[article.id] ?: KnowledgePersonalRecord(articleId = article.id))
        }
        KnowledgeLoadResult.Success(
            entries = entries,
            catalogRevision = catalog.revision,
            personalWarning = (personalResult as? KnowledgePersonalLoadResult.Failure)?.message,
            catalogWarning = listOfNotNull((storedCatalogState as? KnowledgeCatalogLoadResult.Failure)?.message,
                syncWarning).distinct().joinToString(" ").ifBlank { null },
            personalRecords = personalRecords
        )
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        KnowledgeLoadResult.Failure("Не удалось загрузить библиотеку: ${error.message ?: "непредвиденная ошибка чтения каталога."}")
    }

    }

    /** Validate all rows, even when a storage implementation returns a malformed success. */
    private fun readValidatedPersonal(): KnowledgePersonalLoadResult = when (val loaded = personalStorage.load()) {
        is KnowledgePersonalLoadResult.Success -> try {
            validatePersonalRecords(loaded.records)
            loaded
        } catch (error: IllegalArgumentException) {
            KnowledgePersonalLoadResult.Failure(
                "Личная библиотека содержит некорректные записи. Исходные данные не изменены. " +
                    error.message.orEmpty()
            )
        }
        is KnowledgePersonalLoadResult.Failure -> loaded
    }

    /** Reads raw personal rows independently of the catalogue, preserving retired article IDs. */
    fun loadPersonalRecords(): Result<List<KnowledgePersonalRecord>> = when (val loaded = readValidatedPersonal()) {
        is KnowledgePersonalLoadResult.Success -> Result.success(loaded.records)
        is KnowledgePersonalLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
    }

    /** Reads the raw personal record by stable ID, including records whose article left the catalogue. */
    fun loadPersonalRecord(articleId: String): Result<KnowledgePersonalRecord> {
        if (articleId.isBlank()) return Result.failure(IllegalArgumentException("ID статьи указан неверно."))
        return when (val loaded = readValidatedPersonal()) {
            is KnowledgePersonalLoadResult.Success -> {
                val matches = loaded.records.filter { it.articleId == articleId }
                if (matches.size > 1) Result.failure(IllegalStateException("Личная запись имеет неоднозначный ID."))
                else Result.success(matches.singleOrNull() ?: KnowledgePersonalRecord(articleId))
            }
            is KnowledgePersonalLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
        }
    }

    fun openArticle(articleId: String): Result<KnowledgeEntry> {
        if (articleId.isBlank()) return Result.failure(IllegalArgumentException("ID статьи указан неверно."))
        val article = when (val loaded = syncBundledCatalog()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog?.articles?.singleOrNull { it.id == articleId }
                ?: return Result.failure(IllegalArgumentException("Материал не найден или его ID неоднозначен."))
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        // The article was already resolved above; avoid loading/sorting the whole catalogue again.
        val viewed = updateKnownPersonal(articleId) {
            val previous = it.lastViewedAt ?: 0L
            val next = if (previous == Long.MAX_VALUE) previous else previous + 1L
            it.copy(lastViewedAt = maxOf(System.currentTimeMillis(), next))
        }
        val personal = viewed.getOrElse {
            // Reading reference material must not depend on a successful history write.
            loadPersonalRecord(articleId).getOrElse { KnowledgePersonalRecord(articleId) }
        }
        return Result.success(KnowledgeEntry(article, personal))
    }

    fun setFavorite(articleId: String, favorite: Boolean): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) { it.copy(isFavorite = favorite) }

    fun saveNote(articleId: String, note: String): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) { it.copy(note = note.trim()) }

    fun setSavedOffline(articleId: String, saved: Boolean): Result<KnowledgePersonalRecord> =
        updatePersonal(articleId) { it.copy(isSavedOffline = saved) }

    /** Replaces catalogue content by stable ID while retaining retired content as archived entries. */
    fun updateCatalog(incoming: KnowledgeCatalog): Result<Unit> = synchronized(catalogUpdateLock) {
        val current = when (val loaded = catalogStorage.load()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        if (current != null && incoming.revision <= current.revision) {
            return Result.failure(IllegalArgumentException("Новая версия каталога должна быть выше текущей."))
        }
        if (incoming.revision <= 0 || incoming.articles.isEmpty()) {
            return Result.failure(IllegalArgumentException("Новая версия каталога должна содержать материалы."))
        }
        val incomingIds = incoming.articles.mapTo(mutableSetOf()) { it.id }
        if (incomingIds.size != incoming.articles.size || incomingIds.any { it.isBlank() }) {
            return Result.failure(IllegalArgumentException("Каталог содержит пустые или повторяющиеся ID материалов."))
        }
        val merged = incoming.copy(
            articles = incoming.articles.map { it.copy(catalogRevision = incoming.revision) } +
                current?.articles.orEmpty().filterNot { it.id in incomingIds }.map { it.copy(isArchived = true) }
        )
        return when (val write = catalogStorage.replace(merged)) {
            KnowledgeWriteResult.Updated -> Result.success(Unit)
            is KnowledgeWriteResult.Failure -> Result.failure(IllegalStateException(write.message))
        }
    }

    private fun syncBundledCatalog(stored: KnowledgeCatalogLoadResult? = null,
        onWarning: (String) -> Unit = {}): KnowledgeCatalogLoadResult = synchronized(catalogUpdateLock) {
        val current = stored ?: catalogStorage.load()
        val bundledResult = catalogProvider.load()
        if (current is KnowledgeCatalogLoadResult.Failure) {
            // Keep the damaged stored document untouched, but still make bundled offline articles readable.
            return bundledResult.fold(
                onSuccess = { KnowledgeCatalogLoadResult.Success(it) },
                onFailure = { KnowledgeCatalogLoadResult.Failure(current.message) }
            )
        }
        if (bundledResult.isFailure) {
            val existing = (current as KnowledgeCatalogLoadResult.Success).catalog
            if (existing != null) {
                onWarning("Не удалось проверить встроенный каталог. Используется сохранённая версия ${existing.revision}.")
                return KnowledgeCatalogLoadResult.Success(existing)
            }
            return KnowledgeCatalogLoadResult.Failure(bundledResult.exceptionOrNull()?.message ?: "Не удалось открыть встроенную библиотеку.")
        }
        val bundled = bundledResult.getOrThrow()
        val existing = (current as KnowledgeCatalogLoadResult.Success).catalog
        if (existing == null) {
            return when (val write = catalogStorage.replace(bundled)) {
                KnowledgeWriteResult.Updated -> KnowledgeCatalogLoadResult.Success(bundled)
                is KnowledgeWriteResult.Failure -> {
                    onWarning("Не удалось сохранить встроенный каталог версии ${bundled.revision}. " +
                        "Материалы доступны из приложения, сохранение каталога не подтверждено. ${write.message}")
                    KnowledgeCatalogLoadResult.Success(bundled)
                }
            }
        }
        if (bundled.revision <= existing.revision) return KnowledgeCatalogLoadResult.Success(existing)
        val result = updateCatalog(bundled)
        return if (result.isSuccess) {
            val observed = catalogStorage.load()
            if (observed is KnowledgeCatalogLoadResult.Success && observed.catalog?.revision == bundled.revision) {
                observed
            } else {
                // A successful write response alone cannot establish that the new snapshot is readable.
                onWarning("Не удалось подтвердить чтение каталога версии ${bundled.revision}. " +
                    "Используется ранее прочитанная версия ${existing.revision}.")
                KnowledgeCatalogLoadResult.Success(existing)
            }
        } else {
            // Preserve readable offline data when an app-bundled catalogue upgrade cannot be committed.
            onWarning("Не удалось сохранить обновление каталога до версии ${bundled.revision}. Используется сохранённая версия ${existing.revision}.")
            KnowledgeCatalogLoadResult.Success(existing)
        }
    }

    private companion object {
        val catalogUpdateLock = Any()
    }

    private fun updatePersonal(articleId: String, transform: (KnowledgePersonalRecord) -> KnowledgePersonalRecord): Result<KnowledgePersonalRecord> {
        val articles = when (val loaded = syncBundledCatalog()) {
            is KnowledgeCatalogLoadResult.Success -> loaded.catalog?.articles.orEmpty()
            is KnowledgeCatalogLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        if (articleId.isBlank() || articles.count { it.id == articleId } != 1) {
            return Result.failure(IllegalArgumentException("Материал не найден или его ID неоднозначен."))
        }
        return updateKnownPersonal(articleId, transform)
    }

    private fun updateKnownPersonal(articleId: String, transform: (KnowledgePersonalRecord) -> KnowledgePersonalRecord): Result<KnowledgePersonalRecord> {
        var updatedRecord: KnowledgePersonalRecord? = null
        return when (val write = personalStorage.update { records ->
            // Validate before the transform so a malformed unrelated record cannot be silently retained.
            validatePersonalRecords(records)
            val matches = records.filter { it.articleId == articleId }
            val existing = matches.singleOrNull() ?: KnowledgePersonalRecord(articleId)
            val changed = transform(existing).copy(articleId = articleId)
            updatedRecord = changed
            records.filterNot { it.articleId == articleId } + changed
        }) {
            KnowledgeWriteResult.Updated -> Result.success(requireNotNull(updatedRecord))
            is KnowledgeWriteResult.Failure -> Result.failure(IllegalStateException(write.message))
        }
    }
}
