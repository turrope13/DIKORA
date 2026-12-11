package ru.dikora.app.data.map

import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.reader.MapFile
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import kotlin.coroutines.coroutineContext

enum class OfflineMapState {
    CANDIDATE,
    VERIFYING,
    HEADER_VALID,
    RENDERER_OPENED,
    RENDER_VERIFIED,
    OPEN_FAILED
}

data class OfflineMapCoverage(
    val minLatitude: Double,
    val minLongitude: Double,
    val maxLatitude: Double,
    val maxLongitude: Double
) {
    fun contains(latitude: Double, longitude: Double): Boolean =
        latitude in minLatitude..maxLatitude && longitude in minLongitude..maxLongitude
}

/** An app-owned map file. RENDERER_OPENED means the Mapsforge reader parsed its header, not full-file integrity. */
data class OfflineMapCatalogEntry(
    val id: String,
    val displayName: String,
    val byteCount: Long,
    val sha256: String,
    val importedAtEpochMillis: Long,
    val state: OfflineMapState = OfflineMapState.CANDIDATE,
    val stateMessage: String? = null,
    val formatVersion: Int? = null,
    val coverage: OfflineMapCoverage? = null,
    val mapDateEpochMillis: Long? = null,
    val createdBy: String? = null,
    val sourceComment: String? = null,
    val attribution: String? = null
)

data class OfflineMapCatalogSnapshot(
    val entries: List<OfflineMapCatalogEntry>,
    val activeMapId: String?,
    val totalBytes: Long
) {
    val activeMap: OfflineMapCatalogEntry? get() = entries.firstOrNull {
        it.id == activeMapId && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED)
    }
}

sealed interface OfflineMapImportResult {
    data class Imported(val entry: OfflineMapCatalogEntry) : OfflineMapImportResult
    data class Rejected(val reason: String) : OfflineMapImportResult
}

sealed interface OfflineMapVerificationResult {
    data class Opened(val entry: OfflineMapCatalogEntry) : OfflineMapVerificationResult
    data class Failed(val entry: OfflineMapCatalogEntry, val reason: String) : OfflineMapVerificationResult
}

