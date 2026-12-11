package ru.dikora.app.data.gear

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import ru.dikora.app.data.backup.withRestoreWriterResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class GearRepository(
    private val storage: GearStorage,
    private val photoStorage: GearPhotoStorage
) {
    private val mutationMutex = GEAR_MUTATION_MUTEX

    fun load(): GearLoadResult = storage.load()
    fun photoFile(fileName: String) = photoStorage.file(fileName)
    fun photoBytes(): Long = photoStorage.totalBytes()

    suspend fun saveItem(
        draft: GearDraft,
        selectedKitIds: Set<String>,
        newPhotoUri: Uri? = null
    ): Result<GearSaveOutcome> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            var copiedPhoto: String? = null
            var metadataUpdateStarted = false
            try {
                validateDraft(draft)
                val before = successfulSnapshot()
                val oldItem = draft.id?.let { id ->
                    val matches = before.items.filter { it.id == id }
                    require(matches.size == 1) {
                        if (matches.isEmpty()) "Предмет больше не найден." else "У предмета повторяется ID; изменение заблокировано."
                    }
                    matches.single()
                }
                require(draft.expectedUpdatedAt == null || oldItem?.updatedAt == draft.expectedUpdatedAt) {
                    "Предмет изменился после открытия редактора. Открой актуальную запись."
                }
                val existingMembership = before.kits.filter { oldItem != null && oldItem.id in it.itemIds }.mapTo(mutableSetOf()) { it.id }
                require(draft.expectedKitIds == null || draft.expectedKitIds == existingMembership) {
                    "Состав комплектов изменился после открытия редактора."
                }
                require(selectedKitIds.all { kitId -> before.kits.any { it.id == kitId } }) {
                    "Один из выбранных комплектов больше не существует."
                }
                if (newPhotoUri != null) copiedPhoto = photoStorage.copyFrom(newPhotoUri)
                val savedPhoto = copiedPhoto ?: draft.photoFileName
                val item = draft.toItem(oldItem, savedPhoto)

                metadataUpdateStarted = true
                when (val update = storage.update { latest ->
                    require(latest.kits == before.kits) { "Состав комплектов изменился. Обнови каталог и повтори попытку." }
                    val latestItem = oldItem?.let { old ->
                        val matches = latest.items.filter { it.id == old.id }
                        require(matches.size == 1 && matches.single() == old) {
                            "Предмет изменился во время редактирования. Обнови каталог и повтори попытку."
                        }
                    }
                    if (oldItem == null) require(latest.items.none { it.id == item.id }) { "Не удалось назначить уникальный ID предмету." }
                    require(selectedKitIds.all { kitId -> latest.kits.any { it.id == kitId } }) {
                        "Один из выбранных комплектов больше не существует."
                    }
                    val updatedItems = if (latestItem == null) listOf(item) + latest.items
                    else latest.items.map { current -> if (current.id == item.id) item else current }
                    val updatedKits = latest.kits.map { kit ->
                        val selected = kit.id in selectedKitIds
                        val present = item.id in kit.itemIds
                        when {
                            selected && !present -> kit.copy(itemIds = kit.itemIds + item.id)
                            !selected && present -> kit.copy(itemIds = kit.itemIds.filterNot { it == item.id })
                            else -> kit
                        }
                    }
                    latest.copy(items = updatedItems, kits = updatedKits)
                }) {
                    is GearUpdateResult.Updated -> {
                        val oldPhoto = oldItem?.photoFileName
                        val cleanupFailures = if (oldPhoto != null && oldPhoto != savedPhoto &&
                            update.snapshot.items.none { it.photoFileName == oldPhoto }
                        ) {
                            cleanupPhotoIfUnreferenced(oldPhoto)
                        } else 0
                        Result.success(GearSaveOutcome(item, cleanupFailures))
                    }
                    is GearUpdateResult.Rejected -> {
                        metadataUpdateStarted = false
                        copiedPhoto?.let { runCatching { photoStorage.delete(it) } }
                        Result.failure(IllegalStateException(update.message))
                    }
                    is GearUpdateResult.WriteFailed -> {
                        // Commit outcome is uncertain. Keep the new file rather than risk a dangling reference.
                        Result.failure(IllegalStateException(update.message))
                    }
                }
            } catch (cancelled: CancellationException) {
                // Retain any copied image: cancellation may have raced with a durable metadata commit.
                throw cancelled
            } catch (error: Exception) {
                if (!metadataUpdateStarted) copiedPhoto?.let { runCatching { photoStorage.delete(it) } }
                Result.failure(error)
            }
        }
    }

    suspend fun deleteItem(id: String): Result<GearDeleteOutcome> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            captureResult {
                val before = successfulSnapshot()
                val matches = before.items.filter { it.id == id }
                require(matches.size == 1) {
                    if (matches.isEmpty()) "Предмет больше не найден." else "Удаление заблокировано: у предмета повторяется ID."
                }
                val target = matches.single()
                val containingKits = before.kits.filter { id in it.itemIds }.map { it.name }
                when (val update = storage.update { latest ->
                    val latestMatches = latest.items.filter { it.id == id }
                    require(latestMatches.size == 1 && latestMatches.single() == target) {
                        "Предмет изменился. Обнови каталог и повтори попытку."
                    }
                    latest.copy(
                        items = latest.items.filterNot { it.id == id },
                        kits = latest.kits.map { kit -> kit.copy(itemIds = kit.itemIds.filterNot { it == id }) }
                    )
                }) {
                    is GearUpdateResult.Updated -> {
                        val photo = target.photoFileName
                        val failures = if (photo != null && update.snapshot.items.none { it.photoFileName == photo })
                            cleanupPhotoIfUnreferenced(photo) else 0
                        GearDeleteOutcome(containingKits, failures)
                    }
                    is GearUpdateResult.Rejected -> error(update.message)
                    is GearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    suspend fun saveKit(draft: GearKitDraft): Result<GearKit> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            captureResult {
                val cleanName = draft.name.trim()
                require(cleanName.isNotEmpty()) { "Укажи название комплекта." }
                val before = successfulSnapshot()
                val oldKit = draft.id?.let { id ->
                    val matches = before.kits.filter { it.id == id }
                    require(matches.size == 1) { "Комплект больше не найден или его ID неоднозначен." }
                    matches.single()
                }
                require(oldKit == null || !oldKit.isBuiltIn || cleanName == oldKit.name) { "Название встроенного комплекта нельзя менять." }
                require(draft.itemIds.all { memberId -> before.items.any { it.id == memberId } }) {
                    "Комплект содержит отсутствующий предмет."
                }
                val kit = GearKit(
                    id = oldKit?.id ?: UUID.randomUUID().toString(),
                    name = if (oldKit?.isBuiltIn == true) oldKit.name else cleanName,
                    itemIds = draft.itemIds.toList(),
                    isBuiltIn = oldKit?.isBuiltIn ?: false
                )
                when (val update = storage.update { latest ->
                    require(latest.items == before.items) { "Инвентарь изменился. Обнови список и повтори попытку." }
                    if (oldKit == null) require(latest.kits.none { it.id == kit.id }) { "Не удалось назначить уникальный ID комплекту." }
                    else require(latest.kits.singleOrNull { it.id == oldKit.id } == oldKit) {
                        "Комплект изменился. Обнови список и повтори попытку."
                    }
                    require(latest.kits.none { it.id != kit.id && it.name.equals(kit.name, ignoreCase = true) }) {
                        "Комплект с таким названием уже существует."
                    }
                    val kits = if (oldKit == null) listOf(kit) + latest.kits
                    else latest.kits.map { current -> if (current.id == kit.id) kit else current }
                    latest.copy(kits = kits)
                }) {
                    is GearUpdateResult.Updated -> kit
                    is GearUpdateResult.Rejected -> error(update.message)
                    is GearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    suspend fun deleteKit(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            captureResult {
                val before = successfulSnapshot()
                val kit = before.kits.singleOrNull { it.id == id } ?: error("Комплект не найден.")
                require(!kit.isBuiltIn) { "Встроенный комплект нельзя удалить." }
                when (val update = storage.update { latest ->
                    require(latest.kits.singleOrNull { it.id == id } == kit) { "Комплект изменился. Обнови список и повтори попытку." }
                    latest.copy(kits = latest.kits.filterNot { it.id == id })
                }) {
                    is GearUpdateResult.Updated -> Unit
                    is GearUpdateResult.Rejected -> error(update.message)
                    is GearUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    private fun cleanupPhotoIfUnreferenced(name: String): Int {
        val latest = storage.load() as? GearLoadResult.Success ?: return 1
        if (latest.snapshot.items.any { it.photoFileName == name }) return 0
        return if (runCatching { photoStorage.delete(name) }.getOrDefault(false)) 0 else 1
    }

    private fun successfulSnapshot(): GearSnapshot = when (val loaded = storage.load()) {
        is GearLoadResult.Success -> loaded.snapshot
        is GearLoadResult.Failure -> error(loaded.message)
    }

    private fun validateDraft(draft: GearDraft) {
        require(draft.name.isNotBlank()) { "Укажи название предмета." }
        require(draft.category.isAvailableFor(draft.direction)) { "Категория не подходит выбранному направлению." }
        require(draft.quantity > 0) { "Количество должно быть не меньше одного." }
        require(draft.cost == null || (draft.cost.isFinite() && draft.cost >= 0.0)) { "Стоимость должна быть неотрицательным числом." }
        require(draft.purchasedAt == null || draft.purchasedAt > 0L) { "Дата покупки указана неверно." }
        require(draft.photoFileName == null || isSafePhotoName(draft.photoFileName)) { "Имя фото предмета недопустимо." }
    }

    private fun isSafePhotoName(name: String): Boolean =
        name.isNotBlank() && java.io.File(name).name == name && !name.contains('/') && !name.contains('\\')

    private inline fun <T> captureResult(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
}

private val GEAR_MUTATION_MUTEX = Mutex()
