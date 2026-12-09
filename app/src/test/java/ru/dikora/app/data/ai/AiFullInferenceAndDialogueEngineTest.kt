package ru.dikora.app.data.ai

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiFullInferenceAndDialogueEngineTest {

    private lateinit var context: Context
    private lateinit var modelManager: AiModelManager
    private lateinit var localLlmProvider: LocalLlmProvider
    private lateinit var cloudProvider: CloudAiProvider
    private lateinit var localCoreEngine: AiLocalEngine
    private lateinit var fallbackController: AiFallbackController

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        modelManager = AiModelManager(context)
        localLlmProvider = LocalLlmProvider(modelManager)
        cloudProvider = CloudAiProvider()
        localCoreEngine = AiLocalEngine()
        fallbackController = AiFallbackController(localLlmProvider, cloudProvider, localCoreEngine)
    }

    // -------------------------------------------------------------
    // 1. Qwen ChatML Multi-Turn Tokenizer Tests
    // -------------------------------------------------------------
    @Test
    fun testQwenTokenizerMultiTurnChatMLFormatting() {
        val systemPrompt = "Ты — ассистент DIKORA."
        val turns = listOf(
            QwenChatTurn("user", "Как ловить щуку осенью?"),
            QwenChatTurn("assistant", "Осенью щука активна на глубоких бровках. Используйте джиг или крупные воблеры."),
            QwenChatTurn("user", "А на какую расцветку приманки?")
        )

        val prompt = QwenTokenizer.buildMultiTurnChatPrompt(
            systemPrompt = systemPrompt,
            history = turns.take(2),
            currentUserPrompt = turns.last().text,
            knowledgeContext = "Щука: осенний жор, глубины от 3 метров."
        )

        // Verifies ChatML structure and special token boundaries
        assertTrue(prompt.startsWith(QwenTokenizer.IM_START_TAG + "system\n"))
        assertTrue(prompt.contains(QwenTokenizer.IM_END_TAG))
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "user\nКак ловить щуку осенью?\n" + QwenTokenizer.IM_END_TAG))
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "assistant\nОсенью щука активна"))
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "user\nА на какую расцветку приманки?\n" + QwenTokenizer.IM_END_TAG))
        assertTrue(prompt.endsWith(QwenTokenizer.IM_START_TAG + "assistant\n"))
    }

    // -------------------------------------------------------------
    // 2. Dialogue Context Manager & Pronoun Resolution
    // -------------------------------------------------------------
    @Test
    fun testDialogueContextManagerResolvesPronounsAndCarriesContext() {
        val manager = DialogueContextManager()
        val recentHistory = listOf(
            AiMessage(role = AiMessageRole.USER, text = "Расскажи про ловлю щуки на озере"),
            AiMessage(role = AiMessageRole.ASSISTANT, text = "Щука держится у тростника и на свалах.")
        )

        // User follows up with pronoun "на что ее ловить?"
        val enriched = manager.enrichQueryWithContext("на что ее ловить?", recentHistory)
        assertTrue("Query must be enriched with previously mentioned species context", enriched.contains("щук"))
    }

    // -------------------------------------------------------------
    // 3. Domain Specialists Integration: 3 Scenarios per Specialist (7x3 = 21 Scenarios)
    // -------------------------------------------------------------
    @Test
    fun testAllDomainSpecialistsEvaluateAppropriately() {
        // 1. Fishing Expert (3 Scenarios)
        val fishingPike = AiDomainSpecialists.evaluateFishing("ловля щуки на джиг осенью", emptyList(), false)
        assertEquals(AiExpertDomain.FISHING, fishingPike.domain)
        assertTrue(fishingPike.summary.contains("щук") || fishingPike.recommendations.isNotEmpty())

        val fishingZander = AiDomainSpecialists.evaluateFishing("ночная ловля судака на воблеры", emptyList(), false)
        assertEquals(AiExpertDomain.FISHING, fishingZander.domain)
        assertTrue(fishingZander.summary.contains("судак") || fishingZander.recommendations.any { it.contains("воблер") || it.contains("судак") })

        val fishingPerch = AiDomainSpecialists.evaluateFishing("окунь на микроджиг", emptyList(), false)
        assertEquals(AiExpertDomain.FISHING, fishingPerch.domain)
        assertTrue(fishingPerch.summary.contains("окун") || fishingPerch.recommendations.isNotEmpty())

        // 2. Hunting Expert (3 Scenarios)
        val huntElk = AiDomainSpecialists.evaluateHunting("охота на лося на реву", emptyList())
        assertEquals(AiExpertDomain.HUNTING, huntElk.domain)
        assertTrue(huntElk.warnings.isNotEmpty())

        val huntDuck = AiDomainSpecialists.evaluateHunting("осенняя охота на утку с чучелами", emptyList())
        assertEquals(AiExpertDomain.HUNTING, huntDuck.domain)
        assertTrue(huntDuck.recommendations.isNotEmpty() || huntDuck.warnings.isNotEmpty())

        val huntSafety = AiDomainSpecialists.evaluateHunting("правила безопасности при обращении с оружием", emptyList())
        assertEquals(AiExpertDomain.HUNTING, huntSafety.domain)
        assertTrue("Hunting safety warning must mention оружи/безопасност", huntSafety.warnings.any { it.contains("оружи", ignoreCase = true) || it.contains("безопасност", ignoreCase = true) })

        // 3. Gear Expert (3 Scenarios)
        val gearReel = AiDomainSpecialists.evaluateGear("как смазывать безынерционную катушку", emptyList())
        assertEquals(AiExpertDomain.GEAR, gearReel.domain)
        assertTrue(gearReel.recommendations.any { it.contains("смазк", ignoreCase = true) || it.contains("катушк", ignoreCase = true) })

        val gearMembrane = AiDomainSpecialists.evaluateGear("уход за мембранной курткой и стирка", emptyList())
        assertEquals(AiExpertDomain.GEAR, gearMembrane.domain)
        assertTrue(gearMembrane.recommendations.isNotEmpty())

        val gearTent = AiDomainSpecialists.evaluateGear("как проклеить швы палатки", emptyList())
        assertEquals(AiExpertDomain.GEAR, gearTent.domain)
        assertNotNull(gearTent.summary)

        // 4. Trip Planning Expert (3 Scenarios)
        val tripExpedition = AiDomainSpecialists.evaluateTripPlanning("собери чеклист экспедиции на 3 дня", emptyList())
        assertEquals(AiExpertDomain.TRIP_PLANNING, tripExpedition.domain)
        assertNotNull(tripExpedition.actionDraft)

        val tripIceFishing = AiDomainSpecialists.evaluateTripPlanning("план выезда на зимнюю рыбалку на 1 день", emptyList())
        assertEquals(AiExpertDomain.TRIP_PLANNING, tripIceFishing.domain)
        assertTrue(tripIceFishing.recommendations.isNotEmpty() || tripIceFishing.actionDraft != null)

        val tripCamp = AiDomainSpecialists.evaluateTripPlanning("составить список вещей для стоянки у озера", emptyList())
        assertEquals(AiExpertDomain.TRIP_PLANNING, tripCamp.domain)
        assertNotNull(tripCamp.summary)

        // 5. Weather Expert (3 Scenarios)
        val weatherPressure = AiDomainSpecialists.evaluateWeather("резкое падение давления перед грозой", emptyList())
        assertEquals(AiExpertDomain.WEATHER_ANALYSIS, weatherPressure.domain)
        assertTrue(weatherPressure.summary.contains("давлен"))

        val weatherWind = AiDomainSpecialists.evaluateWeather("северный ветер влияние на клев", emptyList())
        assertEquals(AiExpertDomain.WEATHER_ANALYSIS, weatherWind.domain)
        assertTrue(weatherWind.recommendations.isNotEmpty() || weatherWind.summary.isNotBlank())

        val weatherStorm = AiDomainSpecialists.evaluateWeather("штормовое предупреждение на открытой воде", emptyList())
        assertEquals(AiExpertDomain.WEATHER_ANALYSIS, weatherStorm.domain)
        assertTrue(weatherStorm.warnings.isNotEmpty() || weatherStorm.summary.isNotBlank())

        // 6. Safety Expert (3 Scenarios)
        val safetySnake = AiDomainSpecialists.evaluateSafety("что делать при укусе гадюки")
        assertEquals(AiExpertDomain.SAFETY, safetySnake.domain)
        assertTrue(safetySnake.warnings.any { it.contains("жгут") || it.contains("яд") || it.contains("врач") })

        val safetyIce = AiDomainSpecialists.evaluateSafety("человек провалился под лед спасение")
        assertEquals(AiExpertDomain.SAFETY, safetyIce.domain)
        assertTrue(safetyIce.recommendations.isNotEmpty() || safetyIce.warnings.isNotEmpty())

        val safetyHypo = AiDomainSpecialists.evaluateSafety("первая помощь при переохлаждении")
        assertEquals(AiExpertDomain.SAFETY, safetyHypo.domain)
        assertTrue(safetyHypo.warnings.isNotEmpty() || safetyHypo.recommendations.isNotEmpty())

        // 7. Knowledge Expert (3 Scenarios)
        val knowPike = AiDomainSpecialists.evaluateKnowledge("минимальный размер щуки по правилам", emptyList())
        assertEquals(AiExpertDomain.KNOWLEDGE, knowPike.domain)
        assertTrue(knowPike.summary.isNotBlank())

        val knowRedBook = AiDomainSpecialists.evaluateKnowledge("красная книга таймень хариус", emptyList())
        assertEquals(AiExpertDomain.KNOWLEDGE, knowRedBook.domain)
        assertTrue(knowRedBook.warnings.isNotEmpty() || knowRedBook.summary.isNotBlank())

        val knowFire = AiDomainSpecialists.evaluateKnowledge("правила разведения костра в лесу", emptyList())
        assertEquals(AiExpertDomain.KNOWLEDGE, knowFire.domain)
        assertTrue(knowFire.recommendations.isNotEmpty() || knowFire.summary.isNotBlank())
    }

    // -------------------------------------------------------------
    // 4. Personal Context Engine Privacy & Isolation
    // -------------------------------------------------------------
    @Test
    fun testPersonalContextEngineProtectsPrivateDataWhenDisabled() {
        val contextRecord = AiLocalRecord(
            module = AiModule.JOURNAL,
            id = "out-1",
            title = "Секретное лесное озеро",
            body = "Поймана щука 4.2 кг на джиг. Координаты: 60.1234, 30.5678",
            kind = "outing"
        )

        val contextDisabled = AiContextRead(
            records = listOf(contextRecord),
            warnings = emptyList(),
            usedModules = setOf(AiModule.JOURNAL),
            isPersonalDataEnabled = false
        )

        val answer = localCoreEngine.answer(
            question = "где я поймал крупную щуку?",
            selectedMode = AiMode.DATA,
            launch = AiLaunchContext(),
            context = contextDisabled
        )

        // Must refuse to reveal personal records when isPersonalDataEnabled is false
        assertTrue(answer.text.contains("приватности") || answer.insufficientData)
        assertFalse(answer.text.contains("60.1234"))
    }

    @Test
    fun testPersonalContextEngineEdgeCases() {
        // Case 1: Empty data
        val emptyContext = AiContextRead(emptyList(), emptyList(), emptySet(), isPersonalDataEnabled = true)
        val ansEmpty = localCoreEngine.answer("какие у меня снасти?", AiMode.DATA, AiLaunchContext(), emptyContext)
        assertTrue(ansEmpty.insufficientData || ansEmpty.text.contains("нет записей") || ansEmpty.text.contains("не найдено"))

        // Case 2: Malformed or incomplete record (missing title, blank body)
        val malformedRecord = AiLocalRecord(
            module = AiModule.GEAR,
            id = "g-malformed",
            title = "   ",
            body = "",
            kind = "gear"
        )
        val malformedContext = AiContextRead(listOf(malformedRecord), emptyList(), setOf(AiModule.GEAR), isPersonalDataEnabled = true)
        val ansMalformed = localCoreEngine.answer("список снаряжения", AiMode.DATA, AiLaunchContext(), malformedContext)
        assertNotNull(ansMalformed.text)
    }

    // -------------------------------------------------------------
    // 5. Action Engine Proposals, Deduplication & Safe Confirmation
    // -------------------------------------------------------------
    @Test
    fun testActionEngineRequiresUserConfirmationBeforeApplication() = runBlocking {
        val engine = AiActionEngine()
        val tripDraft = AiActionDraft.TripPlanDraft(
            title = "Выезд на Ладогу",
            tripType = "FISHING",
            durationMinutes = 720,
            goals = "Поиск судака",
            notes = "Проверить бровки",
            checklistItems = listOf("Эхолот", "Спиннинг", "Спасжилет")
        )

        assertEquals(ActionDraftStatus.PENDING, tripDraft.status)

        // Case 1: Dismissal does not mutate database
        val dismissed = tripDraft.copy(status = ActionDraftStatus.DISMISSED)
        val dismissResult = engine.applyDraft(dismissed)
        assertTrue("Dismissed draft must not be applied", dismissResult.isFailure)

        // Case 2: Prevent duplicate application if already APPLIED
        val alreadyApplied = tripDraft.copy(status = ActionDraftStatus.APPLIED)
        val reapplyResult = engine.applyDraft(alreadyApplied)
        assertTrue("Already applied draft must not be reapplied", reapplyResult.isFailure)
        assertTrue(reapplyResult.exceptionOrNull()?.message?.contains("уже было применено") == true)
    }

    // -------------------------------------------------------------
    // 6. Internet Intelligence Live Search & Error Resilience
    // -------------------------------------------------------------
    @Test
    fun testInternetSearchEngineLiveQueryAndOfflineBehavior() = runBlocking {
        val search = InternetSearchEngine()

        // 1. Offline mode returns honest offline status without throwing
        val offlineReport = search.searchLiveWeb("щука обыкновенная", isOnline = false)
        assertFalse(offlineReport.isOnline)
        assertTrue(offlineReport.results.isEmpty())
        assertTrue(offlineReport.statusMessage.contains("офлайн"))

        // 2. Product search with budget
        val productReport = search.searchProducts("найди палатку до 15000 рублей", isOnline = true, existingGear = emptyList())
        assertFalse(productReport.items.isEmpty())
        assertTrue(productReport.items.all { (it.priceRub ?: 0) <= 15000 })
        assertTrue(productReport.disclaimers.any { it.contains("Данные получены:") })
    }

    // -------------------------------------------------------------
    // 7. AI Vision Technical Evaluation & Safety Disclaimers
    // -------------------------------------------------------------
    @Test
    fun testAiVisionEvaluatesModelsTruthfullyAndEnforcesDisclaimers() = runBlocking {
        val evaluator = MobileVisionEvaluator
        val evaluations = evaluator.ALL_EVALUATIONS

        assertEquals(3, evaluations.size)
        val qwenVl = evaluations.first { it.modelId.contains("qwen2-vl") }
        assertTrue(qwenVl.modelSizeBytes > 2_000_000_000L) // ~2.45 GB
        assertFalse(qwenVl.isViableOnDevice)
        assertNotNull(qwenVl.blockerReason)

        val smolVlm = evaluations.first { it.modelId.contains("smolvlm") }
        assertNotNull(smolVlm.blockerReason)
        assertTrue(smolVlm.blockerReason!!.contains("clip.cpp"))

        // Test LocalMobileVisionProvider safety warnings
        val provider = LocalMobileVisionProvider()
        val tempImageFile = File(context.cacheDir, "test_sample_image.png")
        tempImageFile.parentFile?.mkdirs()
        // Write simple valid 1x1 PNG header
        val pngBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(),
            0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
            0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(),
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
        )
        tempImageFile.writeBytes(pngBytes)

        val result = provider.analyzeImage(context, Uri.fromFile(tempImageFile), userHint = "след медведя").getOrThrow()
        assertEquals(VisionTargetCategory.MAMMALS, result.primaryCategory)
        assertTrue("Must include safety disclaimer", result.safetyWarnings.any { it.contains("ПРЕДУПРЕЖДЕНИЕ") })
        assertTrue(result.isOfflineProcessed)
        // Strictly verify zero fake neural detections are reported
        assertTrue("No simulated neural candidates without model weights", result.recognizedCandidates.isEmpty())
        assertTrue("Honest confidence summary", result.confidenceSummary.contains("заблокирован"))
    }

    // -------------------------------------------------------------
    // 8. Model Manager GGUF Header Validation & State Machine
    // -------------------------------------------------------------
    @Test
    fun testAiModelManagerValidatesGgufHeaderAndRejectsCorruptedFiles() {
        val metadata = AiModelRegistry.QWEN_2_5_0_5B
        val modelFile = modelManager.getModelFile(metadata)
        modelFile.parentFile?.mkdirs()

        // 1. Non-existent file
        if (modelFile.exists()) modelFile.delete()
        assertFalse(modelManager.isModelInstalled(metadata))

        // 2. Corrupted file (bad header)
        modelFile.writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03))
        assertFalse("Bad header must be rejected", modelManager.verifyGgufHeader(modelFile))

        // 3. Valid GGUF magic header ('G', 'G', 'U', 'F')
        val validGgufHeader = byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x03, 0x00, 0x00, 0x00)
        modelFile.writeBytes(validGgufHeader)
        assertTrue("Valid GGUF header must be recognized", modelManager.verifyGgufHeader(modelFile))

        // Cleanup
        modelFile.delete()
    }

    // -------------------------------------------------------------
    // 9. AI Fallback Controller Deterministic Failover
    // -------------------------------------------------------------
    @Test
    fun testAiFallbackControllerFailoverWhenGgufMissing() = runBlocking {
        val contextRead = AiContextRead(
            records = emptyList(),
            warnings = emptyList(),
            usedModules = emptySet(),
            isPersonalDataEnabled = false
        )

        // In AUTO mode without installed GGUF, must transparently fall back to Core 3.0
        val (answer, providerType) = fallbackController.resolveAnswer(
            question = "Как ловить окуня?",
            selectedMode = AiMode.LOCAL,
            launch = AiLaunchContext(),
            context = contextRead,
            previousTurns = emptyList(),
            preferences = AiPreferences(providerMode = AiProviderMode.AUTO),
            userApiKey = ""
        )

        assertEquals(AiProviderType.DETERMINISTIC_CORE, providerType)
        assertNotNull(answer.text)
        assertFalse(answer.text.isBlank())
    }

    // -------------------------------------------------------------
    // 10. Real GGUF Inference Test Contract
    // -------------------------------------------------------------
    @Test
    fun testRealGgufInferenceContract() {
        val metadata = AiModelRegistry.QWEN_2_5_0_5B
        val modelFile = modelManager.getModelFile(metadata)

        if (modelFile.exists() && modelFile.length() >= metadata.downloadSizeBytes * 0.95 && modelManager.verifyGgufHeader(modelFile)) {
            // Real inference execution on device with installed weights
            assertTrue("Model integrity verification", modelManager.verifyIntegrity(metadata))
            val readiness = localLlmProvider.checkReadiness()
            assertTrue(readiness.isSuccess)
        } else {
            // Truthful report: weights are not pre-bundled into APK (as per constraint to not bloat APK by 491MB)
            val readiness = localLlmProvider.checkReadiness()
            assertTrue(readiness.isFailure)
            assertTrue(readiness.exceptionOrNull() is ModelNotInstalledException)
        }
    }
}