/** SAF-only app-private catalog for candidate Mapsforge `.map` files; listing never scans directories. */
class OfflineMapCatalog(context: Context) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver
    private val root = File(context.applicationContext.filesDir, "offline-map-catalog")
    private val index = File(root, "catalog.properties")
    private val maxImportBytes = 2L * 1024L * 1024L * 1024L

    suspend fun snapshot(): OfflineMapCatalogSnapshot = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val data = readIndex()
            val entries = data.entries.map { entry ->
                val file = ownedFile(entry.id)
                when {
                    !file.isFile -> entry.copy(byteCount = 0L, state = OfflineMapState.OPEN_FAILED, stateMessage = "Локальный файл карты отсутствует.")
                    file.length() != entry.byteCount -> entry.copy(byteCount = file.length(), state = OfflineMapState.OPEN_FAILED, stateMessage = "Размер файла изменился. Проверьте карту.")
                    else -> entry
                }
            }.sortedByDescending(OfflineMapCatalogEntry::importedAtEpochMillis)
            val active = data.activeMapId?.takeIf { id ->
                entries.any { it.id == id && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED) }
            }
            OfflineMapCatalogSnapshot(entries, active, entries.sumOf(OfflineMapCatalogEntry::byteCount))
        }
    }

    suspend fun fileFor(id: String): File? = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val data = readIndex()
            data.entries.firstOrNull { it.id == id && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED) }
                ?.let { entry -> ownedFile(id).takeIf { it.isFile && it.length() == entry.byteCount } }
        }
    }

    suspend fun verify(id: String): OfflineMapVerificationResult = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext OfflineMapVerificationResult.Failed(OfflineMapCatalogEntry(id, "Карта", 0, "", 0), "Операция временно заблокирована.")
        var admitted = false
        try {
            val entry = synchronized(indexLock) {
                val current = readIndex()
                val found = current.entries.firstOrNull { it.id == id }
                    ?: return@withContext OfflineMapVerificationResult.Failed(
                        OfflineMapCatalogEntry(id, "Карта", 0, "", 0), "Файл больше не найден в каталоге."
                    )
                if (!verifyingIds.add(id)) {
                    return@withContext OfflineMapVerificationResult.Failed(found, "Проверка этой карты уже выполняется.")
                }
                admitted = true
                val verifying = found.copy(state = OfflineMapState.VERIFYING, stateMessage = "Проверяем заголовок Mapsforge…")
                writeIndex(current.copy(entries = current.entries.map { if (it.id == id) verifying else it }))
                verifying
            }
            try {
                val file = ownedFile(id)
                require(file.isFile) { "Файл карты отсутствует в локальном хранилище." }
                require(file.length() == entry.byteCount) { "Размер файла карты изменился после импорта." }
                require(isMapsforgeHeader(file)) {
                    "Файл не содержит сигнатуру Mapsforge binary OSM. Возможно, файл повреждён или не является картой Mapsforge."
                }
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(count > 0) { "Чтение карты остановилось." }
                        digest.update(buffer, 0, count)
                    }
                }
                require(digest.digest().toHex() == entry.sha256) { "Контрольная сумма SHA-256 изменилась после импорта." }
                val mapFile = MapFile(file)
                val metadata = try {
                    val info = mapFile.mapFileInfo
                    require(info.fileSize > 0L) { "Заголовок Mapsforge сообщает нулевой или некорректный размер карты." }
                    require(file.length() >= info.fileSize) {
                        "Файл повреждён или обрезан: размер на диске (${file.length()} Б) меньше размера в заголовке (${info.fileSize} Б)."
                    }
                    require(info.fileVersion in 3..5) {
                        "Версия формата Mapsforge v${info.fileVersion} не поддерживается (поддерживаются v3..v5)."
                    }
                    val box = info.boundingBox
                    require(
                        box != null &&
                        box.minLatitude in -90.0..90.0 &&
                        box.maxLatitude in -90.0..90.0 &&
                        box.minLongitude in -180.0..180.0 &&
                        box.maxLongitude in -180.0..180.0 &&
                        box.minLatitude <= box.maxLatitude &&
                        box.minLongitude <= box.maxLongitude
                    ) {
                        "Заголовок Mapsforge содержит некорректные географические границы покрытия."
                    }

                    // Render verification: read actual tile data block from the map file
                    val start = info.startPosition ?: box.centerPoint
                    val zoom = (info.startZoomLevel?.toInt() ?: ((info.zoomLevelMin + info.zoomLevelMax) / 2)).coerceIn(0, 22).toByte()
                    val tileX = MercatorProjection.longitudeToTileX(start.longitude, zoom)
                    val tileY = MercatorProjection.latitudeToTileY(start.latitude, zoom)
                    val testTile = Tile(tileX, tileY, zoom, 256)
                    val testRead = runCatching { mapFile.readMapData(testTile) }.getOrNull()

                    val verifiedState = if (testRead != null) OfflineMapState.RENDER_VERIFIED else OfflineMapState.RENDERER_OPENED
                    val stateMsg = if (testRead != null) {
                        "Mapsforge v${info.fileVersion}: прочитан заголовок и доступен тестовый блок карты."
                    } else {
                        "Mapsforge v${info.fileVersion}: заголовок прочитан, но тестовые блоки данных не вернули геометрию."
                    }

                    entry.copy(
                        state = verifiedState,
                        stateMessage = stateMsg,
                        formatVersion = info.fileVersion,
                        coverage = OfflineMapCoverage(
                            box.minLatitude,
                            box.minLongitude,
                            box.maxLatitude,
                            box.maxLongitude
                        ),
                        mapDateEpochMillis = info.mapDate,
                        createdBy = info.createdBy,
                        sourceComment = info.comment
                    )
                } finally {
                    mapFile.close()
                }
                synchronized(indexLock) {
                    val latest = readIndex()
                    val updatedEntries = latest.entries.map { if (it.id == id) metadata else it }
                    writeIndex(latest.copy(entries = updatedEntries))
                }
                OfflineMapVerificationResult.Opened(metadata)
            } catch (cancelled: CancellationException) {
                synchronized(indexLock) {
                    val latest = readIndex()
                    writeIndex(latest.copy(entries = latest.entries.map {
                        if (it.id == id) entry.copy(state = OfflineMapState.CANDIDATE, stateMessage = "Проверка отменена.") else it
                    }, activeMapId = latest.activeMapId.takeUnless { it == id }))
                }
                throw cancelled
            } catch (failure: Exception) {
                val failed = entry.copy(
                    state = OfflineMapState.OPEN_FAILED,
                    stateMessage = failure.message ?: "Mapsforge не смог открыть карту."
                )
                synchronized(indexLock) {
                    val latest = readIndex()
                    val active = latest.activeMapId.takeUnless { it == id }
                    writeIndex(latest.copy(
                        entries = latest.entries.map { if (it.id == id) failed else it },
                        activeMapId = active
                    ))
                }
                OfflineMapVerificationResult.Failed(failed, failed.stateMessage ?: "Карта не открыта.")
            }
        } finally {
            if (admitted) synchronized(indexLock) { verifyingIds.remove(id) }
            restoreLease.close()
        }
    }

    suspend fun activate(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    val data = readIndex()
                    val selected = data.entries.firstOrNull { it.id == id }
                        ?: error("Карта больше не найдена в каталоге.")
                    check(selected.state == OfflineMapState.RENDERER_OPENED || selected.state == OfflineMapState.RENDER_VERIFIED) {
                        "Сначала проверьте карту движком Mapsforge."
                    }
                    val file = ownedFile(id)
                    check(file.isFile && file.length() == selected.byteCount) { "Файл карты отсутствует или изменился. Проверьте карту." }
                    writeIndex(data.copy(activeMapId = id))
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun deactivate(): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    val data = readIndex()
                    writeIndex(data.copy(activeMapId = null))
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun remove(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    require(runCatching { UUID.fromString(id) }.isSuccess) { "Некорректный идентификатор каталога." }
                    val data = readIndex()
                    require(data.entries.any { it.id == id }) { "Карта больше не найдена в локальном каталоге." }
                    check(id !in verifyingIds) { "Дождитесь завершения проверки карты." }
                    val file = ownedFile(id)
                    require(!file.exists() || (file.isFile && file.delete())) { "Не удалось удалить файл из каталога карт." }
                    writeIndex(data.copy(entries = data.entries.filterNot { it.id == id }, activeMapId = data.activeMapId.takeUnless { it == id }))
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun import(uri: Uri): OfflineMapImportResult = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext OfflineMapImportResult.Rejected("Операция временно заблокирована.")
        try {
            val displayName = queryDisplayName(uri)
                ?: return@withContext OfflineMapImportResult.Rejected("Не удалось прочитать имя выбранного файла.")
            if (!displayName.endsWith(".map", ignoreCase = true)) {
                return@withContext OfflineMapImportResult.Rejected("Выберите файл .map. MBTiles и PMTiles не подходят для движка Mapsforge.")
            }
            val declaredSize = querySize(uri)
            if (declaredSize != null && declaredSize > maxImportBytes) {
                return@withContext OfflineMapImportResult.Rejected("Файл больше допустимого лимита 2 ГиБ.")
            }
            if (java.nio.file.Files.isSymbolicLink(root.toPath())) {
                return@withContext OfflineMapImportResult.Rejected("Недопустимый каталог карт.")
            }
            if (!root.isDirectory && !root.mkdirs() && !root.isDirectory) {
                return@withContext OfflineMapImportResult.Rejected("Не удалось создать локальный каталог карт.")
            }
            val availableBeforeCopy = root.usableSpace
            if (declaredSize != null && declaredSize > availableBeforeCopy) {
                return@withContext OfflineMapImportResult.Rejected("Недостаточно свободного места для импорта.")
            }
            val temp = File(root, ".import-${UUID.randomUUID()}.tmp")
            try {
                val input = resolver.openInputStream(uri)
                    ?: return@withContext OfflineMapImportResult.Rejected("Файл больше недоступен через SAF.")
                var copied = 0L
                val digest = MessageDigest.getInstance("SHA-256")
                try {
                    input.use { source ->
                        FileOutputStream(temp).use { target ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                coroutineContext.ensureActive()
                                val count = source.read(buffer)
                                if (count < 0) break
                                if (count == 0) throw ImportRejected("Чтение карты остановилось.")
                                coroutineContext.ensureActive()
                                copied += count
                                if (copied > maxImportBytes) throw ImportRejected("Файл больше допустимого лимита 2 ГиБ.")
                                if (copied > availableBeforeCopy) throw ImportRejected("Недостаточно свободного места для импорта.")
                                digest.update(buffer, 0, count)
                                target.write(buffer, 0, count)
                            }
                            target.fd.sync()
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (rejected: ImportRejected) {
                    throw rejected
                } catch (failure: Exception) {
                    return@withContext OfflineMapImportResult.Rejected(failure.message ?: "Не удалось скопировать выбранный файл.")
                }
                if (copied == 0L) return@withContext OfflineMapImportResult.Rejected("Выбранный файл пуст.")
                if (declaredSize != null && declaredSize != copied) {
                    return@withContext OfflineMapImportResult.Rejected("Размер источника изменился или файл был прочитан не полностью.")
                }
                coroutineContext.ensureActive()
                val id = UUID.randomUUID().toString()
                val file = ownedFile(id)
                val entry = OfflineMapCatalogEntry(id, displayName, copied, digest.digest().toHex(), System.currentTimeMillis())
                synchronized(indexLock) {
                    val latest = readIndex()
                    promoteAtomically(temp, file)
                    try {
                        writeIndex(latest.copy(entries = latest.entries + entry))
                    } catch (failure: Exception) {
                        file.delete()
                        throw failure
                    }
                }
                OfflineMapImportResult.Imported(entry)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (rejected: ImportRejected) {
                OfflineMapImportResult.Rejected(rejected.message ?: "Импорт отклонён.")
            } catch (failure: Exception) {
                OfflineMapImportResult.Rejected(failure.message ?: "Не удалось импортировать файл.")
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            restoreLease.close()
        }
    }

    private fun queryDisplayName(uri: Uri): String? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.getString(0)?.takeIf(String::isNotBlank)
    }

    private fun querySize(uri: Uri): Long? = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst() || cursor.isNull(0)) null else cursor.getLong(0).takeIf { it >= 0L }
    }

    private fun ownedFile(id: String): File {
        require(runCatching { UUID.fromString(id).toString() }.getOrNull() == id) { "Некорректный идентификатор каталога." }
        val file = File(root, "$id.map")
        check(!java.nio.file.Files.isSymbolicLink(root.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(file.toPath())) { "Недопустимый путь файла карты." }
        return file
    }

    private data class CatalogIndex(
        val entries: List<OfflineMapCatalogEntry> = emptyList(),
        val activeMapId: String? = null
    )

    private fun readIndex(): CatalogIndex {
        check(!java.nio.file.Files.isSymbolicLink(root.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(index.toPath())) { "Недопустимый путь каталога карт." }
        if (!index.exists()) return CatalogIndex()
        check(index.isFile) { "Индекс каталога карт недоступен." }
        val properties = Properties().apply { index.inputStream().use { load(it) } }
        val count = properties.getProperty("count")?.toIntOrNull()?.takeIf { it in 0..100_000 }
            ?: error("Некорректное количество записей каталога карт.")
        val ids = hashSetOf<String>()
        val entries = (0 until count).map { ordinal ->
            val prefix = "entry.$ordinal."
            fun invalid(): Nothing = error("Повреждена запись каталога карт №${ordinal + 1}.")
            val id = properties.getProperty(prefix + "id") ?: invalid()
            if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id || !ids.add(id)) invalid()
            val name = properties.getProperty(prefix + "name")?.takeIf(String::isNotBlank) ?: invalid()
            val size = properties.getProperty(prefix + "bytes")?.toLongOrNull()?.takeIf { it in 1..maxImportBytes } ?: invalid()
            val hash = properties.getProperty(prefix + "sha256")?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: invalid()
            val imported = properties.getProperty(prefix + "imported")?.toLongOrNull()?.takeIf { it > 0L } ?: invalid()
            val state = properties.getProperty(prefix + "state")?.let {
                runCatching { OfflineMapState.valueOf(it) }.getOrNull() ?: invalid()
            } ?: OfflineMapState.CANDIDATE
            val rawCoverage = listOf("minLat", "minLon", "maxLat", "maxLon").map { properties.getProperty(prefix + it) }
            val coverage = if (rawCoverage.all { it == null }) null else {
                val values = rawCoverage.map { it?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: invalid() }
                if (values[0] !in -90.0..90.0 || values[2] !in -90.0..90.0 ||
                    values[1] !in -180.0..180.0 || values[3] !in -180.0..180.0 ||
                    values[0] > values[2] || values[1] > values[3]) invalid()
                OfflineMapCoverage(values[0], values[1], values[2], values[3])
            }
            val formatVersion = properties.getProperty(prefix + "formatVersion")?.let {
                it.toIntOrNull()?.takeIf { version -> version in 3..5 } ?: invalid()
            }
            val mapDate = properties.getProperty(prefix + "mapDate")?.let { it.toLongOrNull() ?: invalid() }
            OfflineMapCatalogEntry(
                id = id,
                displayName = name,
                byteCount = size,
                sha256 = hash,
                importedAtEpochMillis = imported,
                state = state,
                stateMessage = properties.getProperty(prefix + "message"),
                formatVersion = formatVersion,
                coverage = coverage,
                mapDateEpochMillis = mapDate,
                createdBy = properties.getProperty(prefix + "createdBy"),
                sourceComment = properties.getProperty(prefix + "sourceComment"),
                attribution = properties.getProperty(prefix + "attribution")
            )
        }
        // A truncated count must not hide existing rows before the next write.
        check(properties.stringPropertyNames().filter { it.startsWith("entry.") }.all { key ->
            val ordinal = key.removePrefix("entry.").substringBefore('.').toIntOrNull()
            ordinal != null && ordinal in 0 until count
        }) { "Индекс содержит записи вне указанного количества." }
        val active = properties.getProperty("activeMapId")
        check(active == null || active in ids) { "Активная карта отсутствует в индексе." }
        return CatalogIndex(entries, active)
    }

    private fun writeIndex(data: CatalogIndex) {
        val properties = Properties()
        properties.setProperty("count", data.entries.size.toString())
        data.activeMapId?.let { properties.setProperty("activeMapId", it) }
        data.entries.forEachIndexed { ordinal, entry ->
            val prefix = "entry.$ordinal."
            properties.setProperty(prefix + "id", entry.id)
            properties.setProperty(prefix + "name", entry.displayName)
            properties.setProperty(prefix + "bytes", entry.byteCount.toString())
            properties.setProperty(prefix + "sha256", entry.sha256)
            properties.setProperty(prefix + "imported", entry.importedAtEpochMillis.toString())
            properties.setProperty(prefix + "state", entry.state.name)
            entry.stateMessage?.let { properties.setProperty(prefix + "message", it) }
            entry.formatVersion?.let { properties.setProperty(prefix + "formatVersion", it.toString()) }
            entry.coverage?.let { coverage ->
                properties.setProperty(prefix + "minLat", coverage.minLatitude.toString())
                properties.setProperty(prefix + "minLon", coverage.minLongitude.toString())
                properties.setProperty(prefix + "maxLat", coverage.maxLatitude.toString())
                properties.setProperty(prefix + "maxLon", coverage.maxLongitude.toString())
            }
            entry.mapDateEpochMillis?.let { properties.setProperty(prefix + "mapDate", it.toString()) }
            entry.createdBy?.let { properties.setProperty(prefix + "createdBy", it) }
            entry.sourceComment?.let { properties.setProperty(prefix + "sourceComment", it) }
            entry.attribution?.let { properties.setProperty(prefix + "attribution", it) }
        }
        val tempIndex = File(root, ".catalog-${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(tempIndex).use { output ->
                properties.store(output, "Dikora offline map catalog; format is confirmed only by Mapsforge reader open")
                output.fd.sync()
            }
            promoteAtomically(tempIndex, index)
        } finally {
            if (tempIndex.exists()) tempIndex.delete()
        }
    }

    private fun promoteAtomically(source: File, destination: File) {
        try {
            java.nio.file.Files.move(
                source.toPath(), destination.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            throw IllegalStateException("Не удалось атомарно завершить локальную запись файла.", failure)
        }
    }

    private class ImportRejected(message: String) : Exception(message)
    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    companion object {
        private val indexLock = Any()
        // Shared across catalog instances; all access is under indexLock.
        private val verifyingIds = hashSetOf<String>()

        const val MAPSFORGE_MAGIC_STRING = "mapsforge binary OSM"

        /** Validates whether the given file starts with the Mapsforge binary map signature. */
        fun isMapsforgeHeader(file: File): Boolean {
            if (!file.isFile || file.length() < 24) return false
            return try {
                RandomAccessFile(file, "r").use { raf ->
                    val buffer = ByteArray(20)
                    val read = raf.read(buffer)
                    if (read < 20) false
                    else String(buffer, 0, 20, Charsets.US_ASCII) == MAPSFORGE_MAGIC_STRING
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
