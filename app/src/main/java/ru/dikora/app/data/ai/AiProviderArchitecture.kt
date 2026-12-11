package ru.dikora.app.data.ai

import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Supported types of AI inference providers in DIKORA 10.0.
 */
enum class AiProviderType(val label: String, val badge: String) {
    DETERMINISTIC_CORE("Локальный эксперт (Core 3.0)", "🧠 Локально"),
    LOCAL_NEURAL_LLM("Локальная нейросеть (Qwen2.5)", "⚡ On-Device AI"),
    CLOUD_LLM("Облачный AI (BYOK)", "☁️ Облако")
}

/**
 * Operating mode selected by the user.
 */
enum class AiProviderMode(val label: String) {
    AUTO("Автоматический (Локально + Облако при согласии)"),
    ONLY_LOCAL("Только локальный AI (100% офлайн)"),
    ONLY_CLOUD("Только облачные модели (BYOK)"),
    DISABLED("AI отключён")
}

/**
 * Status of the AI provider subsystem.
 */
sealed interface AiProviderStatus {
    object Ready : AiProviderStatus
    object Initializing : AiProviderStatus
    data class DownloadingModel(val progressPercent: Int, val bytesDownloaded: Long, val totalBytes: Long) : AiProviderStatus
    data class NetworkError(val message: String) : AiProviderStatus
    data class RateLimited(val retryAfterSeconds: Int) : AiProviderStatus
    object ConsentRequired : AiProviderStatus
    object Disabled : AiProviderStatus
}

/**
 * Capabilities of a given AI provider.
 */
data class AiProviderCapabilities(
    val supportsStreaming: Boolean,
    val isOfflineCapable: Boolean,
    val maxContextTokens: Int,
    val requiresNetwork: Boolean
)

/**
 * Streaming handle with token delivery and cancellation support.
 */
class AiResponseStream(private val onToken: (suspend (String) -> Unit)? = null) {
    private val _tokens = MutableSharedFlow<String>(replay = 50)
    val tokens: Flow<String> = _tokens.asSharedFlow()

    @Volatile
    private var activeJob: Job? = null
    @Volatile
    var isCancelled: Boolean = false
        private set
    var onCancelListener: (() -> Unit)? = null

    internal fun attachJob(job: Job) {
        activeJob = job
        if (isCancelled) job.cancel()
    }

    suspend fun emitToken(token: String) {
        currentCoroutineContext().ensureActive()
        if (isCancelled) throw CancellationException("Генерация остановлена.")
        onToken?.invoke(token)
        _tokens.emit(token)
    }

    fun cancel() {
        isCancelled = true
        try {
            onCancelListener?.invoke()
        } finally {
            activeJob?.cancel()
        }
    }
}

/**
 * Strict Privacy Gate: protects personal user data from accidental cloud exposure.
 */
object AiPrivacyGate {

    /**
     * Sanitizes the explicit prompt on a best-effort basis and excludes local context.
     * Enforces explicit consent check before cloud transmission.
     */
    fun sanitizeForCloud(
        prompt: String,
        knowledgeContext: String,
        isCloudConsentGranted: Boolean
    ): Result<Pair<String, String>> {
        if (!isCloudConsentGranted) {
            return Result.failure(
                IllegalStateException("Передача данных в облако отклонена: согласие пользователя не получено в настройках приватности.")
            )
        }

        // Free-form local context cannot be reliably anonymized by keyword filtering.
        val safePrompt = sanitizeAiText(prompt, 1_000).trim()
        val contextWithoutPersonalData = ""

        if (safePrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Запрос пуст после санитизации."))
        }

        return Result.success(safePrompt to contextWithoutPersonalData)
    }
}

/**
 * Metadata for downloadable on-device neural models.
 */
data class AiModelMetadata(
    val id: String,
    val name: String,
    val architecture: String,
    val quantizedFormat: String,
    val downloadSizeBytes: Long,
    val requiredRamBytes: Long,
    val sha256Checksum: String,
    val downloadUrl: String,
    val license: String,
    val commercialUsePermitted: Boolean,
    val description: String
)

/**
 * Registry of supported offline models verified for DIKORA.
 */
object AiModelRegistry {
    val QWEN_2_5_0_5B = AiModelMetadata(
        id = "qwen2.5-0.5b-instruct-q4",
        name = "Qwen2.5-0.5B-Instruct (INT4)",
        architecture = "Qwen2ForCausalLM",
        quantizedFormat = "GGUF Q4_K_M",
        downloadSizeBytes = 491_400_032L, // 491,400,032 bytes (~468.6 MiB / ~491.4 MB, verified from official LFS pointer)
        requiredRamBytes = 850_000_000L,   // ~850 MB active RAM (Weights + KV-Cache)
        sha256Checksum = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf",
        license = "Apache-2.0",
        commercialUsePermitted = true,
        description = "Компактная быстрая модель для устройств с 3–4 ГБ RAM. Поддерживает русский язык; скорость зависит от устройства."
    )

    val QWEN_2_5_1_5B = AiModelMetadata(
        id = "qwen2.5-1.5b-instruct-q4",
        name = "Qwen2.5-1.5B-Instruct (INT4)",
        architecture = "Qwen2ForCausalLM",
        quantizedFormat = "GGUF Q4_K_M",
        downloadSizeBytes = 1_117_320_736L, // ~1065.6 MiB, from the official LFS pointer
        requiredRamBytes = 1_650_000_000L, // ~1.65 GB active RAM
        sha256Checksum = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf",
        license = "Apache-2.0",
        commercialUsePermitted = true,
        description = "Продвинутая модель с глубоким пониманием сложных outdoor-инструкций. Рекомендуется для устройств от 6 ГБ RAM."
    )

    val ALL_MODELS = listOf(QWEN_2_5_0_5B, QWEN_2_5_1_5B)
}

data class DeviceMemoryStatus(
    val totalBytes: Long,
    val availableBytes: Long,
    val isLowMemory: Boolean,
    val thresholdBytes: Long
)

/**
 * Lifecycle states of an on-device AI model.
 */
sealed interface AiModelState {
    object NotInstalled : AiModelState
    data class Importing(val progressPercent: Int, val bytesCopied: Long, val totalBytes: Long) : AiModelState
    object Verifying : AiModelState
    object Ready : AiModelState
    object Loading : AiModelState
    object Loaded : AiModelState
    data class Error(val message: String) : AiModelState
    data class InsufficientStorage(val requiredBytes: Long, val availableBytes: Long) : AiModelState
    data class UnsupportedDevice(val reason: String) : AiModelState
}

class ModelNotInstalledException(message: String) : IllegalStateException(message)
class ModelCorruptedException(message: String) : IllegalStateException(message)
class UnsupportedAbiException(message: String) : IllegalStateException(message)
class InsufficientMemoryException(message: String) : IllegalStateException(message)
class NativeRuntimeMissingException(message: String) : IllegalStateException(message)

/**
 * Model Manager: manages model lifecycle on disk, integrity checks, and deletion.
 */
class AiModelManager(private val context: Context) {

    private val importMutex = Mutex()

    private val modelsDir: File
        get() = File(context.filesDir, "ai_models").apply {
            if (!exists()) LocalRestoreWriteBarrier.instance.tryWriter()?.use { mkdirs() }
        }

