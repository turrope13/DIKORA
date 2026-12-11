package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeRepositoryTest {
    private lateinit var context: Context
    private lateinit var catalogPreferences: android.content.SharedPreferences
    private lateinit var personalPreferences: android.content.SharedPreferences
    private lateinit var catalog: KnowledgeCatalog
    private lateinit var repository: KnowledgeRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        catalogPreferences = context.getSharedPreferences(SharedPreferencesKnowledgeCatalogStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        personalPreferences = context.getSharedPreferences(SharedPreferencesKnowledgePersonalStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        catalogPreferences.edit().clear().commit()
        personalPreferences.edit().clear().commit()
        catalog = KnowledgeCatalog(1, listOf(
            article("fish-perch-eu", "Окунь", KnowledgeCategory.FISH, "Пресная рыба", "Полосатая рыба; сезонные признаки."),
            article("mammal-fox", "Лисица", KnowledgeCategory.MAMMALS, "Лесной зверь", "Следы лисицы на снегу."),
            article("safety-water", "Безопасность у воды", KnowledgeCategory.SAFETY, "План действий", "Холодная вода требует осторожности.")
        ))
        repository = newRepository(catalog)
    }

    @After
    fun tearDown() {
        catalogPreferences.edit().clear().commit()
        personalPreferences.edit().clear().commit()
    }

    @Test
    fun catalogueUpgradeKeepsBundledArchiveFlagsAndPersonalNotes() {
        repository.setFavorite("fish-perch-eu", true).getOrThrow()
        repository.saveNote("fish-perch-eu", "Личная заметка").getOrThrow()
        val archived = catalog.articles.first().copy(isArchived = true)
        repository.updateCatalog(catalog.copy(revision = 2, articles = listOf(archived))).getOrThrow()
        val result = repository.openArticle(archived.id).getOrThrow()
        assertTrue(result.article.isArchived)
        assertTrue(result.personal.isFavorite)
        assertEquals("Личная заметка", result.personal.note)
    }

    @Test
    fun offlineIdentifierExplainsKnownAndUnknownTraitsAndComparisonIsBounded() {
        val template = catalog.articles.first().copy(
            summary = "Тёмные полосы на боках", regions = setOf(KnowledgeRegion.NORTHWEST)
        )
        val entry = KnowledgeEntry(template, KnowledgePersonalRecord(template.id))
        val archived = entry.copy(article = template.copy(id = "archived", isArchived = true))
        val candidates = identifyKnowledgeCandidates(
            listOf(entry, archived), "темные полосы, красный хвост", KnowledgeCategory.FISH, KnowledgeRegion.NORTHWEST
        )
        assertEquals(listOf("темные полосы"), candidates.single().matchedTraits)
        assertEquals(listOf("красный хвост"), candidates.single().unconfirmedTraits)
        assertTrue(candidates.single().regionRecorded)
        val selected = listOf("a", "b", "c", "d")
        assertEquals(selected, toggleKnowledgeComparison(selected, "e"))
        assertEquals(listOf("a", "c", "d"), toggleKnowledgeComparison(selected, "b"))
    }

    @Test
    fun russianCatalogFacetsAndPhotosAreConsistent() {
        val bundled = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(KnowledgeCategory.entries.toSet(), bundled.articles.map { it.category }.toSet())
        assertEquals(bundled.articles.size, bundled.articles.map { it.id }.toSet().size)
        val entries = bundled.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        val perch = searchKnowledge(entries, query = "Perca fluviatilis", region = KnowledgeRegion.NORTHWEST, withPhoto = true).single()
        assertEquals("fish-perch-eu", perch.article.id)
        assertTrue(searchKnowledge(entries, region = KnowledgeRegion.CHUKOTKA, query = "Perca fluviatilis").isEmpty())
        assertTrue(entries.single { it.article.id == "amphibians-alpine-newt" }.article.isArchived)
        val credits = context.assets.open("knowledge/photo-credits.json").bufferedReader().use { org.json.JSONObject(it.readText()) }
        for (entry in entries.filter { it.article.imageAssetPath != null }) {
            val path = checkNotNull(entry.article.imageAssetPath)
            if (!path.startsWith("knowledge/photos/")) continue
            val row = credits.getJSONObject(entry.article.id)
            assertEquals(path, row.getString("assetPath"))
            assertTrue(row.getBoolean("identityReviewed"))
            val gallery = row.optJSONArray("gallery")
            val photos = listOf(row) + List(gallery?.length() ?: 0) { i -> checkNotNull(gallery).getJSONObject(i) }
            assertEquals(photos.size, photos.map { it.getString("assetPath") }.toSet().size)
            for (photo in photos) {
                val bytes = context.assets.open(photo.getString("assetPath")).use { it.readBytes() }
                val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                assertEquals(hash, photo.getString("sha256"))
                assertTrue(photo.getString("licenseUrl").startsWith("https://creativecommons.org/"))
            }
        }
        assertTrue(credits.length() > 0)
        val steller = searchKnowledge(entries, query = "Eumetopias jubatus", regionQuery = "Камчатский край").single()
        assertEquals(setOf(KnowledgeEvidenceKind.TAXONOMY, KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES),
            steller.article.evidence.map { it.kind }.toSet())
        assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, steller.article.sourceStatus)

        val persisted = SharedPreferencesKnowledgeCatalogStorage(context)
        assertEquals(KnowledgeWriteResult.Updated, persisted.replace(bundled))
        assertEquals(bundled, (persisted.load() as KnowledgeCatalogLoadResult.Success).catalog)
    }

    @Test
    fun syntheticCatalogSizesSupportCombinedSearch() {
        val template = catalog.articles.first().copy(scientificName = "Perca fluviatilis", regions = setOf(KnowledgeRegion.NORTHWEST))
        for (size in listOf(1_000, 5_000, 10_000)) {
            val entries = List(size) { index ->
                val item = template.copy(id = "sample-$index", regions = if (index % 10 == 0) template.regions else emptySet())
                KnowledgeEntry(item, KnowledgePersonalRecord(item.id))
            }
            val start = System.nanoTime()
            val found = searchKnowledge(entries, query = "perca", region = KnowledgeRegion.NORTHWEST)
            println("KNOWLEDGE: $size записей, ${(System.nanoTime() - start) / 1_000_000} мс")
            assertEquals(size / 10, found.size)
        }
    }

    @Test
    fun searchFindsTitlesAndFullArticleContent_andCategoryFilterWorks() {
        val entries = (repository.load() as KnowledgeLoadResult.Success).entries

        assertEquals(listOf("fish-perch-eu"), searchKnowledge(entries, query = "окун").map { it.article.id })
        assertEquals(listOf("mammal-fox"), searchKnowledge(entries, query = "следы лисицы").map { it.article.id })
        assertEquals(listOf("safety-water"), searchKnowledge(entries, category = KnowledgeCategory.SAFETY).map { it.article.id })
    }

    @Test
    fun favoriteAndPersonalNoteAreStoredAndCanBeReopened() {
        repository.setFavorite("fish-perch-eu", true).getOrThrow()
        repository.saveNote("fish-perch-eu", "Наблюдал у каменистого берега").getOrThrow()

        val reopened = newRepository(catalog)
        val entry = (reopened.load() as KnowledgeLoadResult.Success).entries.single { it.article.id == "fish-perch-eu" }
        assertTrue(entry.personal.isFavorite)
        assertEquals("Наблюдал у каменистого берега", entry.personal.note)
        assertEquals(listOf("fish-perch-eu"), searchKnowledge((reopened.load() as KnowledgeLoadResult.Success).entries, favoritesOnly = true).map { it.article.id })
    }

    @Test
    fun openingArticleAddsItToRecentlyViewed() {
        repository.openArticle("mammal-fox").getOrThrow()
        val entries = (repository.load() as KnowledgeLoadResult.Success).entries
        assertEquals("mammal-fox", recentKnowledge(entries).single().article.id)
    }

    @Test
    fun catalogueUpdatePreservesStableIdsAndPersonalData() {
        repository.setFavorite("fish-perch-eu", true).getOrThrow()
        repository.saveNote("fish-perch-eu", "Моя заметка").getOrThrow()
        val updated = KnowledgeCatalog(2, listOf(
            article("fish-perch-eu", "Окунь речной", KnowledgeCategory.FISH, "Обновлённое описание", "Новое содержание", revision = 2),
            article("plant-pine", "Сосна", KnowledgeCategory.PLANTS, "Хвойное дерево", "Новая базовая заметка", revision = 2)
        ))

        repository.updateCatalog(updated).getOrThrow()
        val entries = (repository.load() as KnowledgeLoadResult.Success).entries
        val perch = entries.single { it.article.id == "fish-perch-eu" }

        assertEquals("fish-perch-eu", perch.article.id)
        assertEquals("Новое содержание", perch.article.body)
        assertTrue(perch.personal.isFavorite)
        assertEquals("Моя заметка", perch.personal.note)
        assertTrue(entries.any { it.article.id == "mammal-fox" && it.article.isArchived })
    }

    @Test
    fun personalStorageReopenKeepsOfflineBookmarkAndRecentTimestamp() {
        repository.setSavedOffline("safety-water", true).getOrThrow()
        repository.openArticle("safety-water").getOrThrow()
        val entry = (newRepository(catalog).load() as KnowledgeLoadResult.Success).entries.single { it.article.id == "safety-water" }

        assertTrue(entry.personal.isSavedOffline)
        assertTrue((entry.personal.lastViewedAt ?: 0L) > 0L)
    }

    @Test
    fun stableIdsDoNotChangeAcrossContentUpdate() {
        val before = (repository.load() as KnowledgeLoadResult.Success).entries.map { it.article.id }.toSet()
        repository.updateCatalog(KnowledgeCatalog(2, listOf(article("fish-perch-eu", "Окунь", KnowledgeCategory.FISH, "Изменено", "Текст", revision = 2)))).getOrThrow()
        val after = (repository.load() as KnowledgeLoadResult.Success).entries.map { it.article.id }.toSet()

        assertTrue("Updated article retains its ID", "fish-perch-eu" in before && "fish-perch-eu" in after)
        assertEquals(before, after)
    }

    @Test
    fun corruptedCatalogueAndPersonalDataAreNotOverwritten() {
        val damagedCatalog = "{broken catalogue"
        val damagedPersonal = "{broken personal data"
        catalogPreferences.edit().putString("catalog_v1", damagedCatalog).commit()
        personalPreferences.edit().putString("personal_v1", damagedPersonal).commit()

        val loaded = repository.load() as KnowledgeLoadResult.Success
        assertTrue(loaded.entries.isNotEmpty()) // Bundled catalogue remains readable without repairing the damaged snapshot.
        assertTrue(loaded.personalWarning != null)
        assertTrue(loaded.personalRecords.isEmpty())
        assertTrue(repository.setFavorite("fish-perch-eu", true).isFailure)
        assertEquals(damagedCatalog, catalogPreferences.getString("catalog_v1", null))
        assertEquals(damagedPersonal, personalPreferences.getString("personal_v1", null))
        assertFalse(loaded.entries.single { it.article.id == "fish-perch-eu" }.personal.isFavorite)
    }

    @Test
    fun searchRanksTitlesAndSupportsReorderedRussianWords() {
        val title = article("title", "Ёж лесной", KnowledgeCategory.MAMMALS, "Описание", "Материал")
        val body = article("body", "Другой вид", KnowledgeCategory.FISH, "Описание", "Лесной ёж")
        val entries = listOf(body, title).map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertEquals(listOf("title", "body"), searchKnowledge(entries, "лесной еж").map { it.article.id })
        assertEquals(listOf("title"), searchKnowledge(entries, "еж", category = KnowledgeCategory.MAMMALS).map { it.article.id })
        assertTrue(searchKnowledge(entries, "еж отсутствующее").isEmpty())
    }

    @Test
    fun searchIncludesStructuredRussianRegionsAndSubjects() {
        val template = catalog.articles.first().copy(
            regions = setOf(KnowledgeRegion.KAMCHATKA),
            subjects = setOf("Полуостровные водоёмы"),
            scientificName = "Perca fluviatilis"
        )
        val entry = KnowledgeEntry(template, KnowledgePersonalRecord(template.id))
        assertEquals(listOf(entry), searchKnowledge(listOf(entry), query = "камчатка perca"))
        assertEquals(listOf(entry), searchKnowledge(listOf(entry), query = "полуостровные водоемы"))
        assertEquals(listOf(entry), searchKnowledge(listOf(entry), regionQuery = "Камчатка"))
        assertEquals(emptyList<KnowledgeEntry>(), searchKnowledge(listOf(entry), regionQuery = "Сахалин"))
    }

    @Test
    fun searchSortsStableIdsAndChecksCancellationDuringRanking() {
        val first = catalog.articles.first().copy(id = "a", title = "Ёж")
        val second = first.copy(id = "b", title = "Еж")
        val entries = listOf(second, first).map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertEquals(listOf("a", "b"), searchKnowledge(entries, query = "еж").map { it.article.id })
        var checks = 0
        val stopped = runCatching { searchKnowledge(entries, query = "еж", checkCancellation = {
            if (++checks > entries.size) throw kotlinx.coroutines.CancellationException("cancelled")
        }) }.exceptionOrNull()
        assertTrue(stopped is kotlinx.coroutines.CancellationException)
    }

    @Test
    fun duplicateCatalogUpdatePreservesExistingArticles() {
        val before = (repository.load() as KnowledgeLoadResult.Success).entries
        val duplicate = catalog.articles.first().copy(catalogRevision = 2)
        assertTrue(repository.updateCatalog(KnowledgeCatalog(2, listOf(duplicate, duplicate))).isFailure)
        assertEquals(before, (repository.load() as KnowledgeLoadResult.Success).entries)
    }

    @Test
    fun damagedPersonalStorageDoesNotPreventOfflineReading() {
        val damaged = "{broken personal"
        personalPreferences.edit().putString("personal_v1", damaged).commit()
        val entry = repository.openArticle("fish-perch-eu").getOrThrow()
        assertEquals("Окунь", entry.article.title)
        assertEquals(damaged, personalPreferences.getString("personal_v1", null))
        assertTrue(repository.saveNote(entry.article.id, "Заметка").isFailure)
    }

    @Test
    fun catalogueCacheInvalidatesAcrossInstancesAndCorruption() {
        val storage = SharedPreferencesKnowledgeCatalogStorage(context)
        val other = SharedPreferencesKnowledgeCatalogStorage(context)
        assertTrue(storage.replace(catalog) is KnowledgeWriteResult.Updated)
        val first = (storage.load() as KnowledgeCatalogLoadResult.Success).catalog
        val second = (storage.load() as KnowledgeCatalogLoadResult.Success).catalog
        assertTrue(first === second)
        val newer = catalog.copy(revision = 2, articles = catalog.articles.map { it.copy(catalogRevision = 2) })
        assertTrue(other.replace(newer) is KnowledgeWriteResult.Updated)
        assertEquals(newer, (storage.load() as KnowledgeCatalogLoadResult.Success).catalog)
        assertTrue(catalogPreferences.edit().putString("catalog_v1", "{broken").commit())
        assertTrue(storage.load() is KnowledgeCatalogLoadResult.Failure)
        assertEquals("{broken", catalogPreferences.getString("catalog_v1", null))
        assertTrue(catalogPreferences.edit().remove("catalog_v1").commit())
        assertEquals(null, (storage.load() as KnowledgeCatalogLoadResult.Success).catalog)
    }

    @Test
    fun catalogAndRetiredPersonalRecordsUseOnePersonalRead() {
        val known = KnowledgePersonalRecord("fish-perch-eu", isFavorite = true)
        val retired = KnowledgePersonalRecord("retired-material", note = "Keep this note")
        var reads = 0
        val personal = object : KnowledgePersonalStorage {
            override fun load(): KnowledgePersonalLoadResult {
                reads++
                return KnowledgePersonalLoadResult.Success(if (reads == 1) listOf(known, retired) else emptyList())
            }
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                error("Read must not change personal data")
        }
        val repo = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context), personal,
            KnowledgeCatalogProvider { Result.success(catalog) })
        val result = repo.load() as KnowledgeLoadResult.Success
        assertEquals(1, reads)
        assertEquals(listOf(known, retired), result.personalRecords)
        assertEquals(known, result.entries.single { it.article.id == known.articleId }.personal)
        assertFalse(result.entries.any { it.article.id == retired.articleId })
    }

    @Test
    fun openingArticleDoesNotReloadWholeCatalogueForHistory() {
        val underlying = SharedPreferencesKnowledgeCatalogStorage(context)
        assertTrue(underlying.replace(catalog) is KnowledgeWriteResult.Updated)
        var reads = 0
        val counted = object : KnowledgeCatalogStorage {
            override fun load(): KnowledgeCatalogLoadResult {
                reads++
                return underlying.load()
            }
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = underlying.replace(catalog)
        }
        val repo = KnowledgeRepository(counted, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.success(catalog) })
        val entry = repo.openArticle("mammal-fox").getOrThrow()
        assertEquals(1, reads)
        assertTrue((entry.personal.lastViewedAt ?: 0L) > 0L)
        reads = 0
        assertTrue(repo.load() is KnowledgeLoadResult.Success)
        assertEquals(1, reads)
    }

    @Test
    fun failedBundledUpgradeReportsOldRevisionAndPreservesPersonalData() {
        val underlying = SharedPreferencesKnowledgeCatalogStorage(context)
        assertEquals(KnowledgeWriteResult.Updated, underlying.replace(catalog))
        repository.saveNote("fish-perch-eu", "Сохранённая заметка").getOrThrow()
        val refusing = object : KnowledgeCatalogStorage {
            override fun load() = underlying.load()
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult =
                KnowledgeWriteResult.Failure("Test write failure")
        }
        val newer = catalog.copy(revision = 2, articles = catalog.articles.map { it.copy(catalogRevision = 2) })
        val repo = KnowledgeRepository(refusing, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.success(newer) })
        val report = repo.load() as KnowledgeLoadResult.Success
        assertEquals(1, report.catalogRevision)
        assertTrue(report.catalogWarning.orEmpty().contains("версии 2"))
        assertEquals("Сохранённая заметка", report.entries.single { it.article.id == "fish-perch-eu" }.personal.note)
        assertEquals(catalog, (underlying.load() as KnowledgeCatalogLoadResult.Success).catalog)
    }

    @Test
    fun unreadableBundleWarnsWhenStoredCatalogRemainsReadable() {
        val underlying = SharedPreferencesKnowledgeCatalogStorage(context)
        assertEquals(KnowledgeWriteResult.Updated, underlying.replace(catalog))
        val repo = KnowledgeRepository(underlying, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.failure(IllegalStateException("Test bundle failure")) })
        val report = repo.load() as KnowledgeLoadResult.Success
        assertEquals(1, report.catalogRevision)
        assertTrue(report.catalogWarning.orEmpty().contains("сохранённая версия 1"))
    }

    @Test
    fun stableArticleOrderUsesIdForEquivalentRussianTitles() {
        val a = catalog.articles.first().copy(id = "a", title = "Ёж")
        val b = a.copy(id = "b", title = "Еж")
        val order = KnowledgeArticleOrder()
        assertEquals(listOf("a", "b"), order.sorted(KnowledgeCatalog(1, listOf(b, a))).map { it.id })
        assertEquals(listOf("a", "b"), order.sorted(KnowledgeCatalog(2, listOf(a, b))).map { it.id })
    }

    @Test
    fun malformedPersonalSuccessNeverSilentlySelectsOneDuplicate() {
        val rows = listOf(KnowledgePersonalRecord("fish-perch-eu", note = "First"),
            KnowledgePersonalRecord("fish-perch-eu", note = "Second"))
        val personal = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(rows)
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>) =
                KnowledgeWriteResult.Failure("Test write refused")
        }
        val repo = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context), personal,
            KnowledgeCatalogProvider { Result.success(catalog) })
        val result = repo.load() as KnowledgeLoadResult.Success
        assertTrue(result.personalWarning != null)
        assertTrue(result.personalRecords.isEmpty())
        assertEquals("", result.entries.single { it.article.id == "fish-perch-eu" }.personal.note)
        assertTrue(repo.loadPersonalRecords().isFailure)
        assertTrue(repo.loadPersonalRecord("fish-perch-eu").isFailure)
        assertEquals("Окунь", repo.openArticle("fish-perch-eu").getOrThrow().article.title)
        assertEquals(listOf("First", "Second"), rows.map { it.note })
    }

    @Test
    fun unrelatedMalformedPersonalRecordCannotBeRetainedByMutation() {
        val rows = listOf(KnowledgePersonalRecord("retired", lastViewedAt = 0L))
        var persisted = rows
        val personal = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(persisted)
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                try {
                    persisted = transform(persisted)
                    KnowledgeWriteResult.Updated
                } catch (error: IllegalArgumentException) {
                    KnowledgeWriteResult.Failure(error.message.orEmpty())
                }
        }
        val repo = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context), personal,
            KnowledgeCatalogProvider { Result.success(catalog) })
        assertTrue(repo.setFavorite("fish-perch-eu", true).isFailure)
        assertEquals(rows, persisted)
    }

    @Test
    fun ambiguousCatalogIdentityCannotOpenOrModifyPersonalRecords() {
        val first = catalog.articles.first()
        val damaged = catalog.copy(articles = listOf(first, first.copy(title = "Other")))
        val stored = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(damaged)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = error("Must not write")
        }
        val personal = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                error("Must not update ambiguous article")
        }
        val repo = KnowledgeRepository(stored, personal, KnowledgeCatalogProvider { Result.success(catalog) })
        assertTrue(repo.load() is KnowledgeLoadResult.Failure)
        assertTrue(repo.openArticle(first.id).isFailure)
        assertTrue(repo.saveNote(first.id, "note").isFailure)
        assertTrue(repo.openArticle(" ").isFailure)
    }

    @Test
    fun firstLaunchWithFailedCatalogWriteKeepsBundledArticlesReadable() {
        val refusing = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(null)
            override fun replace(catalog: KnowledgeCatalog) = KnowledgeWriteResult.Failure("Test write failure")
        }
        val repo = KnowledgeRepository(refusing, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.success(catalog) })
        val loaded = repo.load() as KnowledgeLoadResult.Success
        assertEquals(catalog.revision, loaded.catalogRevision)
        assertEquals(catalog.articles.size, loaded.entries.size)
        assertTrue(loaded.catalogWarning.orEmpty().contains("сохранение каталога не подтверждено"))
        assertEquals("Окунь", repo.openArticle("fish-perch-eu").getOrThrow().article.title)
        assertEquals(KnowledgeCatalogLoadResult.Success(null), refusing.load())
    }

    @Test
    fun unavailableBundleAndAbsentCatalogRemainExplicitFailure() {
        val absent = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(null)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult = error("No valid catalog")
        }
        val repo = KnowledgeRepository(absent, SharedPreferencesKnowledgePersonalStorage(context),
            KnowledgeCatalogProvider { Result.failure(IllegalStateException("Missing bundle")) })
        assertTrue(repo.load() is KnowledgeLoadResult.Failure)
        assertTrue(repo.openArticle("fish-perch-eu").isFailure)
    }

    @Test
    fun unconfirmedReadAfterUpgradeUsesPreviouslyReadCatalog() {
        for (observed in listOf(KnowledgeCatalogLoadResult.Failure("Read failed"),
            KnowledgeCatalogLoadResult.Success(null), KnowledgeCatalogLoadResult.Success(catalog))) {
            var replaced = false
            val store = object : KnowledgeCatalogStorage {
                override fun load(): KnowledgeCatalogLoadResult =
                    if (replaced) observed else KnowledgeCatalogLoadResult.Success(catalog)
                override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                    replaced = true
                    return KnowledgeWriteResult.Updated
                }
            }
            val newer = catalog.copy(revision = 2,
                articles = catalog.articles.map { it.copy(catalogRevision = 2) })
            val repo = KnowledgeRepository(store, SharedPreferencesKnowledgePersonalStorage(context),
                KnowledgeCatalogProvider { Result.success(newer) })
            val loaded = repo.load() as KnowledgeLoadResult.Success
            assertEquals(1, loaded.catalogRevision)
            assertTrue(loaded.catalogWarning.orEmpty().contains("ранее прочитанная версия 1"))
            assertTrue(replaced)
        }
    }

    private fun newRepository(seed: KnowledgeCatalog) = KnowledgeRepository(
        catalogStorage = SharedPreferencesKnowledgeCatalogStorage(context),
        personalStorage = SharedPreferencesKnowledgePersonalStorage(context),
        catalogProvider = KnowledgeCatalogProvider { Result.success(seed) }
    )

    private fun article(
        id: String,
        title: String,
        category: KnowledgeCategory,
        summary: String,
        body: String,
        revision: Int = 1
    ) = KnowledgeArticle(
        id = id, title = title, category = category, summary = summary, body = body,
        imageAssetPath = null, regionalNotes = "Уточняй местные особенности.", seasonalNotes = "Проверь сезонные сведения.",
        sourceTitle = "Тестовая официальная справка; требует проверки", sourceUrl = "https://example.org/source",
        sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION, verifiedAt = null,
        isOfflineAvailable = true, catalogRevision = revision
    )
}
