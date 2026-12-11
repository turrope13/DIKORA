package ru.dikora.app.data.knowledge

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeCollectionRepositoryTest {
    private lateinit var context: Context
    private lateinit var collectionPreferences: SharedPreferences
    private lateinit var personalPreferences: SharedPreferences
    private lateinit var storage: FakeCollectionStorage
    private lateinit var repository: KnowledgeCollectionRepository
    private var now = 1_000L
    private var nextCollectionId = 1L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        collectionPreferences = context.getSharedPreferences(SharedPreferencesKnowledgeCollectionStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        personalPreferences = context.getSharedPreferences(SharedPreferencesKnowledgePersonalStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        collectionPreferences.edit().clear().commit()
        personalPreferences.edit().clear().commit()
        storage = FakeCollectionStorage()
        now = 1_000L
        nextCollectionId = 1L
        repository = repository(storage)
    }

    @After
    fun tearDown() {
        collectionPreferences.edit().clear().commit()
        personalPreferences.edit().clear().commit()
    }

    @Test
    fun createCollectionGeneratesUuidAndAllowsDuplicateNames() {
        val first = repository.createCollection("  Поездка  ").valueOrThrow()
        val second = repository.createCollection("Поездка").valueOrThrow()

        assertEquals("Поездка", first.name)
        assertNotEquals(first.id, second.id)
        assertTrue(first.id.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")))
        assertEquals(listOf("Поездка", "Поездка"), repository.getAllCollections().valueOrThrow().map { it.name })
    }

    @Test
    fun retryCreateWithSameIdIsIdempotentAndConflictingPayloadIsRejected() {
        val collectionId = uuid(90)
        val created = repository.createCollectionWithId(collectionId, "Одна операция").valueOrThrow()
        val retried = repository.createCollectionWithId(collectionId, "Одна операция").valueOrThrow()

        assertEquals(created, retried)
        assertEquals(1, repository.getAllCollections().valueOrThrow().count { it.id == collectionId })
        assertTrue(repository.createCollectionWithId(collectionId, "Другая операция").isFailure())
    }

    @Test
    fun renamePreservesIdAndValidatesTrimmedName() {
        val created = repository.createCollection("Старое имя").valueOrThrow()
        val renamed = repository.renameCollection(created.id, "  Новое имя  ").valueOrThrow()

        assertEquals(created.id, renamed.id)
        assertEquals("Новое имя", renamed.name)
        assertTrue(repository.renameCollection(created.id, "   ").isFailure())
    }

    @Test
    fun updateDetailsPreservesIdArticlesAndOrder() {
        val collection = repository.createCollection("Старое имя", "Старое описание").valueOrThrow()
        repository.addArticles(collection.id, listOf("second", "first")).valueOrThrow()

        val updated = repository.updateDetails(collection.id, "Новое имя", "Новое описание").valueOrThrow()

        assertEquals(collection.id, updated.id)
        assertEquals("Новое имя", updated.name)
        assertEquals("Новое описание", updated.description)
        assertEquals(listOf("second", "first"), updated.articleIds)
    }

    @Test
    fun addRemoveAndMultipleCollectionsKeepLinksIndependentAndUnique() {
        val first = repository.createCollection("Первая").valueOrThrow()
        val second = repository.createCollection("Вторая").valueOrThrow()
        repository.addArticles(first.id, listOf("archived-id", "unknown-id", "archived-id")).valueOrThrow()
        repository.addArticle(first.id, "archived-id").valueOrThrow()
        repository.addArticle(second.id, "archived-id").valueOrThrow()
        repository.addArticle(first.id, " padded-id ").valueOrThrow()

        assertEquals(listOf("archived-id", "unknown-id", " padded-id "), repository.getCollection(first.id).valueOrThrow().articleIds)
        assertEquals(listOf("archived-id"), repository.getCollection(second.id).valueOrThrow().articleIds)
        repository.removeArticle(first.id, "archived-id").valueOrThrow()
        assertEquals(listOf("unknown-id", " padded-id "), repository.getCollection(first.id).valueOrThrow().articleIds)
        assertEquals(listOf("archived-id"), repository.getCollection(second.id).valueOrThrow().articleIds)
    }

    @Test
    fun batchAddPreservesInputOrderAndJsonRoundTripUsesProductionStorage() {
        val production = SharedPreferencesKnowledgeCollectionStorage(context)
        val productionRepository = KnowledgeCollectionRepository(production, clock = { now }, newId = { uuid(1) })
        val collection = productionRepository.createCollectionWithId(uuid(1), "Порядок").valueOrThrow()
        productionRepository.addArticles(collection.id, listOf("third", "first", "second", "first")).valueOrThrow()

        val reopenedStorage = SharedPreferencesKnowledgeCollectionStorage(context)
        val reopened = KnowledgeCollectionRepository(reopenedStorage).getCollection(collection.id).valueOrThrow()
        assertEquals(listOf("third", "first", "second"), reopened.articleIds)
    }

    @Test
    fun reorderRequiresExactMembershipAndPersistsRequestedOrder() {
        val collection = repository.createCollection("Сортировка").valueOrThrow()
        repository.addArticles(collection.id, listOf("a", "b", "c")).valueOrThrow()
        now = 1_500L

        val reordered = repository.reorderArticles(collection.id, listOf("c", "a", "b")).valueOrThrow()
        assertEquals(listOf("c", "a", "b"), reordered.articleIds)
        assertEquals(1_500L, reordered.updatedAt)
        assertTrue(repository.reorderArticles(collection.id, listOf("c", "a", "a")).isFailure())
        assertTrue(repository.reorderArticles(collection.id, listOf("a", "b")).isFailure())
        assertEquals(listOf("c", "a", "b"), repository.getCollection(collection.id).valueOrThrow().articleIds)
    }

    @Test
    fun updatedAtChangesOnlyWhenDataActuallyChanges() {
        val collection = repository.createCollection("Список").valueOrThrow()
        now = 1_100L
        val added = repository.addArticle(collection.id, "article").valueOrThrow()
        assertEquals(1_100L, added.updatedAt)

        now = 1_200L
        val repeated = repository.addArticle(collection.id, "article").valueOrThrow()
        assertEquals(added.updatedAt, repeated.updatedAt)
        val unchangedName = repository.renameCollection(collection.id, "Список").valueOrThrow()
        assertEquals(added.updatedAt, unchangedName.updatedAt)
        val removed = repository.removeArticle(collection.id, "not-linked").valueOrThrow()
        assertEquals(added.updatedAt, removed.updatedAt)
    }

    @Test
    fun collectionDeletionDoesNotTouchOtherCollectionsOrPersonalRecords() {
        val personalJson = "[{\"articleId\":\"article\",\"isFavorite\":true,\"note\":\"my note\",\"isSavedOffline\":true,\"lastViewedAt\":123}]"
        personalPreferences.edit().putString("personal_v1", personalJson).commit()
        val first = repository.createCollection("Удаляемая").valueOrThrow()
        val other = repository.createCollection("Остаётся").valueOrThrow()
        repository.addArticle(first.id, "article").valueOrThrow()
        val otherUpdated = repository.addArticle(other.id, "unresolved-id").valueOrThrow()

        repository.deleteCollection(first.id).valueOrThrow()

        assertEquals(listOf(otherUpdated), repository.getAllCollections().valueOrThrow())
        assertEquals(personalJson, personalPreferences.getString("personal_v1", null))
    }

    @Test
    fun invalidAndOverLimitNamesDescriptionsAndArticleCountsFailWithoutTruncation() {
        assertTrue(repository.createCollection("x".repeat(81)).isFailure())
        assertTrue(repository.createCollection("Название", "d".repeat(501)).isFailure())
        val collection = repository.createCollection("Допустимое").valueOrThrow()
        val tooMany = (1..501).map { "id-$it" }
        assertTrue(repository.addArticles(collection.id, tooMany).isFailure())
        assertTrue(repository.getCollection(collection.id).valueOrThrow().articleIds.isEmpty())

        val accepted = repository.createCollection("x".repeat(80), "d".repeat(500)).valueOrThrow()
        assertEquals(80, accepted.name.length)
        assertEquals(500, accepted.description?.length)
    }

    @Test
    fun whitespaceOnlyArticleIdIsRejectedAndLegacyLinkIsNotSilentlyRemoved() {
        val collection = repository.createCollection("Список").valueOrThrow()
        assertTrue(repository.addArticle(collection.id, "   ").isFailure())
        assertTrue(repository.getCollection(collection.id).valueOrThrow().articleIds.isEmpty())

        val legacyJson = "{\"schemaVersion\":1,\"collections\":[${collectionJson(collection.id, collection.name, listOf("   "))}]}"
        collectionPreferences.edit().putString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, legacyJson).commit()
        assertTrue(SharedPreferencesKnowledgeCollectionStorage(context).load() is CollectionLoadResult.Failure)
        assertEquals(legacyJson, collectionPreferences.getString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, null))
    }

    @Test
    fun collectionLimitAndMissingCollectionHaveClearFailures() {
        storage.document = CollectionDocument(collections = (0 until KNOWLEDGE_COLLECTIONS_MAX_COUNT).map { collection("list-$it") })
        assertTrue(repository.createCollection("101-я").isFailure())
        assertTrue(repository.getCollection(uuid(99)).isFailure())
        assertTrue(repository.deleteCollection(uuid(99)).isFailure())
    }

    @Test
    fun corruptedJsonAndDuplicateIdsAreRejectedAndNotOverwritten() {
        val actualStorage = SharedPreferencesKnowledgeCollectionStorage(context)
        val broken = "{not-json"
        collectionPreferences.edit().putString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, broken).commit()
        assertTrue(actualStorage.load() is CollectionLoadResult.Failure)
        assertTrue(KnowledgeCollectionRepository(actualStorage).createCollection("Не перезаписывать").isFailure())
        assertEquals(broken, collectionPreferences.getString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, null))

        val duplicateCollectionJson = "{\"schemaVersion\":1,\"collections\":[${collectionJson(uuid(1), "Один")},${collectionJson(uuid(1), "Два")}] }"
        collectionPreferences.edit().putString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, duplicateCollectionJson).commit()
        assertTrue(actualStorage.load() is CollectionLoadResult.Failure)
        assertEquals(duplicateCollectionJson, collectionPreferences.getString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, null))

        val duplicateArticleJson = documentJson(listOf(collectionJson(uuid(2), "Articles", listOf("same", "same"))))
        collectionPreferences.edit().putString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, duplicateArticleJson).commit()
        assertTrue(actualStorage.load() is CollectionLoadResult.Failure)
        assertEquals(duplicateArticleJson, collectionPreferences.getString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, null))
    }

    @Test
    fun successfulCommitThenReadBackFailureIsUncertainAndRetryDoesNotDuplicate() {
        val faultingPreferences = FaultingCollectionPreferences(collectionPreferences).apply {
            readFailuresAfterNextCommit = 2
        }
        val faultingStorage = SharedPreferencesKnowledgeCollectionStorage(faultingPreferences)
        val retryId = uuid(44)
        val firstAttempt = KnowledgeCollectionRepository(faultingStorage, clock = { now })
            .createCollectionWithId(retryId, "Retry-safe")

        val uncertain = firstAttempt as CollectionOperationResult.Uncertain
        assertEquals(retryId, uncertain.operationId)
        val rawAfterCommit = collectionPreferences.getString(SharedPreferencesKnowledgeCollectionStorage.COLLECTIONS_KEY, null)
        assertTrue(rawAfterCommit?.contains(retryId) == true)

        val retry = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .createCollectionWithId(retryId, "Retry-safe").valueOrThrow()
        assertEquals(retryId, retry.id)
        assertEquals(1, KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .getAllCollections().valueOrThrow().count { it.id == retryId })
    }

    @Test
    fun transientReadBackFailureIsRetriedBeforeReturning() {
        val faultingPreferences = FaultingCollectionPreferences(collectionPreferences).apply {
            readFailuresAfterNextCommit = 1
        }
        val collectionId = uuid(47)
        val result = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(faultingPreferences), clock = { now })
            .createCollectionWithId(collectionId, "Transient read")

        val success = result as CollectionOperationResult.Success
        assertEquals(collectionId, success.value.id)
        assertEquals(1, KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .getAllCollections().valueOrThrow().count { it.id == collectionId })
    }

    @Test
    fun commitFalseThenReadBackOfWrittenStateReturnsUncertainAndRetryIsIdempotent() {
        val faultingPreferences = FaultingCollectionPreferences(collectionPreferences).apply {
            returnFalseAfterApplyingCommit = true
        }
        val storageWithFalseCommit = SharedPreferencesKnowledgeCollectionStorage(faultingPreferences)
        val retryId = uuid(45)
        val firstAttempt = KnowledgeCollectionRepository(storageWithFalseCommit, clock = { now })
            .createCollectionWithId(retryId, "Commit false")

        val uncertain = firstAttempt as CollectionOperationResult.Uncertain
        assertEquals(retryId, uncertain.operationId)
        assertEquals(listOf(retryId), uncertain.observedDocument?.collections?.map { it.id })
        val retry = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .createCollectionWithId(retryId, "Commit false").valueOrThrow()
        assertEquals(retryId, retry.id)
        assertEquals(1, KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .getAllCollections().valueOrThrow().count { it.id == retryId })
    }

    @Test
    fun identicalRetryDoesNotReportSuccessWithoutAnotherConfirmedCommit() {
        val id = uuid(47)
        val faulting = FaultingCollectionPreferences(collectionPreferences)
        val repo = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(faulting), clock = { now })
        faulting.returnFalseAfterApplyingCommit = true
        assertTrue(repo.createCollectionWithId(id, "Retry") is CollectionOperationResult.Uncertain)
        faulting.returnFalseWithoutApplyingCommit = true
        val second = repo.createCollectionWithId(id, "Retry") as CollectionOperationResult.Uncertain
        assertEquals(id, second.operationId)
        assertEquals(id, repo.createCollectionWithId(id, "Retry").valueOrThrow().id)
        assertEquals(1, repo.getAllCollections().valueOrThrow().size)
    }

    @Test
    fun commitFalseAndUnchangedReadBackIsReportedAsNotWritten() {
        val faultingPreferences = FaultingCollectionPreferences(collectionPreferences).apply {
            returnFalseWithoutApplyingCommit = true
        }
        val result = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(faultingPreferences), clock = { now })
            .createCollectionWithId(uuid(46), "Not committed")

        assertTrue(result is CollectionOperationResult.Failure)
        assertTrue(SharedPreferencesKnowledgeCollectionStorage(context).load().let {
            it is CollectionLoadResult.Success && it.document.collections.isEmpty()
        })
    }

    @Test
    fun longMaxValueUpdatedAtFailsWithoutChangingDocument() {
        val collection = collection("max-date").copy(updatedAt = Long.MAX_VALUE)
        storage.document = CollectionDocument(collections = listOf(collection))

        val result = repository.renameCollection(collection.id, "Новое имя")

        assertTrue(result is CollectionOperationResult.Failure)
        assertEquals(collection, storage.document.collections.single())
    }

    @Test
    fun twoProductionStorageInstancesSerializeConcurrentAddsWithoutLosingEither() {
        val firstStorage = SharedPreferencesKnowledgeCollectionStorage(context)
        val secondStorage = SharedPreferencesKnowledgeCollectionStorage(context)
        val collectionId = uuid(70)
        val firstRepository = KnowledgeCollectionRepository(firstStorage)
        val secondRepository = KnowledgeCollectionRepository(secondStorage)
        firstRepository.createCollectionWithId(collectionId, "Параллельная").valueOrThrow()

        val start = CountDownLatch(1)
        val finished = CountDownLatch(2)
        val firstFailure = AtomicReference<Throwable?>(null)
        val secondFailure = AtomicReference<Throwable?>(null)
        val firstThread = Thread {
            try {
                start.await()
                check(firstRepository.addArticle(collectionId, "parallel-a") is CollectionOperationResult.Success)
            } catch (error: Throwable) {
                firstFailure.set(error)
            } finally {
                finished.countDown()
            }
        }
        val secondThread = Thread {
            try {
                start.await()
                check(secondRepository.addArticle(collectionId, "parallel-b") is CollectionOperationResult.Success)
            } catch (error: Throwable) {
                secondFailure.set(error)
            } finally {
                finished.countDown()
            }
        }
        firstThread.start()
        secondThread.start()
        start.countDown()
        assertTrue(finished.await(5, TimeUnit.SECONDS))
        firstFailure.get()?.let { throw AssertionError(it) }
        secondFailure.get()?.let { throw AssertionError(it) }

        val links = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
            .getCollection(collectionId).valueOrThrow().articleIds.toSet()
        assertEquals(setOf("parallel-a", "parallel-b"), links)
    }

    private fun repository(targetStorage: KnowledgeCollectionStorage) = KnowledgeCollectionRepository(
        storage = targetStorage,
        clock = { now },
        newId = {
            val generated = nextCollectionId++
            uuid(generated)
        }
    )

    private fun uuid(value: Long) = "00000000-0000-4000-8000-${value.toString().padStart(12, '0')}"

    private fun collection(idSuffix: String) = KnowledgeCollection(
        id = uuid(idSuffix.hashCode().toLong().and(0xffffffffffffL)),
        name = "Список $idSuffix", createdAt = 0L, updatedAt = 0L
    )

    private fun documentJson(collections: List<String>) =
        "{\"schemaVersion\":1,\"collections\":[${collections.joinToString(",")}] }"

    private fun collectionJson(id: String, name: String, articleIds: List<String> = emptyList()) =
        "{\"id\":\"$id\",\"name\":\"$name\",\"description\":null,\"createdAt\":0,\"updatedAt\":0,\"articleIds\":[${articleIds.joinToString(",") { "\"$it\"" }}]}"

    private fun <T> CollectionOperationResult<T>.valueOrThrow(): T = when (this) {
        is CollectionOperationResult.Success -> value
        is CollectionOperationResult.Failure -> throw AssertionError(message)
        is CollectionOperationResult.Uncertain -> throw AssertionError("Неопределённый исход: $message")
    }

    private fun CollectionOperationResult<*>.isFailure(): Boolean = this is CollectionOperationResult.Failure

    private class FakeCollectionStorage : KnowledgeCollectionStorage {
        var document = CollectionDocument()
        var failLoad = false
        var failWrite = false

        @Synchronized
        override fun load(): CollectionLoadResult = if (failLoad) {
            CollectionLoadResult.Failure("Повреждённый тестовый документ.")
        } else {
            try {
                validateCollectionDocument(document)
                CollectionLoadResult.Success(document)
            } catch (error: Exception) {
                CollectionLoadResult.Failure(error.message ?: "Повреждённый тестовый документ.")
            }
        }

        @Synchronized
        override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult {
            if (failLoad) return CollectionWriteResult.NotWritten("Повреждённый тестовый документ.")
            val before = document
            val changed = try {
                transform(before).also(::validateCollectionDocument)
            } catch (error: Exception) {
                return CollectionWriteResult.NotWritten(error.message ?: "Изменение отклонено.", before)
            }
            if (changed == before) return CollectionWriteResult.Updated(before)
            if (failWrite) return CollectionWriteResult.NotWritten("Ошибка записи для теста.", before)
            document = changed
            return CollectionWriteResult.Updated(document)
        }
    }

    private class FaultingCollectionPreferences(
        private val delegate: SharedPreferences
    ) : CollectionPreferences {
        var readFailuresAfterNextCommit = 0
        var returnFalseAfterApplyingCommit = false
        var returnFalseWithoutApplyingCommit = false
        private var pendingReadFailures = 0

        @Synchronized
        override fun getString(key: String): String? {
            if (pendingReadFailures > 0) {
                pendingReadFailures -= 1
                throw IllegalStateException("Injected read-back failure")
            }
            return delegate.getString(key, null)
        }

        @Synchronized
        override fun commitString(key: String, value: String): Boolean {
            if (returnFalseWithoutApplyingCommit) {
                returnFalseWithoutApplyingCommit = false
                return false
            }
            val committed = delegate.edit().putString(key, value).commit()
            if (readFailuresAfterNextCommit > 0) {
                pendingReadFailures = readFailuresAfterNextCommit
                readFailuresAfterNextCommit = 0
            }
            if (returnFalseAfterApplyingCommit) {
                returnFalseAfterApplyingCommit = false
                return false
            }
            return committed
        }
    }
}