    // Preserve partial downloads across manager recreation for HTTP Range resume.

    fun cleanupLeftoverPartFiles() {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return
        try {
            try {
                modelsDir.listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
            } catch (_: Exception) {}
        } finally {
            restoreLease.close()
        }
    }

    fun getModelFile(metadata: AiModelMetadata): File {
        return File(modelsDir, "${metadata.id}.gguf")
    }

    fun verifyGgufHeader(file: File): Boolean {
        if (modelFileStamp(file) == null || file.length() < 4) return false
        return try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                val read = fis.read(header)
                read == 4 &&
                    header[0] == 0x47.toByte() && // 'G'
                    header[1] == 0x47.toByte() && // 'G'
                    header[2] == 0x55.toByte() && // 'U'
                    header[3] == 0x46.toByte()    // 'F'
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isModelInstalled(metadata: AiModelMetadata): Boolean {
        val file = getModelFile(metadata)
        return file.exists() && file.length() == metadata.downloadSizeBytes && verifyGgufHeader(file)
    }

    fun verifyIntegrity(metadata: AiModelMetadata): Boolean {
        val file = getModelFile(metadata)
        if (!isModelInstalled(metadata)) return false
        return try {
            val before = modelFileStamp(file) ?: return false
            val verified = file.inputStream().use {
                verifyModelContent(it, metadata.downloadSizeBytes, metadata.sha256Checksum)
            }
            verified && modelFileStamp(file) == before
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Fast launch integrity verification using cached file metadata (mtime + size + GGUF header).
     * Avoids re-hashing the full model on every query. Metadata caching is not a fresh cryptographic verification.
     */
    fun verifyIntegrityQuick(metadata: AiModelMetadata, forceFresh: Boolean = false): Boolean {
        val file = getModelFile(metadata)
        if (!metadata.sha256Checksum.matches(Regex("[0-9a-fA-F]{64}")) || !isModelInstalled(metadata)) return false
        val before = modelFileStamp(file) ?: return false
        val prefs = context.getSharedPreferences("dikora_ai_model_meta", Context.MODE_PRIVATE)
        val cachedHash = prefs.getString("verified_sha256_${metadata.id}", null)
        val cachedTimestamp = prefs.getLong("verified_timestamp_${metadata.id}", 0L)
        val cachedLength = prefs.getLong("verified_length_${metadata.id}", 0L)

        if (!forceFresh && cachedHash != null && cachedTimestamp == before.modifiedMillis && cachedLength == before.size &&
            cachedHash.equals(metadata.sha256Checksum, ignoreCase = true)) {
            return modelFileStamp(file) == before
        }

        val isVerified = verifyIntegrity(metadata) && modelFileStamp(file) == before
        if (isVerified) {
            LocalRestoreWriteBarrier.instance.tryWriter()?.use {
                prefs.edit()
                    .putString("verified_sha256_${metadata.id}", metadata.sha256Checksum)
                    .putLong("verified_timestamp_${metadata.id}", before.modifiedMillis)
                    .putLong("verified_length_${metadata.id}", before.size)
                    .commit()
            }
        }
        return isVerified
    }

    fun deleteModel(metadata: AiModelMetadata): Boolean {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return false
        try {
            val file = getModelFile(metadata)
            return if (file.exists()) file.delete() else true
        } finally {
            restoreLease.close()
        }
    }

    fun deleteModelConfirmed(metadata: AiModelMetadata, confirmed: Boolean): Boolean {
        if (!confirmed) return false
        return deleteModel(metadata)
    }

    fun checkAvailableStorageBytes(): Long {
        return modelsDir.usableSpace
    }

    fun getModelState(metadata: AiModelMetadata): AiModelState {
        if (!isAbiSupported()) {
            val abi = Build.SUPPORTED_ABIS?.firstOrNull() ?: "unknown"
            return AiModelState.UnsupportedDevice("Архитектура $abi не поддерживается. Требуется 64-битный процессор arm64-v8a.")
        }
        val file = getModelFile(metadata)
        if (!file.exists() || file.length() == 0L) {
            val storage = checkAvailableStorageBytes()
            if (storage < metadata.downloadSizeBytes + 50_000_000L) {
                return AiModelState.InsufficientStorage(metadata.downloadSizeBytes, storage)
            }
            return AiModelState.NotInstalled
        }
        if (!verifyGgufHeader(file) || file.length() != metadata.downloadSizeBytes) {
            return AiModelState.Error("Файл модели повреждён или имеет некорректный формат GGUF.")
        }
        return AiModelState.Ready
    }

    fun getDeviceMemoryInfo(): DeviceMemoryStatus {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0L) {
                return DeviceMemoryStatus(
                    totalBytes = memInfo.totalMem,
                    availableBytes = memInfo.availMem,
                    isLowMemory = memInfo.lowMemory,
                    thresholdBytes = memInfo.threshold
                )
            }
        }
        val runtime = Runtime.getRuntime()
        return DeviceMemoryStatus(
            totalBytes = runtime.maxMemory(),
            availableBytes = runtime.freeMemory(),
            isLowMemory = false,
            thresholdBytes = 64 * 1024 * 1024L
        )
    }

    fun isAbiSupported(): Boolean {
        val abis = Build.SUPPORTED_ABIS ?: emptyArray()
        if (abis.any { it.equals("arm64-v8a", ignoreCase = true) || it.equals("x86_64", ignoreCase = true) }) {
            return true
        }
        val arch = System.getProperty("os.arch")?.lowercase() ?: ""
        return arch.contains("aarch64") || arch.contains("arm64") || arch.contains("x86_64") || arch.contains("amd64")
    }

    fun checkDeviceRamSufficient(metadata: AiModelMetadata): Boolean {
        val mem = getDeviceMemoryInfo()
        if (mem.isLowMemory) return false
        // Realistic RAM requirement: model weights + active KV-cache + Android system reserve
        val minRequiredAvailable = (metadata.requiredRamBytes * 0.75).toLong().coerceAtLeast(650_000_000L)
        val minTotalRam = metadata.requiredRamBytes + 1_200_000_000L
        return mem.totalBytes >= minTotalRam && mem.availableBytes >= minRequiredAvailable
    }

    /**
     * Imports a GGUF model file safely via Android Storage Access Framework (SAF).
     * Eliminates the need for manual file manager navigation or Android/data access.
     */
    suspend fun importModelFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        metadata: AiModelMetadata
    ): Result<File> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            importMutex.withLock {
                if (!isAbiSupported()) {
                    return@withContext Result.failure(UnsupportedAbiException("Устройство с ABI ${Build.SUPPORTED_ABIS?.firstOrNull()} не поддерживается."))
                }

                val storageAvailable = checkAvailableStorageBytes()
                if (storageAvailable < metadata.downloadSizeBytes + 50_000_000L) {
                    return@withContext Result.failure(InsufficientMemoryException("Недостаточно свободного места на накопителе (${storageAvailable / (1024 * 1024)} МБ доступно, требуется ${metadata.downloadSizeBytes / (1024 * 1024)} МБ)."))
                }

                val targetFile = getModelFile(metadata)
                val tempFile = try {
                    File.createTempFile("import-", ".tmp", targetFile.parentFile)
                } catch (e: java.io.IOException) {
                    return@withContext Result.failure(e)
                }
                try {
                    val digest = MessageDigest.getInstance("SHA-256")
                    contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output ->
                            val buffer = ByteArray(65536)
                            var read: Int
                            var copied = 0L
                            while (input.read(buffer).also { read = it } != -1) {
                                currentCoroutineContext().ensureActive()
                                if (read == 0) throw java.io.IOException("Чтение модели остановилось.")
                                copied += read
                                if (copied > metadata.downloadSizeBytes) throw ModelCorruptedException("Размер импортируемого файла превышает ожидаемый.")
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                            }
                            output.fd.sync()
                        }
                    } ?: return@withContext Result.failure(IllegalStateException("Не удалось открыть выбранный файл через системный диалог SAF."))

