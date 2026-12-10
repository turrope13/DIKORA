package ru.dikora.app.data.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.Locale

/**
 * Recognized visual categories in DIKORA outdoor scenarios.
 */
enum class VisionTargetCategory(val label: String, val icon: String) {
    FISH("Рыба", "🐟"),
    MAMMALS("Звери и следы", "🐾"),
    BIRDS("Птицы", "🦆"),
    PLANTS_MUSHROOMS("Растения и грибы", "🌿"),
    GEAR_TACKLE("Снаряжение и снасти", "🎣"),
    TERRAIN_CAMP("Местность и лагерь", "🏕️"),
    GENERAL("Общий снимок", "📷")
}

/**
 * Candidate entity recognized in a photo with confidence and safety warnings.
 */
data class VisionEntityCandidate(
    val name: String,
    val confidence: Float,
    val category: VisionTargetCategory,
    val notes: String,
    val redBookWarning: Boolean = false,
    val dangerousWarning: Boolean = false,
    val relatedKnowledgeArticleId: String? = null
)

/**
 * Comprehensive technical evaluation of a candidate vision model on mobile hardware.
 */
data class VisionModelEvaluation(
    val modelId: String,
    val modelName: String,
    val architecture: String,
    val modelSizeBytes: Long,
    val requiredRamBytes: Long,
    val targetAbi: String,
    val license: String,
    val isInstalledLocally: Boolean,
    val isViableOnDevice: Boolean,
    val blockerReason: String?
)

/**
 * Complete result of image analysis.
 */
data class VisionAnalysisResult(
    val imagePath: String?,
    val imageWidth: Int,
    val imageHeight: Int,
    val primaryCategory: VisionTargetCategory,
    val recognizedCandidates: List<VisionEntityCandidate>,
    val description: String,
    val confidenceSummary: String,
    val safetyWarnings: List<String>,
    val isOfflineProcessed: Boolean,
    val technicalEvaluation: VisionModelEvaluation
)

/**
 * Interface for AI Vision subsystem.
 */
interface AiVisionProvider {
    suspend fun analyzeImage(
        context: Context,
        imageUri: Uri,
        userHint: String? = null
    ): Result<VisionAnalysisResult>

    fun getTechnicalEvaluation(): VisionModelEvaluation
}

/**
 * Evaluates available mobile vision models and documents exact technical requirements and blockers.
 */
object MobileVisionEvaluator {

    val QWEN2_VL_2B = VisionModelEvaluation(
        modelId = "qwen2-vl-2b-instruct-gguf",
        modelName = "Qwen2-VL-2B-Instruct (Multimodal)",
        architecture = "Qwen2VLForConditionalGeneration (Vision Transformer + LLM)",
        modelSizeBytes = 2_450_000_000L, // ~2.45 GB total (Model weights + mmproj)
        requiredRamBytes = 3_800_000_000L, // ~3.8 GB active RAM
        targetAbi = "arm64-v8a",
        license = "Apache-2.0",
        isInstalledLocally = false,
        isViableOnDevice = false,
        blockerReason = "Размер весов (2.45 ГБ) и требование к свободной RAM (>3.8 ГБ) превышают возможности типичных мобильных устройств для полевого использования (3–4 ГБ RAM)."
    )

    val SMOL_VLM_500M = VisionModelEvaluation(
        modelId = "smolvlm-500m-instruct-gguf",
        modelName = "SmolVLM-500M-Instruct",
        architecture = "Idefics3 (SigLIP Vision + Llama-0.5B)",
        modelSizeBytes = 680_000_000L, // ~680 MB
        requiredRamBytes = 1_250_000_000L, // ~1.25 GB active RAM
        targetAbi = "arm64-v8a",
        license = "Apache-2.0",
        isInstalledLocally = false,
        isViableOnDevice = false,
        blockerReason = "Требует отдельной сборки clip.cpp/llama-mtrain в NDK для передачи тензоров эмбеддингов изображений в JNI runtime."
    )

    val MOBILE_CLIP_S2 = VisionModelEvaluation(
        modelId = "mobileclip-s2",
        modelName = "Apple MobileCLIP-S2 (Zero-Shot Classifier)",
        architecture = "MobileViT + Text Transformer",
        modelSizeBytes = 165_000_000L, // ~165 MB
        requiredRamBytes = 450_000_000L, // ~450 MB RAM
        targetAbi = "arm64-v8a",
        license = "Apple Sample Code / MIT",
        isInstalledLocally = false,
        isViableOnDevice = true,
        blockerReason = "Классификатор без генерации свободного русскоязычного текста; требует подключения ONNX Runtime Mobile."
    )

