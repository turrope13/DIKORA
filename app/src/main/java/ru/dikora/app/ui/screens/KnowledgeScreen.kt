package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraInputField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE
import ru.dikora.app.ui.theme.KNOWLEDGE_READER_IMAGE_EDGE
import ru.dikora.app.ui.theme.stackDikoraSection

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.rememberUpdatedState
import ru.dikora.app.data.knowledge.CollectionOperationResult
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgePhoto
import ru.dikora.app.data.knowledge.KnowledgePhotoGallery
import ru.dikora.app.data.knowledge.readKnowledgePhotoGallery
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeCollection
import ru.dikora.app.data.knowledge.KnowledgeCollectionRepository
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeMaterialType
import ru.dikora.app.data.knowledge.KnowledgeSearchHistoryStore
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.materialType
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeReaderPreferences
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.export.knowledgePersonalExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.knowledge.recentKnowledge
import ru.dikora.app.data.knowledge.KnowledgeRegion
import ru.dikora.app.data.knowledge.toggleKnowledgeComparison
import ru.dikora.app.data.knowledge.searchKnowledge
import ru.dikora.app.data.knowledge.knowledgeBrowseScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KnowledgeScreen(
    repository: KnowledgeRepository,
    collectionsRepository: KnowledgeCollectionRepository,
    pendingCreateRetry: KnowledgeCollectionCreateRetry? = null,
    onPendingCreateRetryChange: (KnowledgeCollectionCreateRetry?) -> Unit = {},
    onBack: () -> Unit,
    onOpenGear: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenSafety: () -> Unit = {},
    initialArticleId: String? = null,
    onInitialArticleConsumed: () -> Unit = {},
    recordInitialArticleView: Boolean = true,
    onAskArticle: ((ru.dikora.app.data.knowledge.KnowledgeArticle) -> Unit)? = null
) {
    val applicationContext = LocalContext.current.applicationContext
    var textScalePercent by remember(applicationContext) {
        mutableIntStateOf(KnowledgeReaderPreferences.readTextScalePercent(applicationContext))
    }
    var entries by remember(repository) { mutableStateOf<List<KnowledgeEntry>?>(null) }
    var catalogRevision by remember(repository) { mutableIntStateOf(0) }
    var personalWarning by remember(repository) { mutableStateOf<String?>(null) }
    var rawPersonalRecords by remember(repository) { mutableStateOf<List<KnowledgePersonalRecord>>(emptyList()) }
    var catalogWarning by remember(repository) { mutableStateOf<String?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var selectedArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialArticleNotice by remember { mutableStateOf<String?>(null) }
    var articleTrail by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var articleNavigationInProgress by remember { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableStateOf<KnowledgeBrowseSection?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    var availableOfflineOnly by rememberSaveable { mutableStateOf(false) }
    var recentOnly by rememberSaveable { mutableStateOf(false) }
    var materialTypeFilter by rememberSaveable { mutableStateOf<KnowledgeMaterialType?>(null) }
    var sourceStatusFilter by rememberSaveable { mutableStateOf<KnowledgeSourceStatus?>(null) }
    var selectedRegion by rememberSaveable { mutableStateOf<KnowledgeRegion?>(null) }
    var comparisonIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var identifierOpen by rememberSaveable { mutableStateOf(false) }
    var readingQueueOpen by rememberSaveable { mutableStateOf(false) }
    var comparisonOpen by rememberSaveable { mutableStateOf(false) }
    var compactCards by rememberSaveable { mutableStateOf(false) }
    val catalogueScroll = rememberLazyListState()
    fun toggleComparison(id: String) {
        comparisonIds = toggleKnowledgeComparison(comparisonIds, id)
    }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var withPhoto by rememberSaveable { mutableStateOf(false) }
    var regionMenu by remember { mutableStateOf(false) }
    var regionQuery by rememberSaveable { mutableStateOf("") }
    var seasonQuery by rememberSaveable { mutableStateOf("") }
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
    var showMaterialTypeMenu by remember { mutableStateOf(false) }
    var showSourceStatusMenu by remember { mutableStateOf(false) }
    val searchHistoryStore = remember(applicationContext) { KnowledgeSearchHistoryStore(applicationContext) }
    var searchHistory by remember(searchHistoryStore) { mutableStateOf<List<String>?>(null) }
    var searchHistoryError by remember(searchHistoryStore) { mutableStateOf<String?>(null) }
    var mutationInProgress by remember { mutableStateOf(false) }
    var collections by remember(collectionsRepository) { mutableStateOf<List<KnowledgeCollection>?>(null) }
    var collectionLoadError by remember(collectionsRepository) { mutableStateOf<String?>(null) }
    var collectionMutationInProgress by remember { mutableStateOf(false) }
    var collectionActionMessage by remember { mutableStateOf<String?>(null) }
    var collectionActionUncertain by remember { mutableStateOf(false) }
    var selectedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionEditorOpen by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<KnowledgeCollection?>(null) }
    var reopenAddDialogAfterCreate by remember { mutableStateOf(false) }
    var deleteCollectionTarget by remember { mutableStateOf<KnowledgeCollection?>(null) }
    var showAddToCollectionDialog by remember { mutableStateOf(false) }
    var addToCollectionArticleId by remember { mutableStateOf<String?>(null) }
    var showArticlePicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val catalogRefreshMutex = remember(repository) { Mutex() }
    val collectionRefreshMutex = remember(collectionsRepository) { Mutex() }
    val latestInitialArticleId by rememberUpdatedState(initialArticleId)
    val latestInitialArticleConsumed by rememberUpdatedState(onInitialArticleConsumed)
    val snackbar = remember { SnackbarHostState() }

    fun rememberSearch(value: String) {
        if (value.isBlank()) return
        scope.launch {
            val result = withContext(Dispatchers.IO) { searchHistoryStore.remember(value) }
            result.onSuccess { searchHistory = it; searchHistoryError = null }
                .onFailure { searchHistoryError = it.message ?: "Не удалось сохранить историю поиска." }
        }
    }

    fun clearSearchHistory() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { searchHistoryStore.clear() }
            result.onSuccess { searchHistory = it; searchHistoryError = null }
                .onFailure { searchHistoryError = it.message ?: "Не удалось очистить историю поиска." }
        }
    }

    fun updateTextScalePercent(percent: Int) {
        if (percent !in KnowledgeReaderPreferences.supportedTextScales) return
        textScalePercent = percent
        KnowledgeReaderPreferences.saveTextScalePercent(applicationContext, percent)
    }

    suspend fun refreshCollections() = collectionRefreshMutex.withLock {
        when (val result = withContext(Dispatchers.IO) { collectionsRepository.getAllCollections() }) {
            is CollectionOperationResult.Success -> {
                collections = result.value
                collectionLoadError = null
            }
            is CollectionOperationResult.Failure -> collectionLoadError = result.message
            is CollectionOperationResult.Uncertain -> collectionLoadError = result.message
        }
    }

    suspend fun refresh() = catalogRefreshMutex.withLock {
        try {
            when (val result = withContext(Dispatchers.IO) { repository.load() }) {
                is KnowledgeLoadResult.Success -> {
                    entries = result.entries
                    catalogRevision = result.catalogRevision
                    personalWarning = result.personalWarning
                    rawPersonalRecords = result.personalRecords
                    catalogWarning = result.catalogWarning
                    loadError = null
                }
                is KnowledgeLoadResult.Failure -> {
                    loadError = result.message
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось прочитать статьи каталога."
        }
        try {
            refreshCollections()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            collectionLoadError = error.message ?: "Не удалось прочитать личные подборки."
        }
    }
    fun reload() { scope.launch { refresh() } }
    fun mutate(action: () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                refresh()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить личные данные.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    fun performCollectionMutation(
        action: () -> CollectionOperationResult<*>,
        onSuccess: (() -> Unit)? = null,
        onUncertainResolved: (() -> Boolean)? = null
    ) {
        if (collectionMutationInProgress || collectionLoadError != null) return
        collectionMutationInProgress = true
        collectionActionMessage = null
        collectionActionUncertain = false
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { action() }) {
                    is CollectionOperationResult.Success -> {
                        refreshCollections()
                        collectionActionMessage = null
                        onSuccess?.invoke()
                    }
                    is CollectionOperationResult.Failure -> {
                        val notice = requireNotNull(collectionOperationNotice(result))
                        collectionActionMessage = notice.message
                        collectionActionUncertain = notice.uncertain
                        snackbar.showSnackbar(notice.message)
                    }
                    is CollectionOperationResult.Uncertain -> {
                        refreshCollections()
                        val resolvedByRefresh = onUncertainResolved?.invoke() == true
                        if (resolvedByRefresh) {
                            collectionActionMessage = "Повторное чтение подтвердило текущее состояние подборки."
                            collectionActionUncertain = false
                            onSuccess?.invoke()
                            snackbar.showSnackbar("Состояние проверено повторным чтением.")
                        } else {
                            val notice = requireNotNull(collectionOperationNotice(result))
                            collectionActionMessage = notice.message
                            collectionActionUncertain = notice.uncertain
                            snackbar.showSnackbar("Результат сохранения не подтверждён. Проверь состояние перед повтором.")
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                collectionActionMessage = error.message ?: "Не удалось изменить подборку."
                collectionActionUncertain = true
                snackbar.showSnackbar(collectionActionMessage.orEmpty())
            } finally {
                collectionMutationInProgress = false
            }
        }
    }

    fun addArticleToSelectedCollections(articleId: String, targetIds: List<String>) {
        if (collectionMutationInProgress || collectionLoadError != null || targetIds.isEmpty()) return
        collectionMutationInProgress = true
        collectionActionMessage = null
        collectionActionUncertain = false
        scope.launch {
            try {
                val outcomes = withContext(Dispatchers.IO) {
                    targetIds.map { id -> id to collectionsRepository.addArticle(id, articleId) }
                }
                refreshCollections()
                val failed = outcomes.filter { (_, result) -> result !is CollectionOperationResult.Success }
                if (failed.isEmpty()) {
                    showAddToCollectionDialog = false
                    addToCollectionArticleId = null
                    collectionActionMessage = null
                } else {
                    val uncertain = failed.any { (_, result) -> result is CollectionOperationResult.Uncertain }
                    collectionActionUncertain = uncertain
                    val completedCount = outcomes.count { (_, result) -> result is CollectionOperationResult.Success }
                    collectionActionMessage = if (uncertain) {
                        "Подтверждены $completedCount из ${targetIds.size} добавлений; результат остальных не подтверждён. Повтор безопасен: ссылки не дублируются."
                    } else {
                        "Добавлено в $completedCount из ${targetIds.size} подборок. " +
                            failed.joinToString(" ") { (_, result) -> (result as CollectionOperationResult.Failure).message }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                collectionActionUncertain = true
                collectionActionMessage = error.message ?: "Не удалось проверить результат добавления."
            } finally {
                collectionMutationInProgress = false
            }
        }
    }

    fun openArticle(
        entry: KnowledgeEntry, followArticleTrail: Boolean, recordView: Boolean = true,
        onFinished: ((Boolean) -> Unit)? = null
    ) {
        if (articleNavigationInProgress || entry.article.id == selectedArticleId) return
        val sourceArticleId = selectedArticleId
        articleNavigationInProgress = true
        scope.launch {
            try {
                if (recordView) {
                    withContext(Dispatchers.IO) { repository.openArticle(entry.article.id).getOrThrow() }
                    refresh()
                }
                if (selectedArticleId != sourceArticleId) {
                    onFinished?.invoke(false)
                    return@launch
                }
                if (followArticleTrail && sourceArticleId != null) {
                    val existingPosition = articleTrail.indexOf(entry.article.id)
                    articleTrail = if (existingPosition >= 0) {
                        articleTrail.take(existingPosition)
                    } else {
                        (articleTrail + sourceArticleId).distinct()
                    }
                } else {
                    articleTrail = emptyList()
                }
                selectedArticleId = entry.article.id
                onFinished?.invoke(true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFinished?.invoke(false)
                snackbar.showSnackbar(error.message ?: "Не удалось открыть материал.")
            } finally {
                articleNavigationInProgress = false
            }
        }
    }

    LaunchedEffect(searchHistoryStore) {
        val result = withContext(Dispatchers.IO) { searchHistoryStore.load() }
        result.onSuccess { searchHistory = it; searchHistoryError = null }
            .onFailure { searchHistory = emptyList(); searchHistoryError = it.message ?: "Не удалось прочитать историю поиска." }
    }

    LaunchedEffect(repository, collectionsRepository) {
        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось открыть библиотеку."
            collectionLoadError = error.message ?: "Не удалось прочитать личные подборки."
        }
    }

    // Stable article identity is required by lazy list keys and personal records.
    val allEntries = remember(entries) { ru.dikora.app.data.knowledge.unambiguousKnowledgeEntries(entries.orEmpty()) }
    LaunchedEffect(initialArticleId, entries, loadError, articleNavigationInProgress) {
        val target = initialArticleId ?: return@LaunchedEffect
        if (entries == null) return@LaunchedEffect
        val loadedEntries = allEntries
        if (loadError != null || articleNavigationInProgress) return@LaunchedEffect
        if (selectedArticleId == target) {
            initialArticleNotice = null
            latestInitialArticleConsumed()
            return@LaunchedEffect
        }
        val entry = loadedEntries.firstOrNull { it.article.id == target }
        if (entry == null) {
            initialArticleNotice = "Материал энциклопедии больше недоступен. Сохранённый ID не изменён."
            onInitialArticleConsumed()
            return@LaunchedEffect
        }
        openArticle(entry, followArticleTrail = false, recordView = recordInitialArticleView) { opened ->
            if (latestInitialArticleId == target) {
                initialArticleNotice = if (opened) null else "Не удалось открыть запрошенный материал. Попробуй снова."
                latestInitialArticleConsumed()
            }
        }
    }
    val comparisonEntries = remember(comparisonIds, allEntries) {
        val byId = allEntries.associateBy { it.article.id }
        comparisonIds.mapNotNull(byId::get)
    }
    if (readingQueueOpen) {
        KnowledgeReadingQueueDialog(allEntries, selectedRegion, personalWarning != null, onDismiss = { readingQueueOpen = false }) { entry ->
            readingQueueOpen = false
            openArticle(entry, followArticleTrail = false)
        }
    }
    if (identifierOpen) {
        KnowledgeIdentifierDialog(allEntries, selectedRegion, onDismiss = { identifierOpen = false }) { entry ->
            identifierOpen = false
            openArticle(entry, followArticleTrail = false)
        }
    }
    if (comparisonOpen && comparisonEntries.size >= 2) {
        KnowledgeComparisonDialog(comparisonEntries, onDismiss = { comparisonOpen = false })
    }
    val selectedEntry = allEntries.firstOrNull { it.article.id == selectedArticleId }
    val selectedCollection = collections?.firstOrNull { it.id == selectedCollectionId }
    val recommendations = remember(selectedEntry, allEntries) { selectedEntry?.let { recommendKnowledgeEntries(it, allEntries) }.orEmpty() }
    val adjacentArticles = remember(selectedEntry, allEntries) { selectedEntry?.let { adjacentKnowledgeEntries(it, allEntries) } }
    val hasActiveFilters = query.isNotBlank() || favoritesOnly || offlineOnly || availableOfflineOnly || recentOnly ||
        materialTypeFilter != null || sourceStatusFilter != null || selectedRegion != null || withPhoto || showArchive || regionQuery.isNotBlank() || seasonQuery.isNotBlank()
    val sectionEntries = remember(allEntries, selectedSection, query.isNotBlank(), showArchive, favoritesOnly, recentOnly, availableOfflineOnly) {
        knowledgeBrowseScope(
            entries = allEntries,
            categories = if (query.isNotBlank()) null else selectedSection?.categories,
            archiveOnly = showArchive,
            includePersonalHistory = favoritesOnly || recentOnly,
            availableOfflineOnly = availableOfflineOnly
        )
    }
    val fieldOfflineCounts = remember(allEntries) {
        KnowledgeBrowseSection.entries.associateWith { section ->
            knowledgeBrowseScope(allEntries, section.categories, availableOfflineOnly = true).size
        }
    }
    var searchRetry by remember { mutableIntStateOf(0) }
    val searchKey = remember(sectionEntries, query, favoritesOnly, offlineOnly, materialTypeFilter, regionQuery, seasonQuery, sourceStatusFilter, selectedRegion, withPhoto, searchRetry) { Any() }
    val searchResult by produceState<Pair<Any, Result<List<KnowledgeEntry>>>?>(null, searchKey) {
        if (query.isNotBlank() || regionQuery.isNotBlank() || seasonQuery.isNotBlank()) kotlinx.coroutines.delay(150)
        val result = try { Result.success(withContext(Dispatchers.Default) {
            val searchContext = currentCoroutineContext()
            searchKnowledge(
                entries = sectionEntries,
                query = query,
                favoritesOnly = favoritesOnly,
                offlineOnly = offlineOnly,
                materialType = materialTypeFilter,
                regionQuery = regionQuery,
                seasonQuery = seasonQuery,
                sourceStatus = sourceStatusFilter,
                region = selectedRegion,
                withPhoto = withPhoto,
                checkCancellation = { searchContext.ensureActive() }
            )
        }) } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
        value = searchKey to result
    }
    val searchPending = searchResult?.first !== searchKey
    val currentSearch = searchResult?.takeIf { it.first === searchKey }?.second
    val searchFailed = currentSearch?.isFailure == true
    val filteredEntries = currentSearch?.getOrNull().orEmpty()
    val visibleEntries = remember(recentOnly, filteredEntries) { if (recentOnly) recentKnowledge(filteredEntries, 30) else filteredEntries }
    val showArticleResults = selectedSection != null || hasActiveFilters

    fun resetBrowseState() {
        selectedSection = null
        query = ""
        favoritesOnly = false
        offlineOnly = false
        availableOfflineOnly = false
        recentOnly = false
        materialTypeFilter = null
        sourceStatusFilter = null
        selectedRegion = null
        showArchive = false
        withPhoto = false
        regionQuery = ""
        seasonQuery = ""
    }
    fun navigateBack() {
        when {
            articleNavigationInProgress -> Unit
            selectedArticleId != null -> {
                val previousArticleId = articleTrail.lastOrNull()
                if (previousArticleId != null && allEntries.any { it.article.id == previousArticleId }) {
                    selectedArticleId = previousArticleId
                    articleTrail = articleTrail.dropLast(1)
                } else {
                    selectedArticleId = null
                    articleTrail = emptyList()
                }
            }
            selectedCollectionId != null -> selectedCollectionId = null
            selectedSection != null || hasActiveFilters -> resetBrowseState()
            else -> onBack()
        }
    }
    BackHandler(enabled = selectedArticleId != null || selectedCollectionId != null || selectedSection != null || hasActiveFilters, onBack = ::navigateBack)

    var searchPanelOpen by rememberSaveable { mutableStateOf(false) }
    val rootCatalogue = selectedEntry == null && selectedCollectionId == null && !showArticleResults
    Column(Modifier.fillMaxSize()) {
        if (rootCatalogue) {
            Surface(color = DikoraPalette.ForestGreen, shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::navigateBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", tint = Color.White) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        DikoraNatureMark(Modifier.size(width = 94.dp, height = 30.dp), Color.White)
                        Text("DALVETER", style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 2.sp), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { searchPanelOpen = !searchPanelOpen }) { Icon(Icons.Rounded.Search, contentDescription = "Поиск и фильтры", tint = Color.White) }
                }
            }
        } else DikoraModuleHeader(
            title = when {
                selectedEntry != null -> selectedEntry.article.category.label
                selectedCollection != null -> selectedCollection.name
                selectedSection != null -> selectedSection?.title ?: "Энциклопедия"
                else -> "Знания"
            },
            subtitle = when {
                selectedEntry != null -> "Справочная карточка · офлайн"
                selectedCollection != null -> "Личная подборка · ${selectedCollection.articleIds.size} материалов"
                selectedSection != null -> "Тематическая подборка · одна статья — одна запись"
                else -> "Энциклопедия природы России · офлайн"
            },
            icon = selectedEntry?.let { categoryIcon(it.article.category) }
                ?: selectedSection?.let { it.categories.firstOrNull()?.let(::categoryIcon) }
                ?: categoryIcon(KnowledgeCategory.GUIDES),
            onBack = ::navigateBack
        )
        initialArticleNotice?.let { Text(it, Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (pendingCreateRetry != null && !collectionEditorOpen) {
            PendingCollectionCreateBanner(
                retry = pendingCreateRetry,
                onRetry = { editingCollection = null; collectionEditorOpen = true }
            )
        }
        if (selectedEntry == null && selectedCollectionId == null && (!rootCatalogue || searchPanelOpen)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 5.dp),
                singleLine = true,
                shape = DikoraTokens.controlRadius,
                label = { Text("Поиск по энциклопедии") },
                placeholder = { Text("Вид, материал, регион или сезон") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { rememberSearch(query) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Записать поиск в историю")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { rememberSearch(query) })
            )
            searchHistoryError?.let {
                Text("История поиска недоступна: $it", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutterCompact), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (query.isBlank() && !searchHistory.isNullOrEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("НЕДАВНИЕ ПОИСКИ", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        TextButton(onClick = ::clearSearchHistory) { Text("Очистить") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        searchHistory.orEmpty().forEach { term ->
                            FilterChip(selected = false, onClick = { query = term; selectedSection = null }, label = { Text(term, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly; recentOnly = false }, enabled = personalWarning == null, label = { Text(if (personalWarning == null) "Избранное" else "Избранное недоступно") })
                FilterChip(selected = availableOfflineOnly, onClick = { availableOfflineOnly = !availableOfflineOnly }, label = { Text("Доступно офлайн") })
                FilterChip(selected = offlineOnly, onClick = { offlineOnly = !offlineOnly; recentOnly = false }, enabled = personalWarning == null, label = { Text(if (personalWarning == null) "Сохранено офлайн" else "Офлайн-список недоступен") })
                FilterChip(
                    selected = recentOnly,
                    onClick = {
                        recentOnly = !recentOnly
                        if (recentOnly) { favoritesOnly = false; offlineOnly = false }
                    },
                    enabled = personalWarning == null,
                    label = { Text(if (personalWarning == null) "Недавно просмотренные" else "История чтения недоступна") }
                )
                FilterChip(selected = false, onClick = { readingQueueOpen = true }, enabled = personalWarning == null, label = { Text("К чтению") })
                FilterChip(selected = showAdvancedFilters, onClick = { showAdvancedFilters = !showAdvancedFilters }, label = { Text(if (showAdvancedFilters) "Скрыть фильтры" else "Фильтры") })
            }
            if (showAdvancedFilters) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        TextButton(onClick = { showMaterialTypeMenu = true }) { Text("Тип: ${materialTypeFilter?.label ?: "любой"}") }
                        DropdownMenu(expanded = showMaterialTypeMenu, onDismissRequest = { showMaterialTypeMenu = false }) {
                            DropdownMenuItem(text = { Text("Любой тип") }, onClick = { materialTypeFilter = null; showMaterialTypeMenu = false })
                            KnowledgeMaterialType.entries.forEach { type ->
                                val count = allEntries.count { it.article.category.materialType() == type }
                                DropdownMenuItem(text = { Text("${type.label} · $count") }, onClick = { materialTypeFilter = type; showMaterialTypeMenu = false })
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showSourceStatusMenu = true }) { Text("Проверка: ${sourceStatusFilter?.label ?: "любой статус"}") }
                        DropdownMenu(expanded = showSourceStatusMenu, onDismissRequest = { showSourceStatusMenu = false }) {
                            DropdownMenuItem(text = { Text("Любой статус") }, onClick = { sourceStatusFilter = null; showSourceStatusMenu = false })
                            KnowledgeSourceStatus.entries.forEach { status ->
                                val count = allEntries.count { it.article.sourceStatus == status }
                                DropdownMenuItem(text = { Text("${status.label} · $count") }, onClick = { sourceStatusFilter = status; showSourceStatusMenu = false })
                            }
                        }
                    }
                }
                Box {
                    TextButton(onClick = { regionMenu = true }) {
                        Text(selectedRegion?.label ?: "Выбрать регион России")
                    }
                    DropdownMenu(expanded = regionMenu, onDismissRequest = { regionMenu = false }) {
                        DropdownMenuItem(text = { Text("Все материалы") }, onClick = {
                            selectedRegion = null
                            regionMenu = false
                        })
                        KnowledgeRegion.entries.forEach { region ->
                            DropdownMenuItem(text = { Text(region.label) }, onClick = {
                                selectedRegion = region
                                showArchive = false
                                regionMenu = false
                            })
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = withPhoto, onClick = { withPhoto = !withPhoto }, label = { Text("С фотографией") })
                    FilterChip(selected = showArchive, onClick = {
                        showArchive = !showArchive
                        if (showArchive) selectedRegion = null
                    }, label = { Text("Архив") })
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = regionQuery, onValueChange = { regionQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Регион / территория") }, placeholder = { Text("Региональные поля каталога") })
                    OutlinedTextField(value = seasonQuery, onValueChange = { seasonQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Сезон / период") }, placeholder = { Text("Сезонные заметки") })
                }
                Text("Фильтры региона и сезона ищут только в записанных полях каталога; они не определяют границы или актуальные сроки автоматически.", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutterCompact), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selectedSection != null || hasActiveFilters) {
                TextButton(
                    onClick = ::resetBrowseState,
                    enabled = !articleNavigationInProgress,
                    modifier = Modifier.padding(start = DikoraTokens.pageGutterCompact)
                ) {
                    Text(if (selectedSection != null) "← Все разделы · Сбросить фильтры" else "Сбросить фильтры")
                }
            }
        }

        if (selectedEntry != null) {
            KnowledgeReader(
                entry = selectedEntry,
                onAskArticle = if (selectedEntry.article.isArchived || selectedEntry.article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN) null
                    else onAskArticle?.let { ask -> { ask(selectedEntry.article) } },
                comparisonSelected = selectedEntry.article.id in comparisonIds,
                comparisonCount = comparisonEntries.size,
                onToggleComparison = { toggleComparison(selectedEntry.article.id) },
                onCompare = { comparisonOpen = true },
                textScalePercent = textScalePercent,
                onTextScalePercentChange = ::updateTextScalePercent,
                recommendations = recommendations,
                previousArticle = adjacentArticles?.first,
                nextArticle = adjacentArticles?.second,
                personalWarning = personalWarning,
                busy = mutationInProgress || articleNavigationInProgress,
                navigationBusy = articleNavigationInProgress,
                onFavorite = { favorite -> mutate({ repository.setFavorite(selectedEntry.article.id, favorite).getOrThrow() }) },
                onOffline = { saved -> mutate({ repository.setSavedOffline(selectedEntry.article.id, saved).getOrThrow() }) },
                onSaveNote = { note -> mutate({ repository.saveNote(selectedEntry.article.id, note).getOrThrow() }) },
                onAddToCollection = {
                    collectionActionMessage = null
                    collectionActionUncertain = false
                    addToCollectionArticleId = selectedEntry.article.id
                    showAddToCollectionDialog = true
                },
                collectionsEnabled = collections != null && collectionLoadError == null && !collectionMutationInProgress,
                onOpenRelated = { related -> openArticle(related, followArticleTrail = true) },
                onOpenAdjacent = { adjacent -> openArticle(adjacent, followArticleTrail = true) },
                onOpenGear = onOpenGear,
                onOpenPlanner = onOpenPlanner,
                onOpenJournal = onOpenJournal,
                onOpenSafety = onOpenSafety
            )
        } else if (selectedCollectionId != null) {
            when {
                collectionLoadError != null -> CollectionLoadFailure(
                    message = collectionLoadError.orEmpty(),
                    onRetry = { scope.launch { refreshCollections() } }
                )
                selectedCollection != null -> KnowledgeCollectionDetail(
                    collection = selectedCollection,
                    entries = allEntries,
                    busy = collectionMutationInProgress || collectionLoadError != null,
                    actionMessage = collectionActionMessage,
                    actionUncertain = collectionActionUncertain,
                    onOpenArticle = { entry -> openArticle(entry, followArticleTrail = false) },
                    onEdit = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        editingCollection = selectedCollection
                        collectionEditorOpen = true
                    },
                    onDelete = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        deleteCollectionTarget = selectedCollection
                    },
                    onAddArticles = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        showArticlePicker = true
                    },
                    onRemoveArticle = { articleId -> performCollectionMutation({ collectionsRepository.removeArticle(selectedCollection.id, articleId) }) },
                    onReorder = { ordered -> performCollectionMutation({ collectionsRepository.reorderArticles(selectedCollection.id, ordered) }) }
                )
                collections == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DikoraLoadingState(label = "Открываем подборку")
                }
                else -> CollectionLoadFailure(
                    message = "Подборка больше не найдена.",
                    onRetry = { selectedCollectionId = null }
                )
            }
        } else when {
            entries == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) DikoraLoadingState(label = "Открываем библиотеку")
                else DikoraErrorState(loadError.orEmpty(), onRetry = ::reload, modifier = Modifier.padding(DikoraTokens.pageGutter))
            }
            else -> LazyColumn(
                state = catalogueScroll,
                modifier = Modifier.weight(1f).padding(horizontal = DikoraTokens.pageGutter)
            ) {
                item(key = "catalog-header") {
                    Column {
                if (showArticleResults || searchPanelOpen) Text("Каталог v$catalogRevision", modifier = Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                loadError?.let { Text("$it Показаны последние доступные материалы.", modifier = Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                catalogWarning?.let { Text("Предупреждение каталога: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
                personalWarning?.let { Text("Личные заметки и избранное не прочитаны: $it. Статьи доступны только для чтения; исходные данные не изменены.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }

                if (showArticleResults) {
                    Text(
                        when {
                            query.isNotBlank() -> "Результаты поиска по всей энциклопедии"
                            selectedSection != null -> selectedSection?.title.orEmpty()
                            favoritesOnly -> "Избранное"
                            offlineOnly -> "Сохранено офлайн"
                            availableOfflineOnly -> "Доступно офлайн"
                            recentOnly -> "Недавно просмотренные"
                            else -> "Материалы"
                        },
                        modifier = Modifier.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (searchPending) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Text("Поиск материалов…", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else if (searchFailed) {
                        DikoraErrorState("Не удалось выполнить поиск по каталогу.", onRetry = { searchRetry++ })
                    } else {
                        Text("${visibleEntries.size} материалов", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!searchPending && !searchFailed && visibleEntries.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            KnowledgeEmptyState(if (favoritesOnly && query.isBlank()) "Избранное пока пусто" else "Материалы не найдены")
                            Text("Проверь формулировку запроса, региональные и сезонные поля или выбранные фильтры. Поиск выполняется только по данным, реально сохранённым в каталоге.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = ::resetBrowseState) { Text("Сбросить поиск и фильтры") }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { identifierOpen = true }) { Text("Определитель") }
                        FilterChip(selected = compactCards, onClick = { compactCards = !compactCards }, label = { Text("Компактно") })
                        TextButton(onClick = { comparisonOpen = true }, enabled = comparisonEntries.size >= 2) {
                            Text("Сравнить · ${comparisonEntries.size}/4")
                        }
                    }
                }
                    }
                }
                if (showArticleResults) {
                    items(visibleEntries, key = { "article:${it.article.id}" }) { entry ->
                        Column {
                        if (compactCards) {
                            TextButton(onClick = { openArticle(entry, followArticleTrail = false) }) {
                                Text(entry.article.title, style = MaterialTheme.typography.titleSmall)
                            }
                        } else KnowledgeArticleCard(
                            entry = entry,
                            repository = repository,
                            personalWritable = personalWarning == null,
                            onOpen = { openArticle(entry, followArticleTrail = false) },
                            onFavorite = { favorite -> mutate({ repository.setFavorite(entry.article.id, favorite).getOrThrow() }) }
                        )
                        val selected = entry.article.id in comparisonIds
                        TextButton(
                            onClick = { toggleComparison(entry.article.id) },
                            enabled = selected || comparisonIds.size < 4
                        ) { Text(if (selected) "Убрать из сравнения" else "Добавить к сравнению") }
                        Spacer(Modifier.height(9.dp))
                        }
                    }
                } else {
                item(key = "catalog-home") {
                  Column {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(24.dp)).background(DikoraPalette.ForestGreen)) {
                        DikoraAssetImage(
                            assetPath = "images/knowledge_hero.jpg",
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                            shape = RoundedCornerShape(24.dp)
                        )
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x33102218), Color(0xEE102218)))))
                        Column(Modifier.fillMaxWidth().heightIn(min = 152.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Spacer(Modifier.height(32.dp))
                            Text("База знаний", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Природа России: виды, особенности, сезоны и практические советы", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }} материалов · ${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN && it.article.isOfflineAvailable }} офлайн", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Статус проверки указан в каждой статье.", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }
                    Button(
                        onClick = { identifierOpen = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
                        shape = DikoraTokens.controlRadius
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Определитель по признакам")
                    }
                    Text("Совпадения в каталоге не подтверждают вид или съедобность.", modifier = Modifier.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Разделы природы", modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Подборки могут пересекаться. Каждая статья остаётся одной записью.",
                        modifier = Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
                item(key = "catalog-category-grid") {
                    val counts = remember(allEntries) {
                        KnowledgeBrowseSection.entries.associateWith { section ->
                            knowledgeBrowseScope(allEntries, section.categories).size
                        }
                    }
                    val preferred = listOf(KnowledgeBrowseSection.FISHES, KnowledgeBrowseSection.MAMMALS,
                        KnowledgeBrowseSection.BIRDS, KnowledgeBrowseSection.FUNGI,
                        KnowledgeBrowseSection.PLANTS_FUNGI, KnowledgeBrowseSection.METHODS)
                    val remaining = KnowledgeBrowseSection.entries.filterNot { it in preferred || it == KnowledgeBrowseSection.SEASONAL }
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    val covers = remember(allEntries) {
                        KnowledgeBrowseSection.entries.associateWith { section ->
                            knowledgeBrowseScope(allEntries, section.categories).firstOrNull { !it.article.imageAssetPath.isNullOrBlank() }?.article
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, LocalDensity.current.fontScale, 2)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (preferred + if (expanded) remaining else emptyList()).chunked(columns).forEach { group ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.forEach { section ->
                                        KnowledgeSectionTile(section, counts.getValue(section), { selectedSection = section },
                                            Modifier.weight(1f), covers[section])
                                    }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            KnowledgeSectionTile(KnowledgeBrowseSection.SEASONAL, counts.getValue(KnowledgeBrowseSection.SEASONAL),
                                { selectedSection = KnowledgeBrowseSection.SEASONAL }, Modifier.fillMaxWidth(), null)
                            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (expanded) "Свернуть дополнительные разделы" else "Все разделы · ${KnowledgeBrowseSection.entries.size}")
                            }
                        }
                    }
                }
                item(key = "catalog-field-preparation") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Подготовка к выезду", modifier = Modifier.padding(top = 16.dp),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val fieldSections = listOf(KnowledgeBrowseSection.FISHING_PRACTICE, KnowledgeBrowseSection.HUNTING_PRACTICE,
                            KnowledgeBrowseSection.SAFETY, KnowledgeBrowseSection.GEAR, KnowledgeBrowseSection.SEASONAL)
                        fieldSections.forEach { section ->
                            Card(onClick = {
                                resetBrowseState()
                                selectedSection = section
                                availableOfflineOnly = true
                            }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(categoryIcon(section.categories.first()), contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(section.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Офлайн: ${fieldOfflineCounts.getValue(section)}", style = MaterialTheme.typography.labelMedium)
                                        Text(section.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                                }
                            }
                        }
                    }
                }
                item(key = "catalog-home-personal") {
                  Column {
                    val favoriteEntries = allEntries.filter { it.personal.isFavorite }
                    if (favoriteEntries.isNotEmpty()) {
                        Text("ИЗБРАННЫЕ МАТЕРИАЛЫ · ${favoriteEntries.size}", modifier = Modifier.padding(top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        favoriteEntries.take(4).forEach { entry ->
                            KnowledgeRelatedArticleCard(entry, textScalePercent, enabled = !articleNavigationInProgress) { openArticle(entry, followArticleTrail = false) }
                        }
                    }
                    val recentlyViewed = recentKnowledge(allEntries, 4)
                    if (recentlyViewed.isNotEmpty()) {
                        Text("НЕДАВНО ПРОСМОТРЕННЫЕ · ${allEntries.count { it.personal.lastViewedAt != null }}", modifier = Modifier.padding(top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        recentlyViewed.forEach { entry ->
                            KnowledgeRelatedArticleCard(entry, textScalePercent, enabled = !articleNavigationInProgress) { openArticle(entry, followArticleTrail = false) }
                        }
                    }
                    MyCollectionsPanel(
                        collections = collections,
                        collectionLoadError = collectionLoadError,
                        entries = allEntries,
                        busy = collectionMutationInProgress,
                        onRetry = { scope.launch { refreshCollections() } },
                        onCreate = { editingCollection = null; collectionEditorOpen = true },
                        onCreateSuggested = { name ->
                            performCollectionMutation(action = { collectionsRepository.createCollection(name) })
                        },
                        onOpen = { selectedCollectionId = it.id; collectionActionMessage = null }
                    )
                }

                  }
                }
                item(key = "catalog-personal") {
                  Column {
                val currentArticleIds = allEntries.mapTo(mutableSetOf()) { it.article.id }
                val retiredRecords = rawPersonalRecords.filterNot { it.articleId in currentArticleIds }
                if (retiredRecords.isNotEmpty()) {
                    Text("ЛИЧНЫЕ ЗАПИСИ БЕЗ СТАТЬИ В ТЕКУЩЕМ КАТАЛОГЕ", modifier = Modifier.padding(top = 16.dp, bottom = 7.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    retiredRecords.forEach { record ->
                        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                Text("ID статьи: ${record.articleId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${if (record.isFavorite) "В избранном" else "Не в избранном"} · ${if (record.isSavedOffline) "сохранено офлайн" else "не сохранено офлайн"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (record.note.isNotBlank()) Text(record.note, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                LocalExportButton(
                                    request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", record.articleId, "KNOWLEDGE-${record.articleId}", requiresStoredPersonalRow = true)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(88.dp))
                  }
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (collectionEditorOpen) {
        CollectionEditorDialog(
            repository = collectionsRepository,
            collection = editingCollection,
            pendingCreate = pendingCreateRetry,
            onPendingCreate = onPendingCreateRetryChange,
            onDismiss = {
                if (!collectionMutationInProgress) {
                    collectionEditorOpen = false
                    if (reopenAddDialogAfterCreate && pendingCreateRetry == null) {
                        reopenAddDialogAfterCreate = false
                        showAddToCollectionDialog = true
                    }
                }
            },
            onSaved = {
                collectionEditorOpen = false
                editingCollection = null
                onPendingCreateRetryChange(null)
                scope.launch {
                    refreshCollections()
                    if (reopenAddDialogAfterCreate) {
                        reopenAddDialogAfterCreate = false
                        showAddToCollectionDialog = true
                    }
                }
            }
        )
    }
    val addArticleId = addToCollectionArticleId
    if (showAddToCollectionDialog && addArticleId != null) {
        AddArticleToCollectionsDialog(
            articleId = addArticleId,
            collections = collections,
            loadError = collectionLoadError,
            busy = collectionMutationInProgress,
            actionMessage = collectionActionMessage,
            actionUncertain = collectionActionUncertain,
            onRetry = { scope.launch { refreshCollections() } },
            onCreateCollection = {
                showAddToCollectionDialog = false
                reopenAddDialogAfterCreate = true
                editingCollection = null
                collectionEditorOpen = true
            },
            onConfirm = { ids -> addArticleToSelectedCollections(addArticleId, ids) },
            onDismiss = { if (!collectionMutationInProgress) showAddToCollectionDialog = false }
        )
    }
    if (showArticlePicker && selectedCollection != null) {
        AddArticlesToCollectionDialog(
            collection = selectedCollection,
            entries = allEntries,
            busy = collectionMutationInProgress,
            actionMessage = collectionActionMessage,
            actionUncertain = collectionActionUncertain,
            onConfirm = { ids ->
                performCollectionMutation(
                    action = { collectionsRepository.addArticles(selectedCollection.id, ids) },
                    onSuccess = { showArticlePicker = false }
                )
            },
            onDismiss = { if (!collectionMutationInProgress) showArticlePicker = false }
        )
    }
    deleteCollectionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!collectionMutationInProgress) deleteCollectionTarget = null },
            title = { Text("Удалить подборку?") },
            text = {
                Column {
                    Text("Будет удалена только подборка «${target.name}». Статьи и личные заметки останутся без изменений.")
                    collectionActionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), color = if (collectionActionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !collectionMutationInProgress && collectionLoadError == null,
                    onClick = {
                        performCollectionMutation(
                            action = { collectionsRepository.deleteCollection(target.id) },
                            onSuccess = {
                                deleteCollectionTarget = null
                                selectedCollectionId = null
                                collectionActionMessage = null
                            },
                            onUncertainResolved = {
                                collectionLoadError == null && collections?.none { it.id == target.id } == true
                            }
                        )
                    }
                ) { Text(if (collectionMutationInProgress) "Удаляем…" else "Удалить") }
            },
            dismissButton = { TextButton(onClick = { deleteCollectionTarget = null }, enabled = !collectionMutationInProgress) { Text("Отмена") } }
        )
    }
}

@Composable
private fun PendingCollectionCreateBanner(retry: KnowledgeCollectionCreateRetry, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Не подтверждено создание «${retry.name}». Повтор использует тот же ID.",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            TextButton(onClick = onRetry) { Text("Проверить") }
        }
    }
}

@Composable
private fun MyCollectionsPanel(
    collections: List<KnowledgeCollection>?,
    collectionLoadError: String?,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    onCreateSuggested: (String) -> Unit,
    onOpen: (KnowledgeCollection) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("МОИ ПОДБОРКИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Личные списки материалов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!collections.isNullOrEmpty()) {
                TextButton(onClick = onCreate, enabled = !busy && collectionLoadError == null) { Text("Создать") }
            }
        }
        val suggestedNames = listOf(
            "Подготовка к рыбалке", "Зимняя рыбалка", "Охотничий сезон",
            "Следы животных", "Безопасность в лесу", "Мои справочники"
        )
        val existingNames = collections.orEmpty().mapTo(mutableSetOf()) { it.name.lowercase(Locale.ROOT) }
        val unusedSuggestions = suggestedNames.filterNot { it.lowercase(Locale.ROOT) in existingNames }
        if (collections != null && collectionLoadError == null && unusedSuggestions.isNotEmpty()) {
            Text("ПУСТЫЕ ЗАГОТОВКИ · добавь материалы самостоятельно", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                unusedSuggestions.forEach { name ->
                    FilterChip(selected = false, onClick = { onCreateSuggested(name) }, enabled = !busy, label = { Text(name) })
                }
            }
        }
        val overview = knowledgeCollectionOverviewState(collections, collectionLoadError)
        when (overview) {
            is KnowledgeCollectionOverviewState.Error -> CollectionLoadFailure(overview.message, onRetry)
            KnowledgeCollectionOverviewState.Loading -> Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            KnowledgeCollectionOverviewState.Empty -> Card(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                shape = DikoraTokens.cardRadius,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Создай подборку для своих маршрутов и тем.", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onCreate, enabled = !busy) { Text("Создать подборку") }
                }
            }
            is KnowledgeCollectionOverviewState.Items -> overview.collections.forEach { collection ->
                val entriesById = entries.associateBy { it.article.id }
                val unresolvedCount = unresolvedCollectionArticleCount(collection, entriesById)
                Card(
                    onClick = { onOpen(collection) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(collection.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                buildString {
                                    append("Материалов: ${collection.articleIds.size}")
                                    if (unresolvedCount > 0) append(" · нет в каталоге: $unresolvedCount")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (unresolvedCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onOpen(collection) }, enabled = !busy) { Text("Открыть") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionLoadFailure(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(DikoraTokens.pageGutterCompact),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("Не удалось прочитать подборки", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
            Text(message, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onRetry) { Text("Повторить чтение") }
        }
    }
}

@Composable
private fun KnowledgeCollectionDetail(
    collection: KnowledgeCollection,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onOpenArticle: (KnowledgeEntry) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddArticles: () -> Unit,
    onRemoveArticle: (String) -> Unit,
    onReorder: (List<String>) -> Unit
) {
    var collectionQuery by rememberSaveable(collection.id) { mutableStateOf("") }
    var collectionFilter by rememberSaveable(collection.id) { mutableStateOf("ALL") }
    val filter = ru.dikora.app.data.knowledge.CollectionBrowseFilter.entries.firstOrNull { it.name == collectionFilter }
        ?: ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL
    val overview = remember(collection, entries, collectionQuery, filter) {
        ru.dikora.app.data.knowledge.browseCollection(collection, entries, collectionQuery, filter)
    }
    val entriesById = remember(entries) { entries.groupBy { it.article.id }.mapNotNull { (id, rows) ->
        rows.distinct().singleOrNull()?.let { id to it }
    }.toMap() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        if (!collection.description.isNullOrBlank()) {
            Text(collection.description, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val missingCount = unresolvedCollectionArticleCount(collection, entriesById)
        Text(
            "${collection.articleIds.size} материалов${if (missingCount > 0) " · отсутствуют в каталоге: $missingCount" else ""}",
            modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
            color = if (missingCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Изменить") }
            TextButton(onClick = onAddArticles, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Добавить материалы") }
            TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Удалить") }
        }
        actionMessage?.let {
            Text(
                it,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
            )
        }
        Text("Доступных: ${overview.available} · не открывали: ${overview.unopened} · требуют внимания: ${overview.attention}",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(collectionQuery, { collectionQuery = it.take(200) }, label = { Text("Поиск внутри подборки") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ru.dikora.app.data.knowledge.CollectionBrowseFilter.entries.forEach { option ->
                FilterChip(selected = filter == option, onClick = { collectionFilter = option.name }, label = { Text(option.label) })
            }
        }
        Text("Показано: ${overview.rows.size} из ${collection.articleIds.size}", style = MaterialTheme.typography.bodySmall)
        if (collectionQuery.isNotBlank() || filter != ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL) {
            Text("Для изменения порядка сбросьте поиск и фильтр.", style = MaterialTheme.typography.bodySmall)
        }
        if (collection.articleIds.isEmpty()) {
            KnowledgeEmptyState("В подборке пока нет материалов")
        } else if (overview.rows.isEmpty()) {
            KnowledgeEmptyState("Нет материалов по выбранному фильтру")
        } else {
            overview.rows.forEach { row ->
                val index = row.index
                val articleId = row.articleId
                CollectionArticleRow(
                    index = index,
                    articleId = articleId,
                    entry = when (val resolution = resolveCollectionArticle(articleId, entriesById)) {
                        is KnowledgeCollectionArticleResolution.Available -> resolution.entry
                        is KnowledgeCollectionArticleResolution.Archived -> resolution.entry
                        is KnowledgeCollectionArticleResolution.Missing -> null
                    },
                    count = collection.articleIds.size,
                    busy = busy,
                    canReorder = collectionQuery.isBlank() && filter == ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL,
                    onOpen = { entry -> onOpenArticle(entry) },
                    onRemove = { onRemoveArticle(articleId) },
                    onMove = { offset ->
                        if (collectionQuery.isBlank() && filter == ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL) {
                            moveCollectionArticle(collection.articleIds, index, offset)?.let(onReorder)
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun CollectionArticleRow(
    index: Int,
    articleId: String,
    entry: KnowledgeEntry?,
    count: Int,
    busy: Boolean,
    canReorder: Boolean,
    onOpen: (KnowledgeEntry) -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit
) {
    val background = if (entry == null) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    Card(
        onClick = { entry?.let(onOpen) },
        enabled = entry != null && !busy,
        modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
            if (entry == null) {
                Text("Материал отсутствует в текущем каталоге", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Ссылка сохранена: $articleId", modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    buildString {
                        append(entry.article.category.label)
                        if (entry.article.isArchived) append(" · Архивная статья")
                    },
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.article.isArchived) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onMove(-1) }, enabled = !busy && canReorder && index > 0) { Text("↑ Вверх") }
                TextButton(onClick = { onMove(1) }, enabled = !busy && canReorder && index < count - 1) { Text("↓ Вниз") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRemove, enabled = !busy) { Text("Убрать из подборки") }
            }
        }
    }
}

@Composable
private fun CollectionEditorDialog(
    repository: KnowledgeCollectionRepository,
    collection: KnowledgeCollection?,
    pendingCreate: KnowledgeCollectionCreateRetry?,
    onPendingCreate: (KnowledgeCollectionCreateRetry?) -> Unit,
    onDismiss: () -> Unit,
    onSaved: (KnowledgeCollection) -> Unit
) {
    var name by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.name ?: collection?.name.orEmpty()) }
    var description by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.description ?: collection?.description.orEmpty()) }
    var retryCollectionId by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.collectionId) }
    var errorMessage by remember(collection?.id) { mutableStateOf<String?>(null) }
    var uncertain by remember(collection?.id) { mutableStateOf(false) }
    var busy by remember(collection?.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (collection == null) "Новая подборка" else "Изменить подборку") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMessage = null },
                    label = { Text("Название") },
                    singleLine = true,
                    enabled = !busy && (collection != null || retryCollectionId == null),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMessage = null },
                    label = { Text("Описание · необязательно") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !busy && (collection != null || retryCollectionId == null),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text("Название до 80 символов, описание до 500. Текст не обрезается автоматически.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMessage?.let {
                    Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (uncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val normalizedName = name.trim()
                val validationError = when {
                    normalizedName.isEmpty() -> "Укажи название подборки."
                    normalizedName.codePointCount(0, normalizedName.length) > 80 -> "Название не должно превышать 80 символов."
                    description.codePointCount(0, description.length) > 500 -> "Описание не должно превышать 500 символов."
                    else -> null
                }
                if (validationError != null) {
                    errorMessage = validationError
                    uncertain = false
                    return@TextButton
                }
                busy = true
                errorMessage = null
                val submittedName = normalizedName
                val submittedDescription = description.ifEmpty { null }
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            if (collection != null) repository.updateDetails(collection.id, submittedName, submittedDescription)
                            else retryCollectionId?.let { repository.createCollectionWithId(it, submittedName, submittedDescription) }
                                ?: repository.createCollection(submittedName, submittedDescription)
                        }
                        when (result) {
                            is CollectionOperationResult.Success -> onSaved(result.value)
                            is CollectionOperationResult.Failure -> {
                                errorMessage = result.message
                                uncertain = false
                            }
                            is CollectionOperationResult.Uncertain -> {
                                retryCollectionId = result.operationId ?: retryCollectionId
                                if (collection == null) {
                                    retryCollectionId?.let { id ->
                                        onPendingCreate(KnowledgeCollectionCreateRetry(id, submittedName, submittedDescription))
                                    }
                                }
                                errorMessage = "Не удалось подтвердить сохранение. Повтори попытку с тем же ID. ${result.message}"
                                uncertain = true
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        errorMessage = error.message ?: "Не удалось сохранить подборку."
                        uncertain = true
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "Сохраняем…" else if (retryCollectionId != null && collection == null) "Повторить безопасно" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Отмена") } }
    )
}

@Composable
private fun AddArticleToCollectionsDialog(
    articleId: String,
    collections: List<KnowledgeCollection>?,
    loadError: String?,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onRetry: () -> Unit,
    onCreateCollection: () -> Unit,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by remember(articleId) { mutableStateOf<Set<String>>(emptySet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить в подборку") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text("Выбери одну или несколько подборок. Личные заметки здесь не отображаются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                actionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                when {
                    loadError != null -> {
                        Text(loadError, modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onRetry) { Text("Повторить чтение") }
                    }
                    collections == null -> CircularProgressIndicator(modifier = Modifier.padding(16.dp).size(24.dp), strokeWidth = 2.dp)
                    collections.isEmpty() -> Text("Подборок пока нет.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    else -> collections.forEach { collection ->
                        val alreadyAdded = articleId in collection.articleIds
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = collection.id in selectedIds || alreadyAdded,
                                onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + collection.id else selectedIds - collection.id },
                                enabled = !busy && !alreadyAdded
                            )
                            Column(Modifier.weight(1f)) {
                                Text(collection.name, style = MaterialTheme.typography.bodyMedium)
                                Text(if (alreadyAdded) "Уже добавлено" else "Материалов: ${collection.articleIds.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedIds.toList()) }, enabled = !busy && loadError == null && selectedIds.isNotEmpty()) {
                Text(if (busy) "Добавляем…" else "Добавить")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCreateCollection, enabled = !busy && loadError == null) { Text("Создать новую") }
                TextButton(onClick = onDismiss, enabled = !busy) { Text("Закрыть") }
            }
        }
    )
}

@Composable
private fun AddArticlesToCollectionDialog(
    collection: KnowledgeCollection,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by rememberSaveable(collection.id) { mutableStateOf<List<String>>(emptyList()) }
    val memberIds = remember(collection.articleIds) { collection.articleIds.toHashSet() }
    val available = remember(entries, memberIds) { entries.filterNot { it.article.id in memberIds } }
    val availableIds = remember(available) { available.mapTo(hashSetOf()) { it.article.id } }
    val validSelection = remember(selectedIds, availableIds) { selectedIds.filter { it in availableIds } }
    val checkedIds = remember(validSelection) { validSelection.toHashSet() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить материалы") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    Text("Выбери материалы для «${collection.name}». Они будут добавлены в порядке выбора.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    actionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                }
                if (available.isEmpty()) {
                    item {
                        Text("Все доступные статьи уже входят в эту подборку.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                items(available, key = { it.article.id }) { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = entry.article.id in checkedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + entry.article.id else selectedIds.filterNot { it == entry.article.id }
                            },
                            enabled = !busy
                        )
                        Column(Modifier.weight(1f)) {
                            Text(entry.article.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (entry.article.isArchived) "${entry.article.category.label} · архивная статья" else entry.article.category.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(validSelection) }, enabled = !busy && validSelection.isNotEmpty()) {
                Text(if (busy) "Добавляем…" else "Добавить выбранное")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Закрыть") } }
    )
}

private enum class KnowledgeBrowseSection(
    val title: String,
    val description: String,
    val categories: Set<KnowledgeCategory>
) {
    FISHES("Рыбы", "Профили видов и наблюдательные заметки.", setOf(KnowledgeCategory.FISH)),
    BIRDS("Птицы", "Внешние признаки, местообитания и осторожное наблюдение.", setOf(KnowledgeCategory.BIRDS)),
    MAMMALS("Звери и млекопитающие", "Наблюдения, следы и безопасная дистанция.", setOf(KnowledgeCategory.MAMMALS)),
    PLANTS_FUNGI("Растения", "Деревья, мхи и другие растительные материалы.", setOf(KnowledgeCategory.PLANTS)),
    FUNGI("Грибы", "Виды грибов и признаки для наблюдения. Не определяет съедобность.", setOf(KnowledgeCategory.FUNGI)),
    INSECTS("Насекомые", "Бабочки, жуки, стрекозы и другие насекомые.", setOf(KnowledgeCategory.INSECTS)),
    ARACHNIDS("Паукообразные", "Пауки, клещи и сенокосцы.", setOf(KnowledgeCategory.ARACHNIDS)),
    AMPHIBIANS("Земноводные", "Лягушки, жабы и тритоны.", setOf(KnowledgeCategory.AMPHIBIANS)),
    REPTILES("Пресмыкающиеся", "Ящерицы, змеи и черепахи.", setOf(KnowledgeCategory.REPTILES)),
    TRACKS("Следы и признаки животных", "Наблюдательные признаки с оговорками о точности определения.", setOf(KnowledgeCategory.TRACKS)),
    FISHING_PRACTICE("Подготовка к рыбалке", "Общие руководства и снаряжение для выхода на природу.", setOf(KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES)),
    HUNTING_PRACTICE("Подготовка к охоте", "Общая экипировка, наблюдения и следы; не календарь охоты.", setOf(KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES)),
    GEAR("Снаряжение", "Назначение, выбор и подготовка экипировки.", setOf(KnowledgeCategory.GEAR)),
    METHODS("Методы и техники", "Практические руководства из фактически доступного каталога.", setOf(KnowledgeCategory.GUIDES)),
    SAFETY("Безопасность", "Памятки не заменяют актуальные инструкции служб и профессиональную подготовку.", setOf(KnowledgeCategory.SAFETY)),
    LEGISLATION("Правила и законодательство", "Только проверка официальных источников; карточки не являются юридической консультацией.", setOf(KnowledgeCategory.REGULATIONS)),
    SEASONAL("Сезоны и природный календарь", "Общие сезонные сведения без фиктивных сроков активности или разрешений.", setOf(KnowledgeCategory.SEASONAL))
}

@Composable
private fun KnowledgeSectionTile(
    section: KnowledgeBrowseSection, count: Int, onClick: () -> Unit,
    modifier: Modifier = Modifier, cover: KnowledgeArticle? = null
) {
    val context = LocalContext.current.applicationContext
    val path = cover?.imageAssetPath
    val credit = androidx.compose.runtime.key(cover?.id, path) {
        val checked by produceState<KnowledgePhoto?>(null, cover?.id, path) {
            if (cover != null && !path.isNullOrBlank()) {
                value = loadBundledKnowledgeGallery(context, cover.id, path).photos.firstOrNull()?.takeIf { it.path == path }
            }
        }
        checked
    }
    val decorative = when (section) {
        KnowledgeBrowseSection.METHODS -> "images/map_landscape.jpg"
        KnowledgeBrowseSection.SEASONAL -> "images/dalveter/season_autumn.webp"
        else -> null
    }
    Card(onClick = onClick, modifier = modifier.heightIn(min = 104.dp), shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 104.dp), contentAlignment = Alignment.BottomStart) {
            val photo = credit
            if (photo != null) DikoraAssetImage(photo.path, null, Modifier.matchParentSize(), maxEdge = KNOWLEDGE_THUMBNAIL_EDGE)
            else if (decorative != null) DikoraAssetImage(decorative, null, Modifier.matchParentSize(), maxEdge = 640)
            else Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(DikoraPalette.NatureGreen, DikoraPalette.ForestGreen))))
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6102119)))))
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(categoryIcon(section.categories.first()), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                Text(section.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                Text("$count материалов", style = MaterialTheme.typography.labelSmall, color = Color.White)
                if (photo != null) Text("Фото: ${photo.author} · ${photo.license}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                if (LocalDensity.current.fontScale >= 1.3f) Text(section.description, style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

private fun List<KnowledgeEntry>.forBrowseSection(section: KnowledgeBrowseSection): List<KnowledgeEntry> =
    filter { it.article.category in section.categories }.distinctBy { it.article.id }

private fun recommendKnowledgeEntries(
    current: KnowledgeEntry,
    catalogueEntries: List<KnowledgeEntry>,
    limit: Int = 5
): List<KnowledgeEntry> {
    if (limit <= 0) return emptyList()
    val candidates = catalogueEntries.distinctBy { it.article.id }
        .filter { it.article.id != current.article.id && !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
    val sameCategory = candidates
        .filter { it.article.category == current.article.category }
        .sortedWith(compareBy<KnowledgeEntry> { it.article.title.lowercase(Locale.ROOT) }.thenBy { it.article.id })
    val sameCategoryIds = sameCategory.mapTo(mutableSetOf()) { it.article.id }
    val overlappingCategories = KnowledgeBrowseSection.entries
        .filter { current.article.category in it.categories }
        .flatMap { it.categories }
        .toSet() - current.article.category
    val relatedCategories = candidates
        .filter { it.article.id !in sameCategoryIds && it.article.category in overlappingCategories }
        .sortedWith(
            compareBy<KnowledgeEntry> { it.article.category.ordinal }
                .thenBy { it.article.title.lowercase(Locale.ROOT) }
                .thenBy { it.article.id }
        )
    return (sameCategory + relatedCategories).take(limit)
}

private fun adjacentKnowledgeEntries(
    current: KnowledgeEntry,
    catalogueEntries: List<KnowledgeEntry>
): Pair<KnowledgeEntry?, KnowledgeEntry?> {
    val siblings = catalogueEntries.asSequence()
        .filter { it.article.category == current.article.category }
        .distinctBy { it.article.id }
        .sortedWith(compareBy<KnowledgeEntry> { it.article.title.lowercase(Locale.ROOT) }.thenBy { it.article.id })
        .toList()
    val index = siblings.indexOfFirst { it.article.id == current.article.id }
    if (index < 0) return null to null
    return siblings.getOrNull(index - 1) to siblings.getOrNull(index + 1)
}

@Composable
private fun KnowledgeRelatedArticleCard(
    entry: KnowledgeEntry,
    textScalePercent: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (entry.article.summary.isNotBlank()) {
                Text(entry.article.summary, modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall.scaledKnowledgeText(textScalePercent), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.article.category.label, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                entry.article.sourceStatus.userFacingLabel(),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.article.sourceStatus == KnowledgeSourceStatus.VERIFIED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            if (entry.article.sourceStatus != KnowledgeSourceStatus.VERIFIED) {
                Text("Статус требует учёта перед использованием материала.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            entry.article.verifiedAt?.let { verifiedAt ->
                Text("Дата последней проверки: ${formatKnowledgeDate(verifiedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.article.isArchived) {
                Text("Архивная версия каталога", modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun KnowledgeArticleCard(
    entry: KnowledgeEntry,
    repository: KnowledgeRepository,
    personalWritable: Boolean,
    onOpen: () -> Unit,
    onFavorite: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            entry.article.imageAssetPath?.takeIf { it.isNotBlank() }?.let { path ->
                KnowledgeAssetImage(entry.article.id, path, Modifier.fillMaxWidth().height(176.dp).clickable(onClick = onOpen))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val imagePath = entry.article.imageAssetPath
                if (imagePath.isNullOrBlank()) {
                    Surface(shape = DikoraTokens.controlRadius, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Icon(categoryIcon(entry.article.category), null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(12.dp).size(24.dp))
                    }
                }
                Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                    Text(entry.article.category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(entry.article.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    entry.article.scientificName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                IconButton(
                    enabled = personalWritable,
                    onClick = { onFavorite(!entry.personal.isFavorite) },
                    modifier = Modifier.semantics { contentDescription = if (entry.personal.isFavorite) "Удалить из избранного" else "Добавить в избранное" }
                ) {
                    Text(if (entry.personal.isFavorite) "★" else "☆", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.article.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                val verified = entry.article.sourceStatus == KnowledgeSourceStatus.VERIFIED
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (verified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(entry.article.sourceStatus.userFacingLabel(), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (verified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (entry.article.isArchived) Text("Архивная версия", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                if (entry.article.isOfflineAvailable) Text("Доступно офлайн", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onOpen, modifier = Modifier.align(Alignment.End)) {
                Text("Читать статью")
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", entry.article.id, "KNOWLEDGE-${entry.article.id}")
            )
        }
    }
}

@Composable
private fun KnowledgeTextSizeControls(
    textScalePercent: Int,
    onTextScalePercentChange: (Int) -> Unit
) {
    val sizes = KnowledgeReaderPreferences.supportedTextScales
    val currentIndex = sizes.indexOf(textScalePercent).coerceAtLeast(0)
    val smaller = sizes.getOrNull(currentIndex - 1)
    val larger = sizes.getOrNull(currentIndex + 1)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = DikoraTokens.controlRadius,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            val stacked = stackDikoraSection(maxWidth.value, LocalDensity.current.fontScale)
            val label: @Composable () -> Unit = {
                Text("Размер текста", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val stepper: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    IconButton(
                        onClick = { smaller?.let(onTextScalePercentChange) },
                        enabled = smaller != null,
                        modifier = Modifier.semantics { contentDescription = "Уменьшить размер основного текста" }
                    ) { Text("A−", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    Text(
                        "$textScalePercent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { contentDescription = "Размер основного текста: $textScalePercent процентов" }
                    )
                    IconButton(
                        onClick = { larger?.let(onTextScalePercentChange) },
                        enabled = larger != null,
                        modifier = Modifier.semantics { contentDescription = "Увеличить размер основного текста" }
                    ) { Text("A+", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                }
            }
            val reset: @Composable () -> Unit = {
                TextButton(
                    onClick = { onTextScalePercentChange(KnowledgeReaderPreferences.DEFAULT_TEXT_SCALE_PERCENT) },
                    enabled = textScalePercent != KnowledgeReaderPreferences.DEFAULT_TEXT_SCALE_PERCENT,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Обычный размер текста: 100 процентов" }
                ) { Text("100%") }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    label()
                    stepper()
                    reset()
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.weight(1f)) { label() }
                    stepper()
                    reset()
                }
            }
        }
    }
}

private fun TextStyle.scaledKnowledgeText(percent: Int): TextStyle {
    if (percent == 100) return this
    val scale = percent / 100f
    val newFontSize = if (fontSize.isSpecified) fontSize * scale else fontSize
    val newLineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight
    return copy(fontSize = newFontSize, lineHeight = newLineHeight)
}

@Composable
private fun KnowledgeReader(
    entry: KnowledgeEntry,
    onAskArticle: (() -> Unit)?,
    comparisonSelected: Boolean,
    comparisonCount: Int,
    onToggleComparison: () -> Unit,
    onCompare: () -> Unit,
    textScalePercent: Int,
    onTextScalePercentChange: (Int) -> Unit,
    recommendations: List<KnowledgeEntry>,
    previousArticle: KnowledgeEntry?,
    nextArticle: KnowledgeEntry?,
    personalWarning: String?,
    busy: Boolean,
    navigationBusy: Boolean,
    onFavorite: (Boolean) -> Unit,
    onOffline: (Boolean) -> Unit,
    onSaveNote: (String) -> Unit,
    onAddToCollection: () -> Unit,
    collectionsEnabled: Boolean,
    onOpenRelated: (KnowledgeEntry) -> Unit,
    onOpenAdjacent: (KnowledgeEntry) -> Unit,
    onOpenGear: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenSafety: () -> Unit
) {
    var note by rememberSaveable(entry.article.id) { mutableStateOf(entry.personal.note) }
    var sourceOpenError by remember(entry.article.id) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val article = entry.article
    val readerScroll = androidx.compose.runtime.key(article.id) { rememberScrollState() }
    Column(Modifier.fillMaxSize().verticalScroll(readerScroll).padding(horizontal = DikoraTokens.pageGutter)) {
        article.imageAssetPath?.let { path -> KnowledgeGallery(article.id, article.title, path) }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(article.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            article.scientificName?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(article.category.materialType().label + " · " + article.category.label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold)
            }
            Text(article.summary, style = MaterialTheme.typography.bodyMedium.scaledKnowledgeText(textScalePercent))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { onFavorite(!entry.personal.isFavorite) },
                    enabled = !busy && personalWarning == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(if (entry.personal.isFavorite) "★ В избранном" else "☆ В избранное") }
                androidx.compose.material3.OutlinedButton(
                    onClick = { onOffline(!entry.personal.isSavedOffline) },
                    enabled = !busy && personalWarning == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(if (entry.personal.isSavedOffline) "В офлайн-коллекции" else "В офлайн-коллекцию") }
            }
        }
        KnowledgeVerificationNotice(article)
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            shape = DikoraTokens.cardRadiusLarge,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Краткое описание", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Полный материал и источники ниже.", style = MaterialTheme.typography.bodySmall)
                Text(if (article.isOfflineAvailable) "Доступно офлайн" else "Может потребоваться сеть",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (article.subjects.isNotEmpty()) {
            Text("Субъекты в записях наблюдений: ${article.subjects.joinToString()}", style = MaterialTheme.typography.bodySmall)
        }
        if (article.isArchived) Text("Это архивная версия каталога. Проверь актуальные сведения по указанному источнику.", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = onToggleComparison, enabled = comparisonSelected || comparisonCount < 4) {
                Text(if (comparisonSelected) "Убрать из сравнения" else "Добавить к сравнению")
            }
            TextButton(onClick = onCompare, enabled = comparisonCount >= 2) { Text("Сравнить · $comparisonCount/4") }
        }
        article.evidence.forEach { row ->
            if (row.sourceUrl.isOpenableKnowledgeSource()) {
                TextButton(onClick = { sourceOpenError = runCatching { uriHandler.openUri(row.sourceUrl) }.isFailure }) {
                    Text("${row.kind.label} · ${row.checkedOn}")
                }
            }
        }
        if (onAskArticle != null) {
            TextButton(onClick = onAskArticle) { Text("Задать вопрос по статье") }
        }
        Text(
            article.verifiedAt?.let { "Дата последней проверки: ${formatKnowledgeDate(it)}" } ?: "Дата проверки не указана",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(
            onClick = onAddToCollection,
            enabled = collectionsEnabled && !busy,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
        ) { Text("Добавить в подборку") }
        KnowledgeTextSizeControls(textScalePercent, onTextScalePercentChange)
        KnowledgeArticleBody(article.body, textScalePercent)

        if (article.regionalNotes.isNotBlank()) {
            KnowledgeInfoBlock("Региональные сведения", article.regionalNotes, textScalePercent)
        }
        if (article.seasonalNotes.isNotBlank()) {
            KnowledgeInfoBlock("Сезонные особенности", article.seasonalNotes, textScalePercent)
        }



        if (recommendations.isNotEmpty()) {
            Text("МАТЕРИАЛЫ ПО ЭТОЙ ТЕМЕ", modifier = Modifier.padding(top = 20.dp, bottom = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            recommendations.forEach { related ->
                KnowledgeRelatedArticleCard(
                    entry = related,
                    textScalePercent = textScalePercent,
                    enabled = !navigationBusy,
                    onClick = { onOpenRelated(related) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                Text("ПЕРЕХОДЫ DALVETER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Это тематические переходы к модулям, а не сохранённые связи пользовательских данных.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (article.category == KnowledgeCategory.GEAR) {
                    TextButton(onClick = onOpenGear, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть снаряжение") }
                }
                if (article.category == KnowledgeCategory.SAFETY) {
                    TextButton(onClick = onOpenSafety, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть безопасность") }
                }
                TextButton(onClick = onOpenPlanner, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть планировщик") }
                TextButton(onClick = onOpenJournal, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть дневник") }
                Text("В этой версии статей нет стабильных ID мест MAP или предметов GEAR; персональные связи с ними не приписываются.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(15.dp)) {
                Text("ИСТОЧНИКИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (article.sourceTitle.isNotBlank()) {
                    Text(article.sourceTitle, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                }
                article.sourceUrl?.let { url ->
                    Text(url, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (url.isOpenableKnowledgeSource()) {
                        TextButton(onClick = {
                            sourceOpenError = runCatching { uriHandler.openUri(url) }.isFailure
                        }) {
                            Text("Открыть источник во внешнем приложении")
                        }
                    }
                }
                Text(
                    "Указание источника само по себе не подтверждает каждый тезис статьи. Ссылка не проверялась приложением.",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sourceOpenError) {
                    Text("Не удалось передать ссылку системному приложению.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Text("ЛИЧНАЯ ЗАМЕТКА", modifier = Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        DikoraInputField(
            value = note,
            onValueChange = { note = it },
            label = "Твои наблюдения",
            enabled = personalWarning == null,
            modifier = Modifier.padding(top = 6.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 3,
            maxLines = 8
        )
        Button(onClick = { onSaveNote(note) }, enabled = !busy && personalWarning == null && note.trim() != entry.personal.note, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = DikoraTokens.controlRadius) { Text("Сохранить заметку") }
        if (previousArticle != null || nextArticle != null) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                previousArticle?.let { previous ->
                    TextButton(
                        onClick = { onOpenAdjacent(previous) },
                        enabled = !navigationBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("← Предыдущая статья") }
                }
                nextArticle?.let { next ->
                    TextButton(
                        onClick = { onOpenAdjacent(next) },
                        enabled = !navigationBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Следующая статья →") }
                }
            }
        }
        Spacer(Modifier.height(88.dp))
    }
}

@Composable
private fun KnowledgeArticleBody(body: String, textScalePercent: Int) {
    val orderedStep = remember { Regex("""^\d+[.)]\s+.+$""") }
    val blocks = remember(body) {
        body.replace("\r\n", "\n").split(Regex("""\n\s*\n"""))
            .map(String::trim).filter(String::isNotBlank)
            .flatMap { block ->
                val lines = block.lines()
                if (lines.first().startsWith("## ") && lines.size > 1)
                    listOf(lines.first(), lines.drop(1).joinToString("\n"))
                else listOf(block)
            }
    }
    val bodyStyle = MaterialTheme.typography.bodyLarge.scaledKnowledgeText(textScalePercent)
    Text("Основной материал", modifier = Modifier.padding(top = 18.dp),
        style = MaterialTheme.typography.titleLarge.scaledKnowledgeText(textScalePercent),
        fontWeight = FontWeight.Bold)
    blocks.forEach { block ->
        val lines = block.lines().map(String::trim).filter(String::isNotBlank)
        when {
            block.startsWith("## ") -> Text(block.removePrefix("## ").trim(),
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.titleMedium.scaledKnowledgeText(textScalePercent),
                fontWeight = FontWeight.Bold)
            lines.isNotEmpty() && lines.all { it.startsWith("- ") || it.startsWith("• ") } ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", style = bodyStyle, color = MaterialTheme.colorScheme.primary)
                            Text(line.drop(2).trim(), modifier = Modifier.weight(1f), style = bodyStyle)
                        }
                    }
                }
            lines.isNotEmpty() && lines.all(orderedStep::matches) ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEach { line -> Text(line, style = bodyStyle) }
                }
            block.startsWith("ВАЖНО:", ignoreCase = true) || block.startsWith("ПРЕДУПРЕЖДЕНИЕ:", ignoreCase = true) ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(block, modifier = Modifier.padding(14.dp), style = bodyStyle,
                        color = MaterialTheme.colorScheme.onErrorContainer)
                }
            else -> Text(block, modifier = Modifier.padding(top = 12.dp), style = bodyStyle)
        }
    }
}

@Composable
private fun KnowledgeVerificationNotice(article: KnowledgeArticle) {
    val isVerified = article.sourceStatus == KnowledgeSourceStatus.VERIFIED
    val background = if (isVerified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
    val foreground = if (isVerified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
    val statusExplanation = when (article.sourceStatus) {
        KnowledgeSourceStatus.NEEDS_VERIFICATION -> "Материал не прошёл редакционную проверку. Не используй его как подтверждение биологических, правовых или медицинских фактов."
        KnowledgeSourceStatus.REFERENCE -> "Это справочная заметка, а не подтверждение каждого тезиса. Источник и региональную применимость нужно сверить самостоятельно."
        KnowledgeSourceStatus.PARTIALLY_VERIFIED -> "Проверена только часть содержания. Область проверки должна быть уточнена в источниках; остальные сведения не считай подтверждёнными."
        KnowledgeSourceStatus.VERIFIED -> "Материал отмечен как проверенный редактором по указанным источникам. Проверяй указанную дату и область применимости."
        KnowledgeSourceStatus.OUTDATED -> "Материал помечен как устаревший. Не используй его для текущих решений без новой проверки."
        KnowledgeSourceStatus.WITHDRAWN -> "Материал снят с публикации. Он оставлен для объяснения статуса, но не должен служить практической рекомендацией."
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(article.sourceStatus.userFacingLabel(), style = MaterialTheme.typography.titleSmall, color = foreground, fontWeight = FontWeight.Bold)
            Text(statusExplanation, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = foreground)
            when (article.category) {
                KnowledgeCategory.REGULATIONS -> Text(
                    "Офлайн-копия может устареть. Регион и дата актуальности должны быть подтверждены официальной публикацией для конкретной территории; дата проверки в этой записи ${article.verifiedAt?.let(::formatKnowledgeDate) ?: "не указана"}.",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = foreground
                )
                KnowledgeCategory.SAFETY -> Text(
                    "Материал не заменяет экстренные службы, медицинскую помощь или профессиональную подготовку.",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = foreground
                )
                else -> Unit
            }
        }
    }
}

private fun KnowledgeSourceStatus.userFacingLabel(): String = label

private fun String.isOpenableKnowledgeSource(): Boolean = runCatching {
    val parsed = Uri.parse(this)
    parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
}.getOrDefault(false)

@Composable
private fun KnowledgeInfoBlock(title: String, body: String, textScalePercent: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(body, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium.scaledKnowledgeText(textScalePercent), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KnowledgeEmptyState(title: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "images/knowledge_hero.jpg",
                contentDescription = "База знаний",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.subtleRadius,
                fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook
            )
            Spacer(Modifier.height(8.dp))
            Text(title, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
internal fun KnowledgeAssetImage(articleId: String, path: String, modifier: Modifier = Modifier) {
    androidx.compose.runtime.key(articleId, path) {
        val context = LocalContext.current.applicationContext
        val gallery by produceState<KnowledgePhotoGallery?>(null, context, articleId, path) {
            value = loadBundledKnowledgeGallery(context, articleId, path)
        }
        val cover = gallery?.photos?.firstOrNull()
        if (cover != null && cover.path == path) {
            KnowledgeReviewedThumbnail(cover.path, modifier)
        } else {
            // Never display an unreviewed or mismatched species photo.
            Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, DikoraTokens.subtleRadius), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = if (gallery == null) "Проверяем иллюстрацию" else "Иллюстрация недоступна",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun KnowledgeReviewedThumbnail(path: String, modifier: Modifier = Modifier) {
    DikoraAssetImage(
        assetPath = path,
        contentDescription = "Иллюстрация к материалу",
        modifier = modifier,
        contentScale = ContentScale.Crop,
        shape = DikoraTokens.subtleRadius,
        fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
        maxEdge = KNOWLEDGE_THUMBNAIL_EDGE
    )
}

private fun categoryIcon(category: KnowledgeCategory): ImageVector = when (category) {
    KnowledgeCategory.FISH -> Icons.Rounded.Water
    KnowledgeCategory.BIRDS -> Icons.Rounded.Explore
    KnowledgeCategory.MAMMALS -> Icons.Rounded.Terrain
    KnowledgeCategory.PLANTS -> Icons.Rounded.Place
    KnowledgeCategory.FUNGI -> Icons.Rounded.Search
    KnowledgeCategory.INSECTS -> Icons.Rounded.Explore
    KnowledgeCategory.ARACHNIDS -> Icons.Rounded.Search
    KnowledgeCategory.AMPHIBIANS -> Icons.Rounded.Search
    KnowledgeCategory.REPTILES -> Icons.Rounded.Search
    KnowledgeCategory.TRACKS -> Icons.Rounded.Search
    KnowledgeCategory.GEAR -> Icons.Rounded.Build
    KnowledgeCategory.GUIDES -> Icons.AutoMirrored.Rounded.MenuBook
    KnowledgeCategory.SEASONAL -> Icons.Rounded.CalendarMonth
    KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS -> Icons.Rounded.Info
}

private fun formatKnowledgeDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))

private suspend fun loadBundledKnowledgeGallery(
    context: android.content.Context, articleId: String, primary: String
): KnowledgePhotoGallery = withContext(Dispatchers.IO) {
    try {
        ru.dikora.app.data.knowledge.BundledKnowledgePhotoCredits.gallery(context, articleId, primary)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        KnowledgePhotoGallery(emptyList())
    }
}

@Composable
private fun KnowledgeGallery(articleId: String, title: String, primary: String) {
    // produceState retains its value across key changes; key the entire reader gallery.
    androidx.compose.runtime.key(articleId, primary) {
        KnowledgeGalleryContent(articleId, title, primary)
    }
}

@Composable
private fun KnowledgeGalleryContent(articleId: String, title: String, primary: String) {
    val context = LocalContext.current.applicationContext
    val gallery by produceState<KnowledgePhotoGallery?>(null, context, articleId, primary) {
        value = withContext(Dispatchers.IO) {
            loadBundledKnowledgeGallery(context, articleId, primary)
        }
    }
    val loaded = gallery
    if (loaded == null) {
        Text("Проверяем сведения об иллюстрации…", style = MaterialTheme.typography.bodySmall)
        return
    }
    val photos = loaded.photos
    if (photos.isEmpty()) {
        Text("Иллюстрация недоступна: не удалось подтвердить сведения об авторстве.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var expanded by rememberSaveable(articleId, primary) { mutableStateOf(false) }
    var selected by rememberSaveable(articleId, primary) { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
    DikoraAssetImage(
        assetPath = primary,
        contentDescription = title,
        modifier = Modifier.fillMaxWidth().height(208.dp).clickable { selected = 0; expanded = true },
        contentScale = ContentScale.Crop,
        shape = RoundedCornerShape(24.dp),
        fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
        maxEdge = KNOWLEDGE_READER_IMAGE_EDGE
    )
    Surface(Modifier.align(Alignment.BottomEnd).padding(8.dp), shape = RoundedCornerShape(8.dp), color = Color(0xB0102119)) {
        Text("1 / ${photos.size}", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
    }
    TextButton(onClick = { selected = 0; expanded = true }) { Text("Фотогалерея · ${photos.size}") }
    if (photos.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        photos.take(4).forEachIndexed { index, photo ->
            KnowledgeReviewedThumbnail(photo.path, Modifier.size(width = 72.dp, height = 60.dp).clickable { selected = index; expanded = true })
        }
    }
    PhotoAttribution(photos.first())
    if (loaded.omittedCount > 0) Text("Часть иллюстраций скрыта: сведения об авторстве не подтверждены.", style = MaterialTheme.typography.bodySmall)
    if (expanded) Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val page = selected.coerceIn(0, photos.lastIndex)
        val current = photos[page]
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { expanded = false }) { Text("Закрыть") }
                }
                androidx.compose.runtime.key(current.path) {
                    var zoom by remember { mutableFloatStateOf(1f) }
                    var translation by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                    var viewport by remember { mutableStateOf(IntSize.Zero) }
                    fun clamped(offset: androidx.compose.ui.geometry.Offset, scale: Float) =
                        androidx.compose.ui.geometry.Offset(
                            boundedKnowledgePhotoPan(offset.x, viewport.width, scale),
                            boundedKnowledgePhotoPan(offset.y, viewport.height, scale)
                        )
                    val transform = rememberTransformableState { change, pan, _ ->
                        zoom = boundedKnowledgePhotoZoom(zoom, change)
                        translation = clamped(translation + pan, zoom)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()
                        .onSizeChanged { size ->
                            viewport = size
                            translation = clamped(translation, zoom)
                        }.transformable(transform)) {
                        DikoraAssetImage(
                            assetPath = current.path, contentDescription = current.description,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = boundedKnowledgePhotoPan(translation.x, viewport.width, zoom)
                                translationY = boundedKnowledgePhotoPan(translation.y, viewport.height, zoom)
                            }, contentScale = ContentScale.Fit,
                            fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook, shape = DikoraTokens.subtleRadius
                        )
                    }
                    TextButton(
                        onClick = { zoom = 1f; translation = androidx.compose.ui.geometry.Offset.Zero },
                        enabled = zoom != 1f,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Сбросить увеличение") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { selected = page - 1 }, enabled = page > 0) { Text("Назад") }
                    Text("${page + 1} из ${photos.size}", modifier = Modifier.padding(vertical = 12.dp))
                    TextButton(onClick = { selected = page + 1 }, enabled = page < photos.lastIndex) { Text("Далее") }
                }
                Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) { PhotoAttribution(current) }
            }
        }
    }
}

@Composable
private fun PhotoAttribution(photo: KnowledgePhoto) {
    val handler = LocalUriHandler.current
    var linkError by remember(photo.path) { mutableStateOf(false) }
    if (photo.author.isBlank()) return
    Text("Фото: ${photo.author} · ${photo.license}", style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(photo.description, style = MaterialTheme.typography.bodySmall)
    Text("Обработка: ${photo.transformations}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for ((label, url) in listOf("Источник" to photo.source, "Лицензия" to photo.licenseUrl)) {
            if (url.isOpenableKnowledgeSource()) {
                TextButton(onClick = { linkError = runCatching { handler.openUri(url) }.isFailure }) { Text(label) }
            }
        }
    }
    if (linkError) Text("Не удалось открыть ссылку.", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun KnowledgeComparisonDialog(entries: List<KnowledgeEntry>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Сравнение видов", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Закрыть") }
                }
                Text("Сравнение помогает изучать признаки. Оно не подтверждает определение, безопасность или съедобность.",
                    style = MaterialTheme.typography.bodySmall)
                Row(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (entry in entries) {
                        val article = entry.article
                        Column(Modifier.width(220.dp).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            article.imageAssetPath?.let { KnowledgeAssetImage(article.id, it, Modifier.fillMaxWidth().height(130.dp)) }
                            Text(article.title, style = MaterialTheme.typography.titleMedium)
                            article.scientificName?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                            Text(article.sourceStatus.label, style = MaterialTheme.typography.labelSmall)
                            Text(article.summary, style = MaterialTheme.typography.bodyMedium)
                            Text("Признаки и описание", style = MaterialTheme.typography.titleSmall)
                            Text(article.body, style = MaterialTheme.typography.bodySmall)
                            Text("Распространение", style = MaterialTheme.typography.titleSmall)
                            Text(article.regionalNotes.ifBlank { "Сведения отсутствуют" }, style = MaterialTheme.typography.bodySmall)
                            Text("Сезонность", style = MaterialTheme.typography.titleSmall)
                            Text(article.seasonalNotes.ifBlank { "Сведения отсутствуют" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