                    if (tempFile.length() != metadata.downloadSizeBytes) {
                        val actualSize = tempFile.length()
                        tempFile.delete()
                        return@withContext Result.failure(ModelCorruptedException("Размер выбранного файла ($actualSize байт) не совпадает с требуемым (${metadata.downloadSizeBytes} байт)."))
                    }

                    if (!verifyGgufHeader(tempFile)) {
                        tempFile.delete()
                        return@withContext Result.failure(ModelCorruptedException("Файл не является валидным контейнером GGUF (неверная сигнатура заголовка)."))
                    }

                    val hash = digest.digest().joinToString("") { "%02x".format(it) }

                    if (!hash.equals(metadata.sha256Checksum, ignoreCase = true)) {
                        tempFile.delete()
                        return@withContext Result.failure(ModelCorruptedException("Контрольная сумма SHA-256 не совпадает (вычислен: $hash, ожидался: ${metadata.sha256Checksum}). Файл повреждён."))
                    }

                    currentCoroutineContext().ensureActive()
                    val renamed = tempFile.renameTo(targetFile)
                    if (!renamed) {
                        tempFile.delete()
                        return@withContext Result.failure(IllegalStateException("Не удалось сохранить файл модели после импорта."))
                    }

                    if (!verifyIntegrityQuick(metadata, forceFresh = true))
                        return@withContext Result.failure(ModelCorruptedException("Не удалось подтвердить установленный файл модели."))
                    Result.success(targetFile)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    tempFile.delete()
                }
            }
        } finally {
            restoreLease.close()
        }
    }
}

/**
 * Download Manager: handles explicit user downloads with Wi-Fi guard, integrity checks,
 * download resumption via HTTP Range, speed measurement, and protection against concurrent downloads.
 */