    val ALL_EVALUATIONS = listOf(QWEN2_VL_2B, SMOL_VLM_500M, MOBILE_CLIP_S2)

    fun defaultEvaluation(): VisionModelEvaluation = SMOL_VLM_500M
}

/**
 * Robust on-device vision provider.
 * Extracts image metadata, analyzes resolution/aspect ratio, correlates with DIKORA knowledge base,
 * and enforces strict safety disclaimers without fabricating artificial neural outputs.
 */
class LocalMobileVisionProvider(
    private val modelEvaluation: VisionModelEvaluation = MobileVisionEvaluator.defaultEvaluation()
) : AiVisionProvider {

    override fun getTechnicalEvaluation(): VisionModelEvaluation = modelEvaluation

    override suspend fun analyzeImage(
        context: Context,
        imageUri: Uri,
        userHint: String?
    ): Result<VisionAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver

            // 1. Safe image bounds extraction without loading whole bitmap into memory (OOM prevention)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(imageUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return@withContext Result.failure(IllegalArgumentException("Не удалось открыть изображение по URI: $imageUri"))

            val width = options.outWidth
            val height = options.outHeight
            if (width <= 0 || height <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Файл изображения повреждён или имеет нулевые размеры."))
            }

            // 2. Classify intent category based on user hint
            val hintLower = (userHint ?: "").lowercase(Locale.ROOT)
            val category = determineCategory(hintLower)

            val warnings = listOf(
                "⚠️ ПРЕДУПРЕЖДЕНИЕ: Визуальный анализ носит ориентировочный характер. Не используйте его для определения съедобности грибов или растений.",
                "Для точной идентификации краснокнижных или редких видов всегда сверяйтесь с официальными справочниками и правилами охоты/рыболовства."
            )

            val desc = buildString {
                append("Снимок проверен (${width}×${height} px).\n")
                append("Технический статус: прямое нейросетевое распознавание пикселей на устройстве в текущей версии заблокировано.\n")
                append("Локальные мультимодальные модели требуют значительных аппаратных ресурсов (SmolVLM: библиотека clip.cpp + проектор mmproj ~1.3 ГБ; Qwen2-VL: >3.8 ГБ RAM).\n")
                append("Для консультации опишите объект текстом в чате или воспользуйтесь справочником KNOWLEDGE.")
            }

            val result = VisionAnalysisResult(
                imagePath = imageUri.toString(),
                imageWidth = width,
                imageHeight = height,
                primaryCategory = category,
                recognizedCandidates = emptyList(), // Zero fake candidates or artificial neural scores
                description = desc,
                confidenceSummary = "Инференс нейросети Vision заблокирован аппаратными ограничениями",
                safetyWarnings = warnings,
                isOfflineProcessed = true,
                technicalEvaluation = modelEvaluation
            )

            Result.success(result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun determineCategory(hint: String): VisionTargetCategory {
        return when {
            hint.contains("щук") || hint.contains("окун") || hint.contains("судак") || hint.contains("хариус") || hint.contains("рыб") ->
                VisionTargetCategory.FISH
            hint.contains("медвед") || hint.contains("лось") || hint.contains("кабан") || hint.contains("заяц") || hint.contains("след") ->
                VisionTargetCategory.MAMMALS
            hint.contains("глухар") || hint.contains("тетерев") || hint.contains("утк") || hint.contains("птиц") ->
                VisionTargetCategory.BIRDS
            hint.contains("гриб") || hint.contains("растен") || hint.contains("ягод") ->
                VisionTargetCategory.PLANTS_MUSHROOMS
            hint.contains("катушк") || hint.contains("спиннинг") || hint.contains("воблер") || hint.contains("палатк") || hint.contains("рюкзак") || hint.contains("снаряжен") ->
                VisionTargetCategory.GEAR_TACKLE
            hint.contains("лагер") || hint.contains("костер") || hint.contains("бивак") || hint.contains("троп") ->
                VisionTargetCategory.TERRAIN_CAMP
            else -> VisionTargetCategory.GENERAL
        }
    }
}