class AiModelDownloadManager(
    private val modelManager: AiModelManager
) {
    sealed interface DownloadState {
        object Idle : DownloadState
        data class InProgress(
            val percent: Int,
            val bytesDownloaded: Long,
            val totalBytes: Long,
            val speedBytesPerSec: Long = 0L,
            val etaSeconds: Long = 0L
        ) : DownloadState
        object Verifying : DownloadState
        object Completed : DownloadState
        data class Error(val message: String) : DownloadState
    }

    @Volatile
    var state: DownloadState = DownloadState.Idle
        private set

    @Volatile
    private var isCancelled: Boolean = false

    private val isCurrentlyDownloading = java.util.concurrent.atomic.AtomicBoolean(false)

    fun cancelDownload() {
        isCancelled = true
        state = DownloadState.Idle
    }

    fun deleteModel(metadata: AiModelMetadata): Boolean {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return false
        try {
            if (!isCurrentlyDownloading.compareAndSet(false, true)) {
                cancelDownload()
                return false
            }
            try {
                val targetFile = modelManager.getModelFile(metadata)
                val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
                if (tempFile.exists() && !tempFile.delete()) return false
                val deleted = modelManager.deleteModelConfirmed(metadata, true)
                state = DownloadState.Idle
                return deleted
            } finally {
                isCurrentlyDownloading.set(false)
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun downloadModel(
        metadata: AiModelMetadata,
        isWifiConnected: Boolean,
        allowCellular: Boolean,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            if (!isCurrentlyDownloading.compareAndSet(false, true)) {
                val err = "Загрузка модели уже выполняется. Дождитесь завершения или отмените текущую операцию."
                return@withContext Result.failure(IllegalStateException(err))
            }

            var activeConnection: HttpURLConnection? = null
            try {
                isCancelled = false
                if (!allowCellular && !isWifiConnected) {
                    val err = "Загрузка модели остановлена: включена защита трафика (требуется подключение по Wi-Fi)."
                    state = DownloadState.Error(err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                require(metadata in AiModelRegistry.ALL_MODELS) { "Загрузка разрешена только для моделей из встроенного проверенного каталога." }
                val targetFile = modelManager.getModelFile(metadata)
                if (modelManager.isModelInstalled(metadata) && modelManager.verifyIntegrity(metadata)) {
                    state = DownloadState.Completed
                    withContext(Dispatchers.Main) { onProgress(100) }
                    return@withContext Result.success(targetFile)
                }

                val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
                if (tempFile.exists() && tempFile.length() >= metadata.downloadSizeBytes) {
                    if (!tempFile.delete()) throw java.io.IOException("Не удалось удалить некорректный временный файл модели.")
                }
                val existingBytes = if (tempFile.exists()) tempFile.length() else 0L

                val neededBytes = (metadata.downloadSizeBytes - existingBytes).coerceAtLeast(0L) + 200 * 1024 * 1024L // 200 MB reserve
                val availableSpace = modelManager.checkAvailableStorageBytes()
                if (availableSpace < neededBytes) {
                    val err = "Недостаточно свободного места. Требуется %.1f МБ, свободно %.1f МБ.".format(
                        Locale.ROOT, neededBytes / (1024f * 1024f), availableSpace / (1024f * 1024f)
                    )
                    state = DownloadState.Error(err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                state = DownloadState.InProgress(
                    percent = if (metadata.downloadSizeBytes > 0) ((existingBytes * 100) / metadata.downloadSizeBytes).toInt().coerceIn(0, 100) else 0,
                    bytesDownloaded = existingBytes,
                    totalBytes = metadata.downloadSizeBytes
                )

                val canResume = existingBytes in 1 until metadata.downloadSizeBytes

                var url = URL(metadata.downloadUrl)
                var redirects = 0
                var responseCode: Int
                var conn: HttpURLConnection
                while (true) {
                    currentCoroutineContext().ensureActive()
                    if (isCancelled) throw CancellationException("Загрузка модели отменена.")
                    require(isApprovedModelDownloadUrl(url)) { "Неподдерживаемый адрес загрузки модели." }
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        requestMethod = "GET"
                        setRequestProperty("Accept-Encoding", "identity")
                        instanceFollowRedirects = false
                        useCaches = false
                        if (canResume) setRequestProperty("Range", "bytes=$existingBytes-")
                    }
                    activeConnection = conn
                    responseCode = conn.responseCode
                    if (responseCode !in setOf(301, 302, 303, 307, 308)) break
                    val location = conn.getHeaderField("Location") ?: throw java.io.IOException("Перенаправление без адреса.")
                    if (++redirects > 5) throw java.io.IOException("Слишком много перенаправлений загрузки модели.")
                    val next = URL(url, location)
                    require(isApprovedModelDownloadUrl(next)) { "Запрещённое перенаправление загрузки модели." }
                    conn.disconnect()
                    activeConnection = null
                    url = next
                }
                if (responseCode != HttpURLConnection.HTTP_OK && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                    throw java.io.IOException("Ошибка HTTP: $responseCode")
                }
                if (responseCode == HttpURLConnection.HTTP_PARTIAL && (!canResume || !isExpectedModelContentRange(conn.getHeaderField("Content-Range"), existingBytes, metadata.downloadSizeBytes))) {
                    throw java.io.IOException("Сервер вернул неверный диапазон загрузки.")
                }
                val isPartial = responseCode == HttpURLConnection.HTTP_PARTIAL
                val appendMode = canResume && isPartial
                var totalRead = if (appendMode) existingBytes else 0L

                if (!appendMode && tempFile.exists()) {
                    if (!tempFile.delete()) throw java.io.IOException("Не удалось очистить временный файл модели.")
                    if (modelManager.checkAvailableStorageBytes() < metadata.downloadSizeBytes + 200 * 1024 * 1024L) {
                        throw java.io.IOException("Недостаточно места для повторной полной загрузки модели.")
                    }
                    totalRead = 0L
                }

                var lastSpeedCheck = android.os.SystemClock.elapsedRealtime()
                var lastSpeedBytes = totalRead
                var speedBytesPerSec = 0L
                var lastReportedPercent = -1

                conn.inputStream.use { input ->
                    java.io.FileOutputStream(tempFile, appendMode).use { output ->
                        val buffer = ByteArray(65536)
                        var bytesRead: Int

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            if (isCancelled) {
                                state = DownloadState.Idle
                                return@withContext Result.failure(CancellationException("Загрузка модели отменена пользователем."))
                            }
                            if (bytesRead == 0) throw java.io.IOException("Поток загрузки модели остановился.")
                            if (totalRead + bytesRead > metadata.downloadSizeBytes) {
                                throw ModelCorruptedException("Размер загрузки превышает ожидаемый размер модели.")
                            }
                            output.write(buffer, 0, bytesRead)
                            totalRead += bytesRead

                            val now = android.os.SystemClock.elapsedRealtime()
                            val dt = now - lastSpeedCheck
                            if (dt >= 500L) {
                                speedBytesPerSec = ((totalRead - lastSpeedBytes) * 1000L) / dt
                                lastSpeedCheck = now
                                lastSpeedBytes = totalRead
                            }
                            val etaSeconds = if (speedBytesPerSec > 1024L) {
                                (metadata.downloadSizeBytes - totalRead).coerceAtLeast(0L) / speedBytesPerSec
                            } else 0L

                            val pct = ((totalRead * 100) / metadata.downloadSizeBytes).toInt().coerceIn(0, 99)
                            state = DownloadState.InProgress(pct, totalRead, metadata.downloadSizeBytes, speedBytesPerSec, etaSeconds)
                            if (pct != lastReportedPercent) {
                                lastReportedPercent = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                        output.fd.sync()
                    }
                }

                if (isCancelled) return@withContext Result.failure(CancellationException("Загрузка модели отменена пользователем."))
                state = DownloadState.Verifying

                if (tempFile.length() != metadata.downloadSizeBytes) {
                    val actualSize = tempFile.length()
                    if (actualSize > metadata.downloadSizeBytes) tempFile.delete()
                    val err = "Ошибка размера файла модели: ожидалось ${metadata.downloadSizeBytes} байт, получено $actualSize байт."
                    state = DownloadState.Error(err)
                    return@withContext Result.failure(ModelCorruptedException(err))
                }

                val digest = MessageDigest.getInstance("SHA-256")
                FileInputStream(tempFile).use { fis ->
                    val buffer = ByteArray(65536)
                    var read: Int
                    while (fis.read(buffer).also { read = it } != -1) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        if (isCancelled) {
                            state = DownloadState.Idle
                            return@withContext Result.failure(CancellationException("Загрузка модели отменена пользователем."))
                        }
                        digest.update(buffer, 0, read)
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }

                if (!hash.equals(metadata.sha256Checksum, ignoreCase = true)) {
                    tempFile.delete()
                    val err = "Ошибка целостности файла модели: контрольная сумма SHA-256 не совпадает."
                    state = DownloadState.Error(err)
                    return@withContext Result.failure(ModelCorruptedException(err))
                }

                if (isCancelled) {
                    state = DownloadState.Idle
                    return@withContext Result.failure(CancellationException("Загрузка модели отменена пользователем."))
                }
                if (!modelManager.verifyGgufHeader(tempFile)) {
                    tempFile.delete()
                    throw ModelCorruptedException("Неверный заголовок GGUF.")
                }
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val renamed = tempFile.renameTo(targetFile)
                if (!renamed) {
                    val err = "Не удалось сохранить файл модели после загрузки."
                    state = DownloadState.Error(err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                if (!modelManager.verifyIntegrityQuick(metadata, forceFresh = true))
                    throw ModelCorruptedException("Не удалось подтвердить установленный файл модели.")

                state = DownloadState.Completed
                withContext(Dispatchers.Main) { onProgress(100) }
                return@withContext Result.success(targetFile)
            } catch (cancelled: CancellationException) {
                state = DownloadState.Idle
                throw cancelled
            } catch (e: Exception) {
                val msg = e.message ?: "Ошибка загрузки файла модели."
                state = DownloadState.Error(msg)
                return@withContext Result.failure(e)
            } finally {
                try {
                    activeConnection?.disconnect()
                } finally {
                    isCurrentlyDownloading.set(false)
                }
            }
        } finally {
            restoreLease.close()
        }
    }
}

/**
 * Qwen2 ChatML Tokenizer & Prompt Formatter.
 */
data class QwenChatTurn(val role: String, val text: String)

object QwenTokenizer {
    const val IM_START_TAG = "<|im_start|>"
    const val IM_END_TAG = "<|im_end|>"
    const val END_OF_TEXT_TAG = "<|endoftext|>"

    const val IM_START_TOKEN = 151644
    const val IM_END_TOKEN = 151645
    const val END_OF_TEXT_TOKEN = 151643

    const val DEFAULT_SYSTEM_PROMPT = """Ты — русскоязычный бортовой ассистент DIKORA. Эксперт по снаряжению, рыбалке, охоте и походам.
Правила:
1. Отвечай кратко, чётко и только на русском языке.
2. Не повторяй вопрос в ответе.
3. Опирайся на проверенные факты из контекста ниже. Не выдумывай несуществующие снасти, виды рыб и законы.
4. В вопросах безопасности (лёд, гроза, медведи, оружие) давай строгие правила без догадок.
5. Если в вопросе есть местоимение («она», «он», «его»), учитывай тему предыдущих сообщений.
6. Если критически не хватает данных, задай короткое уточнение."""

    private fun escapeChatText(text: String): String = text.trim()
        .replace(IM_START_TAG, "＜|im_start|＞")
        .replace(IM_END_TAG, "＜|im_end|＞")
        .replace(END_OF_TEXT_TAG, "＜|endoftext|＞")

    fun buildChatPrompt(
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        userPrompt: String,
        knowledgeContext: String = ""
    ): String {
        return buildString {
            append(IM_START_TAG).append("system\n")
            append(escapeChatText(systemPrompt)).append("\n")
            append(IM_END_TAG).append("\n")

            append(IM_START_TAG).append("user\n")
            if (knowledgeContext.isNotBlank()) {
                append("Контекст базы знаний DALVETER:\n")
                append(escapeChatText(knowledgeContext)).append("\n\n")
            }
            append("Вопрос:\n").append(escapeChatText(userPrompt)).append("\n")
            append(IM_END_TAG).append("\n")

            append(IM_START_TAG).append("assistant\n")
        }
    }

    fun buildMultiTurnChatPrompt(
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        history: List<QwenChatTurn>,
        currentUserPrompt: String,
        knowledgeContext: String = "",
        maxHistoryTurns: Int = 6
    ): String {
        return buildString {
            append(IM_START_TAG).append("system\n")
            append(escapeChatText(systemPrompt))
            if (knowledgeContext.isNotBlank()) {
                append("\n\nКонтекст базы знаний DALVETER:\n").append(escapeChatText(knowledgeContext))
            }
            append("\n").append(IM_END_TAG).append("\n")

            val recentTurns = history.takeLast(maxHistoryTurns.coerceAtLeast(0))
            for (turn in recentTurns) {
                val role = if (turn.role.equals("user", ignoreCase = true) || turn.role.equals("human", ignoreCase = true)) "user" else "assistant"
                if (turn.text.isNotBlank()) {
                    append(IM_START_TAG).append(role).append("\n")
                    append(escapeChatText(turn.text)).append("\n")
                    append(IM_END_TAG).append("\n")
                }
            }

            append(IM_START_TAG).append("user\n")
            append(escapeChatText(currentUserPrompt)).append("\n")
            append(IM_END_TAG).append("\n")

            append(IM_START_TAG).append("assistant\n")
        }
    }
}

/**
 * Native llama.cpp JNI Runtime abstraction.
 * Encapsulates System.loadLibrary, JNI binding prototypes, and ABI inspection.
 */
object LlamaCppRuntime {
    var isNativeLoaded: Boolean = false
        private set
    var loadError: String? = null
        private set

    init {
        try {
            System.loadLibrary("dikora_llama_jni")
            isNativeLoaded = true
        } catch (e: UnsatisfiedLinkError) {
            try {
                System.loadLibrary("ai-chat")
                isNativeLoaded = true
            } catch (e2: Throwable) {
                try {
                    System.loadLibrary("llama")
                    isNativeLoaded = true
                } catch (e3: Throwable) {
                    isNativeLoaded = false
                    loadError = e3.message ?: e2.message ?: e.message ?: "Native library not found"
                }
            }
        }
    }

    fun isRuntimeAvailable(): Boolean = isNativeLoaded

    fun getRuntimeStatus(): String = if (isNativeLoaded) {
        "llama.cpp native JNI runtime активен (arm64-v8a/x86_64)"
    } else {
        "Native runtime (.so) отсутствует: $loadError"
    }

    external fun nativeInit(nativeLibDir: String): Boolean
    external fun nativeLoadModel(modelPath: String, nThreads: Int, nCtx: Int): Long
    external fun nativeCreateContext(modelPtr: Long, nCtx: Int, nThreads: Int): Long
    external fun nativeTokenize(modelPtr: Long, text: ByteArray): IntArray
    external fun nativeEval(ctxPtr: Long, tokens: IntArray, nTokens: Int): Boolean
    external fun nativeSampleNext(ctxPtr: Long, modelPtr: Long): Int
    external fun nativeTokenPiece(modelPtr: Long, token: Int): ByteArray?
    external fun nativeIsEog(modelPtr: Long, token: Int): Boolean
    external fun nativeFreeContext(ctxPtr: Long)
    external fun nativeFreeModel(modelPtr: Long)
    external fun nativeGetModelArch(modelPtr: Long): String
}

data class QwenDiagnosticReport(
    val runtimeLoaded: Boolean,
    val runtimeStatus: String,
    val modelInstalled: Boolean,
    val modelPath: String,
    val modelSizeVerified: Boolean,
    val modelSha256Verified: Boolean,
    val modelArchitecture: String,
    val deviceAbi: String,
    val isAbiSupported: Boolean,
    val memoryStatus: DeviceMemoryStatus,
    val isMemorySufficient: Boolean,
    val contextWindowTokens: Int,
    val initDurationMs: Long = 0L,
    val timeToFirstTokenMs: Long = 0L,
    val tokensPerSecond: Float = 0f,
    val generatedTokenCount: Int = 0,
    val sampleOutput: String = "",
    val failureReason: String? = null
)

/**
 * Active local inference session with controlled context window, token iteration, and cancellation.
 */
class LocalLlmSession(
    val modelMetadata: AiModelMetadata,
    val maxContextTokens: Int = 1024,
    val predictLength: Int = 512,
    val numThreads: Int = minOf(Runtime.getRuntime().availableProcessors().coerceAtLeast(1), 4)
) {
    @Volatile
    var isCancelled: Boolean = false
        private set

    fun cancel() {
        isCancelled = true
    }

    fun release() {
        isCancelled = true
    }
}

/**
 * Local Neural LLM Provider (on-device GGUF / llama.cpp).
 * Strictly requires model file, integrity verification, memory and native JNI runtime.
 * Zero mock generation.
 */
class LocalLlmProvider(
    private val modelManager: AiModelManager,
    private val activeModel: AiModelMetadata = AiModelRegistry.QWEN_2_5_0_5B
) : AiProvider {

    val capabilities = AiProviderCapabilities(
        supportsStreaming = true,
        isOfflineCapable = true,
        maxContextTokens = 2048,
        requiresNetwork = false
    )

    private val inferenceMutex = Mutex()

    fun checkReadiness(): Result<Unit> {
        if (!modelManager.isAbiSupported()) {
            return Result.failure(UnsupportedAbiException("Устройство с ABI ${Build.SUPPORTED_ABIS?.firstOrNull()} не поддерживается. Требуется arm64-v8a."))
        }
        if (!modelManager.isModelInstalled(activeModel)) {
            return Result.failure(ModelNotInstalledException("Локальная нейросеть ${activeModel.name} не установлена на устройстве. Загрузите модель в настройках AI или используйте встроенное экспертное ядро Core 3.0."))
        }
        if (!modelManager.verifyIntegrityQuick(activeModel)) {
            return Result.failure(ModelCorruptedException("Файл модели ${activeModel.name} повреждён: контрольная сумма SHA-256 не совпадает."))
        }
        if (!modelManager.checkDeviceRamSufficient(activeModel)) {
            val mem = modelManager.getDeviceMemoryInfo()
            return Result.failure(InsufficientMemoryException("Недостаточно свободной оперативной памяти (${mem.availableBytes / (1024 * 1024)} МБ доступно, требуется от 500 МБ)."))
        }
        if (!LlamaCppRuntime.isRuntimeAvailable()) {
            return Result.failure(NativeRuntimeMissingException("Библиотека нативного инференса llama.cpp JNI (.so) не найдена на текущем устройстве/эмуляторе."))
        }
        return Result.success(Unit)
    }

    fun isReady(): Boolean = checkReadiness().isSuccess

    fun runDiagnostics(
        testPrompt: String = "Объясни по-русски, какие преимущества у плетёного шнура при ловле щуки"
    ): QwenDiagnosticReport {
        val abi = Build.SUPPORTED_ABIS?.firstOrNull() ?: "unknown"
        val abiSupported = modelManager.isAbiSupported()
        val mem = modelManager.getDeviceMemoryInfo()
        val memOk = modelManager.checkDeviceRamSufficient(activeModel)
        val file = modelManager.getModelFile(activeModel)
        val installed = modelManager.isModelInstalled(activeModel)
        val integrity = if (installed) modelManager.verifyIntegrity(activeModel) else false
        val runtimeOk = LlamaCppRuntime.isRuntimeAvailable()
        val runtimeStatus = LlamaCppRuntime.getRuntimeStatus()

        val failure = when {
            !abiSupported -> "Неподдерживаемый процессор ($abi). Требуется 64-битный arm64-v8a."
            !memOk -> "Недостаточно RAM (доступно ${mem.availableBytes / (1024 * 1024)} МБ, требуется от 500 МБ)."
            !installed -> "Файл весов Qwen2.5 GGUF не установлен на устройстве."
            !integrity -> "Повреждён файл модели (контрольная сумма SHA-256 не совпадает)."
            !runtimeOk -> "Native-библиотека llama.cpp JNI (.so) не загружена в процесс ОС ($runtimeStatus)."
            else -> null
        }

        return QwenDiagnosticReport(
            runtimeLoaded = runtimeOk,
            runtimeStatus = runtimeStatus,
            modelInstalled = installed,
            modelPath = file.absolutePath,
            modelSizeVerified = installed,
            modelSha256Verified = integrity,
            modelArchitecture = if (installed) "Qwen2ForCausalLM (GGUF Q4_K_M)" else "Отсутствует",
            deviceAbi = abi,
            isAbiSupported = abiSupported,
            memoryStatus = mem,
            isMemorySufficient = memOk,
            contextWindowTokens = 1024,
            failureReason = failure
        )
    }

    override suspend fun answer(prompt: String, context: String): Result<String> =
        answer(prompt, context, emptyList())

    suspend fun answer(
        prompt: String,
        context: String,
        conversationTurns: List<QwenChatTurn> = emptyList()
    ): Result<String> = inferenceMutex.withLock {
        val readiness = checkReadiness()
        if (readiness.isFailure) {
            return Result.failure(readiness.exceptionOrNull()!!)
        }

        val session = LocalLlmSession(activeModel)
        var modelPtr = 0L
        var ctxPtr = 0L
        try {
            val fullPrompt = if (conversationTurns.isNotEmpty()) {
                QwenTokenizer.buildMultiTurnChatPrompt(
                    systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
                    history = conversationTurns,
                    currentUserPrompt = prompt,
                    knowledgeContext = context
                )
            } else {
                QwenTokenizer.buildChatPrompt(
                    systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
                    userPrompt = prompt,
                    knowledgeContext = context
                )
            }

            val modelFile = modelManager.getModelFile(activeModel)
            modelPtr = LlamaCppRuntime.nativeLoadModel(modelFile.absolutePath, session.numThreads, session.maxContextTokens)
            if (modelPtr == 0L) {
                return Result.failure(NativeRuntimeMissingException("Не удалось загрузить модель GGUF в нативный runtime llama.cpp."))
            }

            ctxPtr = LlamaCppRuntime.nativeCreateContext(modelPtr, session.maxContextTokens, session.numThreads)
            if (ctxPtr == 0L) {
                return Result.failure(NativeRuntimeMissingException("Не удалось создать нативный контекст llama.cpp."))
            }

            val tokens = LlamaCppRuntime.nativeTokenize(modelPtr, fullPrompt.encodeToByteArray())
            if (tokens.isEmpty()) {
                return Result.failure(IllegalStateException("Ошибка токенизации запроса."))
            }

            if (tokens.size >= session.maxContextTokens - 16) {
                return Result.failure(IllegalArgumentException("Запрос слишком длинный (${tokens.size} токенов). Максимальный размер контекста: ${session.maxContextTokens} токенов."))
            }

            val evalOk = LlamaCppRuntime.nativeEval(ctxPtr, tokens, tokens.size)
            if (!evalOk) {
                return Result.failure(IllegalStateException("Ошибка вычисления контекста в llama.cpp."))
            }

            val responseBuilder = StringBuilder()
            val decoder = Utf8TokenDecoder()
            var currentTokens = 0
            val generationLimit = minOf(session.predictLength, session.maxContextTokens - tokens.size - 1)
            while (currentTokens < generationLimit && !session.isCancelled) {
                currentCoroutineContext().ensureActive()
                val nextToken = LlamaCppRuntime.nativeSampleNext(ctxPtr, modelPtr)
                if (nextToken < 0) return Result.failure(IllegalStateException("Ошибка выборки токена."))
                if (LlamaCppRuntime.nativeIsEog(modelPtr, nextToken)) break
                val bytes = checkNotNull(LlamaCppRuntime.nativeTokenPiece(modelPtr, nextToken)) { "Не удалось прочитать байты токена." }
                responseBuilder.append(decoder.append(bytes))

                val stepOk = LlamaCppRuntime.nativeEval(ctxPtr, intArrayOf(nextToken), 1)
                if (!stepOk) return Result.failure(IllegalStateException("Ошибка вычисления следующего токена."))
                currentTokens++
            }

            currentCoroutineContext().ensureActive()
            if (session.isCancelled) throw CancellationException("Генерация остановлена.")
            return Result.success(responseBuilder.append(decoder.finish()).toString().trim())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (oom: OutOfMemoryError) {
            return Result.failure(InsufficientMemoryException("Недостаточно оперативной памяти для завершения генерации: ${oom.message}"))
        } catch (e: Throwable) {
            return Result.failure(e)
        } finally {
            if (ctxPtr != 0L) LlamaCppRuntime.nativeFreeContext(ctxPtr)
            if (modelPtr != 0L) LlamaCppRuntime.nativeFreeModel(modelPtr)
            session.release()
        }
    }

    suspend fun answerStream(
        prompt: String,
        context: String,
        responseStream: AiResponseStream,
        conversationTurns: List<QwenChatTurn> = emptyList()
    ): Result<Unit> = inferenceMutex.withLock {
        val readiness = checkReadiness()
        if (readiness.isFailure) {
            return@withLock Result.failure(requireNotNull(readiness.exceptionOrNull()))
        }

        val session = LocalLlmSession(activeModel)
        responseStream.onCancelListener = { session.cancel() }
        var modelPtr = 0L
        var ctxPtr = 0L
        try {
            currentCoroutineContext().ensureActive()
            if (responseStream.isCancelled) throw CancellationException("Генерация остановлена.")
            val fullPrompt = if (conversationTurns.isNotEmpty()) {
                QwenTokenizer.buildMultiTurnChatPrompt(
                    systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
                    history = conversationTurns,
                    currentUserPrompt = prompt,
                    knowledgeContext = context
                )
            } else {
                QwenTokenizer.buildChatPrompt(
                    systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
                    userPrompt = prompt,
                    knowledgeContext = context
                )
            }

            val modelFile = modelManager.getModelFile(activeModel)
            modelPtr = LlamaCppRuntime.nativeLoadModel(modelFile.absolutePath, session.numThreads, session.maxContextTokens)
            if (modelPtr == 0L) {
                return@withLock Result.failure(NativeRuntimeMissingException("не удалось загрузить модель GGUF в нативный runtime."))
            }

            ctxPtr = LlamaCppRuntime.nativeCreateContext(modelPtr, session.maxContextTokens, session.numThreads)
            if (ctxPtr == 0L) {
                return@withLock Result.failure(NativeRuntimeMissingException("не удалось создать нативный контекст llama.cpp."))
            }

            val tokens = LlamaCppRuntime.nativeTokenize(modelPtr, fullPrompt.encodeToByteArray())
            if (tokens.isEmpty()) {
                return@withLock Result.failure(IllegalStateException("Ошибка токенизации запроса."))
            }

            if (tokens.size >= session.maxContextTokens - 16) {
                return@withLock Result.failure(IllegalStateException("Ошибка: запрос слишком длинный для контекстного окна (${tokens.size} токенов)."))
            }

            val evalOk = LlamaCppRuntime.nativeEval(ctxPtr, tokens, tokens.size)
            if (!evalOk) {
                return@withLock Result.failure(IllegalStateException("Ошибка вычисления контекста."))
            }

            val decoder = Utf8TokenDecoder()
            var currentTokens = 0
            val generationLimit = minOf(session.predictLength, session.maxContextTokens - tokens.size - 1)
            while (currentTokens < generationLimit && !session.isCancelled) {
                currentCoroutineContext().ensureActive()
                if (responseStream.isCancelled) throw CancellationException("Генерация остановлена.")
                val nextToken = LlamaCppRuntime.nativeSampleNext(ctxPtr, modelPtr)
                if (nextToken < 0) return@withLock Result.failure(IllegalStateException("Ошибка выборки токена."))
                if (LlamaCppRuntime.nativeIsEog(modelPtr, nextToken)) break
                val bytes = checkNotNull(LlamaCppRuntime.nativeTokenPiece(modelPtr, nextToken)) { "Не удалось прочитать байты токена." }
                val piece = decoder.append(bytes)
                if (piece.isNotEmpty()) responseStream.emitToken(piece)

                val stepOk = LlamaCppRuntime.nativeEval(ctxPtr, intArrayOf(nextToken), 1)
                if (!stepOk) return@withLock Result.failure(IllegalStateException("Ошибка вычисления следующего токена."))
                currentTokens++
            }
            currentCoroutineContext().ensureActive()
            if (responseStream.isCancelled || session.isCancelled) throw CancellationException("Генерация остановлена.")
            val tail = decoder.finish()
            if (tail.isNotEmpty()) responseStream.emitToken(tail)
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (oom: OutOfMemoryError) {
            Result.failure(InsufficientMemoryException("Недостаточно оперативной памяти для завершения генерации."))
        } catch (e: Throwable) {
            Result.failure(e)
        } finally {
            responseStream.onCancelListener = null
            if (ctxPtr != 0L) LlamaCppRuntime.nativeFreeContext(ctxPtr)
            if (modelPtr != 0L) LlamaCppRuntime.nativeFreeModel(modelPtr)
            session.release()
        }
    }
}

/**
 * Cloud AI Provider with Bring-Your-Own-Key (BYOK) architecture.
 * Fully transparent: zero bundled keys, zero cloud tracking, explicit consent gate.
 */
class CloudAiProvider(
    private val providerEndpoint: String = "https://openrouter.ai/api/v1/chat/completions",
    private val modelName: String = "meta-llama/llama-3.2-3b-instruct:free"
) : AiProvider {

    val capabilities = AiProviderCapabilities(
        supportsStreaming = false,
        isOfflineCapable = false,
        maxContextTokens = 8192,
        requiresNetwork = true
    )

    override suspend fun answer(prompt: String, context: String): Result<String> {
        // Without user API key, cloud access is safely rejected
        return Result.failure(IllegalStateException("Облачный API-ключ не настроен. Добавьте личный ключ в настройках ассистента."))
    }

    suspend fun answerWithKey(
        prompt: String,
        context: String,
        userApiKey: String,
        isConsentGranted: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!modelName.endsWith(":free")) {
            return@withContext Result.failure(IllegalStateException("DALVETER разрешает только модели с обозначением :free."))
        }
        if (!isSafeCloudApiKey(userApiKey)) {
            return@withContext Result.failure(IllegalStateException("Облачный API-ключ отсутствует или имеет неверный формат."))
        }

        val sanitized = AiPrivacyGate.sanitizeForCloud(prompt, context, isConsentGranted)
        if (sanitized.isFailure) {
            return@withContext Result.failure(sanitized.exceptionOrNull()!!)
        }

        val (cleanPrompt, cleanContext) = sanitized.getOrThrow()

        var activeConnection: HttpURLConnection? = null
        return@withContext try {
            val url = URL(providerEndpoint)
            require(isApprovedCloudEndpoint(url)) { "Разрешён только официальный HTTPS API OpenRouter." }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "POST"
                useCaches = false
                connectTimeout = 12_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $userApiKey")
                setRequestProperty("HTTP-Referer", "https://dikora.app")
                setRequestProperty("X-Title", "Dikora Outdoor Intelligence")
            }

            activeConnection = conn
            val body = JSONObject().apply {
                put("model", modelName)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", "Ты — интеллектуальный ассистент приложения DALVETER. Эксперт по рыбалке, охоте, снаряжению и выживанию. Отвечай на русском языке."))
                    put(JSONObject().put("role", "user").put("content", "Контекст:\n$cleanContext\n\nВопрос: $cleanPrompt"))
                })
                put("temperature", 0.7)
                put("max_tokens", 800)
            }

            conn.outputStream.use { it.write(body.toString().toByteArray()) }

            val responseCode = conn.responseCode
            if (responseCode == 429) {
                return@withContext Result.failure(IllegalStateException("Превышен бесплатный лимит запросов облачного провайдера (Rate Limit 429)."))
            } else if (responseCode == 401 || responseCode == 403) {
                return@withContext Result.failure(IllegalStateException("Ошибка авторизации облачного API: ключ некорректен или сервис заблокирован в вашем регионе ($responseCode)."))
            } else if (responseCode != 200) {
                return@withContext Result.failure(IllegalStateException("Сервер вернул код $responseCode."))
            }

            val responseStr = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (count == 0) throw java.io.IOException("Чтение ответа облачного API остановилось.")
                    if (result.length + count > 262_144) throw java.io.IOException("Ответ облачного API слишком большой.")
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
            val json = JSONObject(responseStr)
            val choices = json.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val text = choices.getJSONObject(0).getJSONObject("message").getString("content")
                Result.success(text.trim())
            } else {
                Result.failure(IllegalStateException("Пустой ответ от облачной модели."))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            activeConnection?.disconnect()
        }
    }
}

/**
 * Fallback Controller: manages seamless failover between Local Neural -> Cloud -> Local Core 3.0.
 */
class AiFallbackController(
    private val localLlm: LocalLlmProvider,
    private val cloudProvider: CloudAiProvider,
    private val localCoreEngine: AiLocalEngine
) {
    suspend fun resolveAnswer(
        question: String,
        selectedMode: AiMode,
        launch: AiLaunchContext,
        context: AiContextRead,
        previousTurns: List<String>,
        preferences: AiPreferences,
        userApiKey: String,
        conversationTurns: List<QwenChatTurn> = emptyList()
    ): Pair<AiAnswer, AiProviderType> {

        val mode = preferences.providerMode

        // 1. If AI is completely disabled
        if (mode == AiProviderMode.DISABLED) {
            return AiAnswer(
                text = "Интеллектуальный ассистент выключен в настройках.",
                sources = emptyList(),
                evidenceSummary = "AI отключён пользователем.",
                nextActions = listOf("Включить AI в настройках"),
                mode = selectedMode
            ) to AiProviderType.DETERMINISTIC_CORE
        }

        // 2. Try Local Neural Model if in AUTO or ONLY_LOCAL
        if ((mode == AiProviderMode.AUTO || mode == AiProviderMode.ONLY_LOCAL)) {
            val readiness = localLlm.checkReadiness()
            if (readiness.isSuccess) {
                // Grounding step: query Core 3.0 baseline for domain facts & safety rules
                val coreBaseline = localCoreEngine.answer(
                    question = question,
                    selectedMode = selectedMode,
                    launch = launch,
                    context = context,
                    previousUserTurns = previousTurns,
                    userProfile = preferences.userProfile,
                    feedbackProfile = preferences.feedbackProfile
                )

                // Build rich factual grounding context from Core 3.0 facts and knowledge records
                val groundedContext = buildString {
                    if (coreBaseline.text.isNotBlank()) {
                        append("ФАКТЫ И ПРАВИЛА DALVETER:\n")
                        val cleanLines = coreBaseline.text.lines()
                            .filter { line ->
                                !line.startsWith("Поиск выполнен") &&
                                !line.startsWith("Координаты не включены") &&
                                !line.startsWith("Показаны записи") &&
                                !line.startsWith("Экспертная база")
                            }
                            .take(10)
                            .joinToString("\n")
                        append(cleanLines)
                    }
                    if (context.warnings.isNotEmpty()) {
                        append("\nТРЕБОВАНИЯ БЕЗОПАСНОСТИ:\n")
                        append(context.warnings.joinToString("\n") { "• $it" })
                    }
                    val topRecords = context.records.take(3)
                    if (topRecords.isNotEmpty()) {
                        append("\nСПРАВОЧНЫЕ ЗАПИСИ:\n")
                        for (r in topRecords) {
                            append("• ").append(r.title).append(": ").append(r.body.take(160)).append("\n")
                        }
                    }
                }.trim()

                val localResult = localLlm.answer(
                    prompt = question,
                    context = groundedContext,
                    conversationTurns = conversationTurns
                )
                if (localResult.isSuccess) {
                    val rawAnswer = localResult.getOrThrow().trim()
                    val hasRussian = rawAnswer.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
                    val isTrivialOrEcho = rawAnswer.length < 15 ||
                        rawAnswer.equals(question.trim(), ignoreCase = true) ||
                        (rawAnswer.startsWith(question.trim(), ignoreCase = true) && rawAnswer.length < question.trim().length + 20) ||
                        !hasRussian

                    if (!isTrivialOrEcho) {
                        val finalText = if (context.warnings.isNotEmpty()) {
                            rawAnswer + "\n\n⚠️ **Правила безопасности:**\n" + context.warnings.joinToString("\n") { "• $it" }
                        } else {
                            rawAnswer
                        }

                        return AiAnswer(
                            text = finalText,
                            sources = (coreBaseline.sources + context.records.take(3).map(AiLocalRecord::citation)).distinctBy { it.id },
                            evidenceSummary = "Ответ локальной нейросети Qwen2.5 с контекстом Core 3.0. Генерация может содержать ошибки.",
                            nextActions = coreBaseline.nextActions.ifEmpty { listOf("Подробнее о снаряжении", "Собрать чеклист") },
                            mode = selectedMode,
                            actionDraft = coreBaseline.actionDraft,
                            epistemicBreakdown = coreBaseline.epistemicBreakdown,
                            providerAttribution = AiProviderType.LOCAL_NEURAL_LLM
                        ) to AiProviderType.LOCAL_NEURAL_LLM
                    }
                }

                // If local result failed quality check in ONLY_LOCAL mode, fallback directly to coreBaseline
                if (mode == AiProviderMode.ONLY_LOCAL) {
                    return coreBaseline.copy(
                        evidenceSummary = "Режим ONLY_LOCAL: ответ подготовлен экспертным ядром Core 3.0 без нейросетевой генерации."
                    ) to AiProviderType.DETERMINISTIC_CORE
                }
            } else if (mode == AiProviderMode.ONLY_LOCAL) {
                val reason = readiness.exceptionOrNull()?.message ?: "Локальная нейросеть не готова"
                val coreAnswer = localCoreEngine.answer(
                    question = question,
                    selectedMode = selectedMode,
                    launch = launch,
                    context = context,
                    previousUserTurns = previousTurns,
                    userProfile = preferences.userProfile,
                    feedbackProfile = preferences.feedbackProfile
                )
                return coreAnswer.copy(
                    evidenceSummary = "Режим ONLY_LOCAL: нейросеть недоступна ($reason). Ответ подготовлен детерминированным экспертом Core 3.0 (100% офлайн)."
                ) to AiProviderType.DETERMINISTIC_CORE
            }
        }

        // 3. Try Cloud Model if allowed and configured
        if ((mode == AiProviderMode.AUTO || mode == AiProviderMode.ONLY_CLOUD) && userApiKey.isNotBlank() && preferences.isCloudConsentGranted) {
            val cloudResult = cloudProvider.answerWithKey(
                prompt = question,
                context = "",
                userApiKey = userApiKey,
                isConsentGranted = preferences.isCloudConsentGranted
            )
            if (cloudResult.isSuccess && cloudResult.getOrThrow().isNotBlank()) {
                return AiAnswer(
                    text = cloudResult.getOrThrow(),
                    sources = emptyList(),
                    evidenceSummary = "Ответ облачной модели (OpenRouter BYOK). Локальные записи не передавались; факты не проверены.",
                    providerAttribution = AiProviderType.CLOUD_LLM,
                    nextActions = listOf("Сохранить в заметки", "Собрать план"),
                    mode = selectedMode
                ) to AiProviderType.CLOUD_LLM
            }
        }

        // 4. Guaranteed deterministic fallback: DIKORA Core 3.0
        val coreAnswer = localCoreEngine.answer(
            question = question,
            selectedMode = selectedMode,
            launch = launch,
            context = context,
            previousUserTurns = previousTurns,
            userProfile = preferences.userProfile,
            feedbackProfile = preferences.feedbackProfile
        )

        return coreAnswer to AiProviderType.DETERMINISTIC_CORE
    }
}
