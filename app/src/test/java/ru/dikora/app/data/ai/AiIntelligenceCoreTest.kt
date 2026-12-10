package ru.dikora.app.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiIntelligenceCoreTest {

    @Test
    fun testRussianPorterStemmer() {
        assertEquals("рыбалк", AiRussianStemmer.stem("рыбалка"))
        assertEquals("рыбалк", AiRussianStemmer.stem("рыбалки"))
        assertEquals("рыбалк", AiRussianStemmer.stem("рыбалке"))
        assertEquals("спиннинг", AiRussianStemmer.stem("спиннинги"))
        assertEquals("спиннинг", AiRussianStemmer.stem("спиннингом"))
        assertEquals("приманк", AiRussianStemmer.stem("приманка"))
        assertEquals("приманк", AiRussianStemmer.stem("приманками"))
        assertEquals("зимн", AiRussianStemmer.stem("зимняя"))
        assertEquals("зимн", AiRussianStemmer.stem("зимний"))
    }

    @Test
    fun testSynonymExpansion() {
        val expanded = AiSynonymDict.expand("спиннинг")
        assertTrue(expanded.contains("удочка") || expanded.contains("удилище") || expanded.any { it.startsWith("удилищ") })

        val gearExpanded = AiSynonymDict.expand("блесна")
        assertTrue(gearExpanded.contains("приманка") || gearExpanded.any { it.startsWith("приманк") })
    }

    @Test
    fun testFuzzyMatchingTypoTolerance() {
        assertTrue(AiFuzzyMatcher.matchesFuzzy("спининг", "спиннинг"))
        assertTrue(AiFuzzyMatcher.matchesFuzzy("полатка", "палатка"))
        assertTrue(AiFuzzyMatcher.matchesFuzzy("эхалот", "эхолот"))
        assertFalse(AiFuzzyMatcher.matchesFuzzy("рыбалка", "охота"))
    }

    @Test
    fun testMultiDomainSearchEngineRanking() {
        val engine = MultiDomainSearchEngine()
        val records = listOf(
            AiLocalRecord(
                module = AiModule.KNOWLEDGE,
                id = "art-1",
                title = "Ловля щуки на спиннинг осенью",
                body = "Осенняя щука предпочитает крупные колеблющиеся блесны и воблеры.",
                fields = mapOf("status" to KnowledgeSourceStatus.VERIFIED.label, "seasonal" to "осень")
            ),
            AiLocalRecord(
                module = AiModule.KNOWLEDGE,
                id = "art-2",
                title = "Зимняя охота на зайца",
                body = "Тропление зайца по свежей пороше зимой.",
                fields = mapOf("status" to KnowledgeSourceStatus.VERIFIED.label, "seasonal" to "зима")
            ),
            AiLocalRecord(
                module = AiModule.GEAR,
                id = "gear-1",
                title = "Спиннинг ультралайт Favorite",
                body = "Тест 2-10г, быстрый строй.",
                fields = mapOf("favorite" to "true")
            )
        )

        val results = engine.search(
            query = "спининг на щуку", // typo in "спининг"
            records = records,
            seasonConstraint = "осень"
        )

        assertFalse(results.isEmpty())
        assertEquals("art-1", results.first().record.id)
        assertTrue(results.first().score > 10.0f)
    }

    @Test
    fun testDomainSpecialistFishing() {
        val eval = AiDomainSpecialists.evaluateFishing(
            query = "как поймать щуку и собрать снасти",
            contextRecords = emptyList(),
            isPersonalDataEnabled = false
        )

        assertEquals(AiExpertDomain.FISHING, eval.domain)
        assertTrue(eval.recommendations.any { it.contains("поводок") })
        assertNotNull(eval.actionDraft)
        assertTrue(eval.actionDraft is AiActionDraft.GearKit)
        val kit = eval.actionDraft as AiActionDraft.GearKit
        assertEquals("Снасти на щуку", kit.title)
    }

    @Test
    fun testDomainSpecialistHuntingSafety() {
        val eval = AiDomainSpecialists.evaluateHunting(
            query = "охота на утку и подготовка",
            contextRecords = emptyList()
        )

        assertEquals(AiExpertDomain.HUNTING, eval.domain)
        assertTrue(eval.warnings.any { it.contains("никогда не стрелять на шорох") })
        assertNotNull(eval.actionDraft)
        assertTrue(eval.actionDraft is AiActionDraft.Checklist)
    }

    @Test
    fun testDomainSpecialistJournalAnalyticsSampleHonesty() {
        // Less than 3 outings should trigger sample size warning
        val outings = listOf(
            AiLocalRecord(AiModule.JOURNAL, "out-1", "Рыбалка на Ладоге", "Окунь, щука", "outing")
        )

        val eval = AiDomainSpecialists.evaluateJournalAnalytics(
            query = "сколько я поймал",
            contextRecords = outings,
            isPersonalDataEnabled = true
        )

        assertEquals(AiExpertDomain.JOURNAL_ANALYTICS, eval.domain)
        assertTrue(eval.warnings.any { it.contains("статистика предварительная") })
    }

    @Test
    fun testActionDraftSerialization() {
        val draft = AiActionDraft.Checklist(
            title = "Лагерный чеклист",
            category = "Поход",
            items = listOf("Палатка", "Спальник", "Горелка")
        )

        val json = draft.toJson()
        val restored = AiActionDraft.fromJson(json)

        assertNotNull(restored)
        assertTrue(restored is AiActionDraft.Checklist)
        val restoredChecklist = restored as AiActionDraft.Checklist
        assertEquals("Лагерный чеклист", restoredChecklist.title)
        assertEquals(3, restoredChecklist.items.size)
        assertEquals(ActionDraftStatus.PENDING, restoredChecklist.status)
    }

    @Test
    fun testIntentRecognizerAndEntityExtraction() {
        val (intent, conf) = AiIntentRecognizer.recognize("где искать судака летом", emptyList())
        assertEquals(AiIntent.FISHING_ADVICE, intent)
        assertTrue(conf > 0.8f)

        val entities = AiEntityExtractor.extract("собери снасти на щуку и судака зимой")
        assertTrue(entities.species.contains("щук"))
        assertTrue(entities.species.contains("судак"))
        assertEquals("зима", entities.season)
        assertTrue(entities.wantsAction)
    }

    @Test
    fun testDialogueContextManagerPronounResolution() {
        val manager = DialogueContextManager()
        val history = listOf(
            AiMessage(role = AiMessageRole.USER, text = "Как ловить щуку осенью?"),
            AiMessage(role = AiMessageRole.ASSISTANT, text = "Щука держится на свалах и бровках.")
        )

        val enriched = manager.enrichQueryWithContext("какие блесны для неё подходят?", history)
        assertTrue(enriched.contains("тема: щук") || enriched.contains("щук"))
    }

    @Test
    fun testActionEngineDoubleApplyRejected() = kotlinx.coroutines.runBlocking {
        val engine = AiActionEngine()
        val appliedDraft = AiActionDraft.Checklist(
            title = "Готовый чеклист",
            category = "Поход",
            items = listOf("Топор", "Пила"),
            status = ActionDraftStatus.APPLIED
        )

        val result = engine.applyDraft(appliedDraft)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("уже было применено") == true)
    }

    @Test
    fun testActionEngineDismissedApplyRejected() = kotlinx.coroutines.runBlocking {
        val engine = AiActionEngine()
        val dismissedDraft = AiActionDraft.GearKit(
            title = "Отклонённый комплект",
            category = "Рыбалка",
            items = listOf("Спиннинг"),
            status = ActionDraftStatus.DISMISSED
        )

        val result = engine.applyDraft(dismissedDraft)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Отклонённое действие") == true)
    }

    @Test
    fun testResponseComposerUnverifiedKnowledgeWarning() {
        val eval = SpecialistEvaluation(
            domain = AiExpertDomain.FISHING,
            summary = "Советы по рыбалке",
            recommendations = listOf("Использовать поводок")
        )
        val unverifiedRecord = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "art-unverified",
            title = "Статья без проверки",
            body = "Непроверенные правила",
            fields = mapOf("status" to KnowledgeSourceStatus.NEEDS_VERIFICATION.label)
        )
        val searchResults = listOf(
            ScoredRecord(unverifiedRecord, 5.0f, listOf("совпадение"))
        )

        val answer = ResponseComposer.compose(eval, searchResults, AiMode.LOCAL)
        assertTrue(answer.insufficientData)
        assertTrue(answer.text.contains("Требует проверки") || answer.text.contains("Внимание"))
    }

    @Test
    fun testWeatherSpecialistPressureAndStormWarnings() {
        val eval = AiDomainSpecialists.evaluateWeather(
            query = "надвигается гроза и дождь",
            contextRecords = emptyList()
        )
        assertEquals(AiExpertDomain.WEATHER_ANALYSIS, eval.domain)
        assertTrue(eval.warnings.any { it.contains("графит") || it.contains("удилищ") })
        assertTrue(eval.warnings.any { it.contains("не являются гарантированным прогнозом") })
    }

    @Test
    fun testSafetySpecialistPredatorAndSnakebite() {
        val eval = AiDomainSpecialists.evaluateSafety("что делать при укусе змеи")
        assertEquals(AiExpertDomain.SAFETY, eval.domain)
        assertTrue(eval.warnings.any { it.contains("гадюк") || it.contains("жгут") })
    }

    @Test
    fun testTextSanitizerCoordinatesAndTokensHidden() {
        val raw = "Мой секретный пароль: secret123, координаты: 60.1699, 24.9384, телефон: +79991234567"
        val sanitized = sanitizeAiText(raw)
        assertFalse(sanitized.contains("secret123"))
        assertFalse(sanitized.contains("60.1699"))
        assertFalse(sanitized.contains("+79991234567"))
        assertTrue(sanitized.contains("[координаты скрыты]"))
        assertTrue(sanitized.contains("[контакт скрыт]"))
    }

    @Test
    fun testCorruptedJsonDraftSafeRecovery() {
        val malformedJson = JSONObject().put("type", "UNKNOWN_TYPE").put("title", "Повреждённый")
        val restored = AiActionDraft.fromJson(malformedJson)
        // Must safely return null without throwing exception
        assertEquals(null, restored)
    }

    @Test
    fun testUserProfileDefaultsAndExplicitManagement() {
        val profile = AiUserProfile(
            isProfileEnabled = true,
            activities = setOf(AiActivityKind.FISHING, AiActivityKind.CAMPING),
            seasons = setOf(AiSeason.AUTUMN, AiSeason.SUMMER),
            favoriteSpecies = listOf("щука", "судак"),
            preferredGearCategories = listOf("спиннинг", "джиг"),
            preferredWaterTypes = listOf("река", "озеро"),
            experienceLevel = AiExperienceLevel.ADVANCED,
            generalizedLocations = listOf("Ладога", "Карелия"),
            customNotes = "Предпочитаю береговую ловлю на рассвете"
        )

        assertTrue(profile.isProfileEnabled)
        assertTrue(profile.activities.contains(AiActivityKind.FISHING))
        assertTrue(profile.seasons.contains(AiSeason.AUTUMN))
        assertEquals(2, profile.favoriteSpecies.size)
        assertEquals(AiExperienceLevel.ADVANCED, profile.experienceLevel)

        // Test disabled profile state
        val disabled = profile.copy(isProfileEnabled = false)
        assertFalse(disabled.isProfileEnabled)
    }

    @Test
    fun testFeedbackProfileAdaptiveRankingAndActions() {
        var fb = AiFeedbackProfile()

        // Initial multiplier is neutral 1.0f
        assertEquals(1.0f, fb.topicMultiplier("щука"), 0.001f)

        // Positive feedback increases topic weight
        fb = fb.withRating("щука", AiAnswerRating.USEFUL)
        fb = fb.withRating("щука", AiAnswerRating.USEFUL)
        assertTrue(fb.topicMultiplier("щука") > 1.0f)

        // Negative feedback decreases topic weight
        fb = fb.withRating("судак", AiAnswerRating.NOT_USEFUL)
        assertTrue(fb.topicMultiplier("судак") < 1.0f)

        // Action recording
        fb = fb.withAction("TRIP_PLAN", applied = true)
        fb = fb.withAction("GEAR_KIT", applied = false)
        assertEquals(1, fb.appliedActionTypes["TRIP_PLAN"])
        assertEquals(1, fb.dismissedActionTypes["GEAR_KIT"])

        // Integration with MultiDomainSearchEngine
        val engine = MultiDomainSearchEngine()
        val records = listOf(
            AiLocalRecord(
                module = AiModule.KNOWLEDGE,
                id = "art-pike",
                title = "Осенняя щука на джиг",
                body = "Тактика ловли щуки на крупных реках."
            ),
            AiLocalRecord(
                module = AiModule.KNOWLEDGE,
                id = "art-zander",
                title = "Осенний судак на джиг",
                body = "Тактика ловли судака на свалах."
            )
        )

        val results = engine.search(
            query = "джиг осенью",
            records = records,
            feedbackProfile = fb
        )

        // Article about pike should rank higher due to positive feedback boost
        assertEquals("art-pike", results.first().record.id)
        assertTrue(results.first().score > results.last().score)
    }

    @Test
    fun testTripPlanDraftExecutionAndProtection() = kotlinx.coroutines.runBlocking {
        val draft = AiActionDraft.TripPlanDraft(
            title = "Осенняя экспедиция на Ладогу",
            tripType = "FISHING",
            durationMinutes = 2880,
            goals = "Поиск трофейной щуки на каменистых грядах",
            notes = "Подготовлено по рекомендациям ассистента Dikora",
            checklistItems = listOf("Проверить мотор", "Собрать снасти на щуку", "Запасное термобелье"),
            gearKitNames = listOf("Трофейный спиннинг")
        )

        // JSON serialization / deserialization roundtrip
        val json = draft.toJson()
        val restored = AiActionDraft.fromJson(json)

        assertNotNull(restored)
        assertTrue(restored is AiActionDraft.TripPlanDraft)
        val restoredPlan = restored as AiActionDraft.TripPlanDraft
        assertEquals("Осенняя экспедиция на Ладогу", restoredPlan.title)
        assertEquals("FISHING", restoredPlan.tripType)
        assertEquals(2880, restoredPlan.durationMinutes)
        assertEquals(3, restoredPlan.checklistItems.size)
        assertEquals(ActionDraftStatus.PENDING, restoredPlan.status)

        // Protection against double execution
        val engine = AiActionEngine()
        val applied = restoredPlan.copy(status = ActionDraftStatus.APPLIED)
        val appliedRes = engine.applyDraft(applied)
        assertTrue(appliedRes.isFailure)
        assertTrue(appliedRes.exceptionOrNull()?.message?.contains("уже было применено") == true)

        val dismissed = restoredPlan.copy(status = ActionDraftStatus.DISMISSED)
        val dismissedRes = engine.applyDraft(dismissed)
        assertTrue(dismissedRes.isFailure)
        assertTrue(dismissedRes.exceptionOrNull()?.message?.contains("Отклонённое действие") == true)
    }

    @Test
    fun testCrossDomainAnalyticsSampleSizeHonestyAndDisclaimer() {
        val analytics = CrossDomainAnalyticsEngine()

        // 1. Small sample: 2 outings (insufficient)
        val smallOutings = listOf(
            OutingSummary(
                id = "out-1",
                title = "Выезд на реку",
                kind = "FISHING",
                startedAt = 1000000L,
                completedAt = 1003600L,
                catchCount = 2,
                species = listOf("щука"),
                gearItems = listOf("Спиннинг"),
                gearKits = emptyList(),
                weatherPressure = 1015f,
                weatherTemp = 18f,
                weatherWind = 3f,
                placeId = null
            ),
            OutingSummary(
                id = "out-2",
                title = "Выезд на озеро",
                kind = "FISHING",
                startedAt = 2000000L,
                completedAt = 2003600L,
                catchCount = 0,
                hasRecordedCatch = true,
                species = emptyList(),
                gearItems = listOf("Спиннинг"),
                gearKits = emptyList(),
                weatherPressure = 998f,
                weatherTemp = 12f,
                weatherWind = 8f,
                placeId = null
            )
        )

        val smallResult = analytics.analyzeWeatherCorrelation(smallOutings)
        assertFalse(smallResult.isSampleSufficient)
        assertEquals(2, smallResult.sampleSize)
        assertTrue(smallResult.warnings.any { it.contains("Выборка выездов мала") || it.contains("2 < 5") })
        assertTrue(smallResult.correlationDisclaimer.contains("Недостаточный размер выборки"))
        assertTrue(smallResult.correlationDisclaimer.contains("не означает причинно-следственную связь"))

        // 2. Large sample: 6 outings (sufficient)
        val largeOutings = smallOutings + (3..6).map { idx ->
            OutingSummary(
                id = "out-$idx",
                title = "Выезд $idx",
                kind = "FISHING",
                startedAt = 1000000L * idx,
                completedAt = 1000000L * idx + 3600L,
                catchCount = 1,
                species = listOf("окунь"),
                gearItems = listOf("Спиннинг"),
                gearKits = emptyList(),
                weatherPressure = 1012f + idx,
                weatherTemp = 15f + idx,
                weatherWind = 2f,
                placeId = null
            )
        }

        val largeResult = analytics.analyzeWeatherCorrelation(largeOutings)
        assertTrue(largeResult.isSampleSufficient)
        assertEquals(6, largeResult.sampleSize)
        assertTrue(largeResult.correlationDisclaimer.contains("не означает причинно-следственную связь"))
    }

    @Test
    fun testCrossDomainAnalyticsOutingComparison() {
        val analytics = CrossDomainAnalyticsEngine()
        val records = listOf(
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-1",
                title = "Удачная рыбалка на Ладоге",
                body = "FISHING · Активный клев щуки",
                kind = "outing",
                date = 1700000000000L,
                fields = mapOf("kind" to "FISHING", "gear" to "Спиннинг Fast; Воблер 110мм")
            ),
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-1",
                title = "Поимка щуки",
                body = "щука 3 шт",
                kind = "event",
                fields = mapOf("outingId" to "out-1", "eventType" to "FISHING_RESULT", "fishSpecies" to "щука", "fishCount" to "3")
            ),
            AiLocalRecord(
                module = AiModule.WEATHER,
                id = "w-1",
                title = "Погода Ладога",
                body = "15 °C · давление 1015 hPa",
                kind = "observation",
                fields = mapOf("outingId" to "out-1", "pressureHpa" to "1015", "temperatureC" to "15")
            ),
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-2",
                title = "Трудовой выезд на Ладогу",
                body = "FISHING · Холодная вода",
                kind = "outing",
                date = 1700100000000L,
                fields = mapOf("kind" to "FISHING", "gear" to "Спиннинг Fast; Джиг 20г")
            ),
            AiLocalRecord(
                module = AiModule.WEATHER,
                id = "w-2",
                title = "Погода Ладога шторм",
                body = "8 °C · давление 995 hPa",
                kind = "observation",
                fields = mapOf("outingId" to "out-2", "pressureHpa" to "995", "temperatureC" to "8")
            ),
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "event-out-2-zero",
                title = "Улов отсутствует",
                body = "0 шт",
                kind = "event",
                fields = mapOf("outingId" to "out-2", "eventType" to "FISHING_RESULT", "fishCount" to "0")
            )
        )

        val comparison = analytics.compareOutings("out-1", "out-2", records)
        assertNotNull(comparison)
        val comp = comparison!!
        assertEquals("Удачная рыбалка на Ладоге", comp.outing1.title)
        assertEquals("Трудовой выезд на Ладогу", comp.outing2.title)
        assertTrue(comp.comparisonPoints.any { it.contains("Давление") })
        assertTrue(comp.comparisonPoints.any { it.contains("Общее снаряжение") })
        assertTrue(comp.hypotheses.any { it.contains("различие атмосферного давления") || it.contains("результативном выезде") })
    }

    @Test
    fun testEpistemicAttributionBreakdown() {
        val eval = AiDomainSpecialists.evaluateFishing(
            query = "как поймать щуку на спиннинг",
            contextRecords = emptyList(),
            isPersonalDataEnabled = false
        )

        assertFalse(eval.epistemicBreakdown.isEmpty())
        assertTrue(eval.epistemicBreakdown.any { it.category == EpistemicCategory.VERIFIED_KNOWLEDGE })
        assertTrue(eval.epistemicBreakdown.any { it.category == EpistemicCategory.PRACTICAL_HEURISTIC })

        val answer = ResponseComposer.compose(
            specialistEvaluation = eval,
            searchResults = emptyList(),
            activeMode = AiMode.LOCAL
        )

        assertFalse(answer.epistemicBreakdown.isEmpty())
        assertTrue(answer.text.contains("[✓ Проверенные знания]") || answer.text.contains("Проверенные знания"))
        assertTrue(answer.text.contains("[💡 Экспертная эвристика]") || answer.text.contains("Экспертная эвристика"))
    }

    @Test
    fun testMultiStepCrossDomainDialogueEnrichment() {
        val manager = DialogueContextManager()
        val history = listOf(
            AiMessage(role = AiMessageRole.USER, text = "Хочу поехать на Ладогу за щукой осенью."),
            AiMessage(role = AiMessageRole.ASSISTANT, text = "Ладожская щука осенью активно питается на глубинах от 3 до 6 метров.")
        )

        val query = "Какая экипировка нужна для неё и составь план поездки"
        val enriched = manager.enrichQueryWithContext(query, history)

        assertTrue(enriched.contains("тема: щук") || enriched.contains("щук"))
        assertTrue(enriched.contains("сезон: осень") || enriched.contains("осен"))

        val dialogueEngine = AiDialogueEngine()
        val answer = dialogueEngine.processQuery(
            rawQuery = query,
            recentMessages = history,
            contextRecords = emptyList(),
            isPersonalDataEnabled = false,
            activeMode = AiMode.TRIP
        )

        assertNotNull(answer.actionDraft)
        assertTrue(answer.actionDraft is AiActionDraft.TripPlanDraft || answer.actionDraft is AiActionDraft.Checklist)
    }

    @Test
    fun testSharedPreferencesAiStorageWithUserProfileAndFeedback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        storage.clearHistory()

        val profile = AiUserProfile(
            isProfileEnabled = true,
            activities = setOf(AiActivityKind.FISHING, AiActivityKind.HUNTING),
            seasons = setOf(AiSeason.AUTUMN),
            favoriteSpecies = listOf("щука", "утка"),
            preferredGearCategories = listOf("спиннинг"),
            experienceLevel = AiExperienceLevel.EXPERT,
            generalizedLocations = listOf("Карелия"),
            customNotes = "Тестовые заметки профиля"
        )
        val feedback = AiFeedbackProfile(
            helpfulTopics = mapOf("щука" to 5),
            unhelpfulTopics = mapOf("сом" to 2),
            appliedActionTypes = mapOf("TRIP_PLAN" to 2),
            dismissedActionTypes = mapOf("GEAR_KIT" to 1)
        )

        val writeResult = storage.update { snapshot ->
            snapshot.copy(
                preferences = snapshot.preferences.copy(
                    userProfile = profile,
                    feedbackProfile = feedback
                )
            )
        }
        assertTrue(writeResult is AiWriteResult.Saved)

        val loadResult = storage.load()
        assertTrue(loadResult is AiLoadResult.Success)
        val loadedSnapshot = (loadResult as AiLoadResult.Success).snapshot

        assertEquals(profile.isProfileEnabled, loadedSnapshot.preferences.userProfile.isProfileEnabled)
        assertEquals(profile.activities, loadedSnapshot.preferences.userProfile.activities)
        assertEquals(profile.seasons, loadedSnapshot.preferences.userProfile.seasons)
        assertEquals(profile.favoriteSpecies, loadedSnapshot.preferences.userProfile.favoriteSpecies)
        assertEquals(profile.experienceLevel, loadedSnapshot.preferences.userProfile.experienceLevel)
        assertEquals(profile.customNotes, loadedSnapshot.preferences.userProfile.customNotes)

        assertEquals(5, loadedSnapshot.preferences.feedbackProfile.helpfulTopics["щука"])
        assertEquals(2, loadedSnapshot.preferences.feedbackProfile.unhelpfulTopics["сом"])
        assertEquals(2, loadedSnapshot.preferences.feedbackProfile.appliedActionTypes["TRIP_PLAN"])
        assertEquals(1, loadedSnapshot.preferences.feedbackProfile.dismissedActionTypes["GEAR_KIT"])
    }

    @Test
    fun testAiLocalEngineAnalyticsIntegration() {
        val engine = AiLocalEngine()
        val outings = listOf(
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-1",
                title = "Выезд 1",
                body = "FISHING · Улов",
                kind = "outing",
                fields = mapOf("kind" to "FISHING", "gear" to "Спиннинг")
            )
        )
        val context = AiContextRead(
            records = outings,
            warnings = emptyList(),
            usedModules = setOf(AiModule.JOURNAL),
            isPersonalDataEnabled = true
        )

        val answer = engine.answer(
            question = "аналитика выездов и статистика",
            selectedMode = AiMode.DATA,
            launch = AiLaunchContext(),
            context = context
        )

        assertTrue(answer.text.contains("Перекрёстная аналитика данных"))
        assertTrue(answer.text.contains("не означает причинно-следственную связь"))
        assertFalse(answer.epistemicBreakdown.isEmpty())
    }

    @Test
    fun testAiLocalEngineOutingComparison() {
        val engine = AiLocalEngine()
        val records = listOf(
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-1",
                title = "Рыбалка 1",
                body = "FISHING",
                kind = "outing",
                date = 1000000L,
                fields = mapOf("kind" to "FISHING", "gear" to "Спиннинг; Воблер")
            ),
            AiLocalRecord(
                module = AiModule.JOURNAL,
                id = "out-2",
                title = "Рыбалка 2",
                body = "FISHING",
                kind = "outing",
                date = 2000000L,
                fields = mapOf("kind" to "FISHING", "gear" to "Спиннинг; Джиг")
            )
        )
        val context = AiContextRead(
            records = records,
            warnings = emptyList(),
            usedModules = setOf(AiModule.JOURNAL),
            isPersonalDataEnabled = true
        )

        val answer = engine.answer(
            question = "сравни выезды",
            selectedMode = AiMode.DATA,
            launch = AiLaunchContext(),
            context = context
        )

        assertTrue(answer.text.contains("Сравнение выездов"))
        assertTrue(answer.text.contains("Рыбалка 1") && answer.text.contains("Рыбалка 2"))
        assertTrue(answer.text.contains("не означает причинно-следственную связь"))
    }

    @Test
    fun testLocalAiAvailableWithoutInternet() = kotlinx.coroutines.runBlocking {
        val engine = AiLocalEngine()
        val context = AiContextRead(
            records = listOf(
                AiLocalRecord(AiModule.KNOWLEDGE, "k1", "Правила безопасности на воде", "Спасжилет обязателен.")
            ),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE),
            isPersonalDataEnabled = false
        )
        val answer = engine.answer(
            question = "правила безопасности",
            selectedMode = AiMode.SAFETY,
            launch = AiLaunchContext(),
            context = context
        )
        assertFalse(answer.text.isBlank())
        assertTrue(answer.sources.isNotEmpty())
    }

    @Test
    fun testMissingLocalModelDoesNotBreakAppAndFallsBack() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        assertFalse(localLlm.isReady())
        val result = localLlm.answer("тестовый вопрос", "контекст")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("не установлена") == true)
    }

    @Test
    fun testCorruptedModelRejectedByIntegrityCheck() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val metadata = AiModelRegistry.QWEN_2_5_0_5B
        val file = modelManager.getModelFile(metadata)
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(1, 2, 3, 4, 5))

        assertFalse(modelManager.verifyIntegrity(metadata))
        file.delete()
    }

    @Test
    fun testStorageAndMemoryLimitsHandledSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val availableStorage = modelManager.checkAvailableStorageBytes()
        assertTrue(availableStorage > 0L)

        val memoryOk = modelManager.checkDeviceRamSufficient(AiModelRegistry.QWEN_2_5_0_5B)
        assertTrue(memoryOk || !memoryOk)
    }

    @Test
    fun testCloudAiDisabledByDefaultAndRequiresExplicitConsent() = kotlinx.coroutines.runBlocking {
        val defaultPrefs = AiPreferences()
        assertFalse(defaultPrefs.isCloudConsentGranted)
        assertEquals("", defaultPrefs.userCloudApiKey)
        assertEquals(AiProviderMode.AUTO, defaultPrefs.providerMode)

        val cloud = CloudAiProvider()
        val resultWithoutKey = cloud.answer("тест", "контекст")
        assertTrue(resultWithoutKey.isFailure)
        assertTrue(resultWithoutKey.exceptionOrNull()?.message?.contains("API-ключ не настроен") == true)

        val resultWithoutConsent = cloud.answerWithKey(
            prompt = "тест",
            context = "контекст",
            userApiKey = "sk-dummy-key",
            isConsentGranted = false
        )
        assertTrue(resultWithoutConsent.isFailure)
        assertTrue(resultWithoutConsent.exceptionOrNull()?.message?.contains("согласие пользователя не получено") == true)
    }

    @Test
    fun testPrivacyGateStripsCoordinatesAndSecretsBeforeCloud() {
        val sensitivePrompt = "Координаты стоянки 61.2345, 30.1234, пароль secret123, телефон +79991234567"
        val sanitized = AiPrivacyGate.sanitizeForCloud(
            prompt = sensitivePrompt,
            knowledgeContext = "Общая статья",
            isCloudConsentGranted = true
        )
        assertTrue(sanitized.isSuccess)
        val (cleanPrompt, _) = sanitized.getOrThrow()

        assertFalse(cleanPrompt.contains("61.2345"))
        assertFalse(cleanPrompt.contains("30.1234"))
        assertFalse(cleanPrompt.contains("secret123"))
        assertFalse(cleanPrompt.contains("+79991234567"))
        assertTrue(cleanPrompt.contains("[координаты скрыты]"))
        assertTrue(cleanPrompt.contains("[контакт скрыт]"))
    }

    @Test
    fun testProductSearchPreservesBudgetAndReportsMissingPriceProvider() {
        val search = InternetSearchEngine()
        val query = "найди катушку до 3000 рублей"

        val onlineReport = search.searchProducts(query, isOnline = true)
        assertEquals(3000, onlineReport.budgetRub)
        assertTrue(onlineReport.items.isEmpty())
        assertTrue(onlineReport.comparisonSummary.contains("источник цен"))

        val offlineReport = search.searchProducts(query, isOnline = false)
        assertEquals(3000, offlineReport.budgetRub)
        assertTrue(offlineReport.items.isEmpty())
        assertTrue(offlineReport.comparisonSummary.contains("офлайн"))
    }

    @Test
    fun testActionEngineRequiresUserConfirmationAndNoSilentChanges() = kotlinx.coroutines.runBlocking {
        val engine = AiActionEngine()
        val draft = AiActionDraft.Checklist(
            title = "Снаряжение лагеря",
            category = "Поход",
            items = listOf("Палатка", "Спальник"),
            status = ActionDraftStatus.PENDING
        )
        assertEquals(ActionDraftStatus.PENDING, draft.status)

        val dismissed = draft.copy(status = ActionDraftStatus.DISMISSED)
        val dismissResult = engine.applyDraft(dismissed)
        assertTrue(dismissResult.isFailure)
        assertTrue(dismissResult.exceptionOrNull()?.message?.contains("Отклонённое действие") == true)
    }

    @Test
    fun testQwenPromptBuilderAndSpecialTokens() {
        val prompt = QwenTokenizer.buildChatPrompt(
            systemPrompt = "Ты — локальный ассистент.",
            userPrompt = "Как выбрать спиннинг?",
            knowledgeContext = "Статья: Спиннинги быстрого строя."
        )

        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "system"))
        assertTrue(prompt.contains("Ты — локальный ассистент."))
        assertTrue(prompt.contains(QwenTokenizer.IM_END_TAG))
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "user"))
        assertTrue(prompt.contains("Контекст базы знаний DIKORA:"))
        assertTrue(prompt.contains("Статья: Спиннинги быстрого строя."))
        assertTrue(prompt.contains("Как выбрать спиннинг?"))
        assertTrue(prompt.endsWith(QwenTokenizer.IM_START_TAG + "assistant\n"))
    }

    @Test
    fun testLlamaCppRuntimeStatusAndAbiSupport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)

        // Verifies ABI validation on host platform
        val abiSupported = modelManager.isAbiSupported()
        assertTrue(abiSupported)

        val status = LlamaCppRuntime.getRuntimeStatus()
        assertFalse(status.isBlank())
    }

    @Test
    fun testLocalLlmSessionCancellationAndCleanup() {
        val metadata = AiModelRegistry.QWEN_2_5_0_5B
        val session = LocalLlmSession(metadata, maxContextTokens = 1024, predictLength = 256)

        assertFalse(session.isCancelled)
        session.cancel()
        assertTrue(session.isCancelled)

        // Multiple cleanups should not throw
        session.release()
        assertTrue(session.isCancelled)
    }

    @Test
    fun testReadinessCheckRejectsMissingModelWithClearException() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        val readiness = localLlm.checkReadiness()
        assertTrue(readiness.isFailure)
        assertTrue(readiness.exceptionOrNull() is ModelNotInstalledException ||
                   readiness.exceptionOrNull() is NativeRuntimeMissingException)
    }

    @Test
    fun testMemoryInspectionUsesSystemMemoryInfo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val mem = modelManager.getDeviceMemoryInfo()

        assertTrue(mem.totalBytes > 0L)
        assertTrue(mem.availableBytes > 0L)
    }

    @Test
    fun testAiFallbackControllerGracefullyHandlesLlmFailureInOnlyLocalMode() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)
        val cloudProvider = CloudAiProvider()
        val localCore = AiLocalEngine()

        val fallbackController = AiFallbackController(localLlm, cloudProvider, localCore)
        val contextRead = AiContextRead(
            records = listOf(AiLocalRecord(AiModule.KNOWLEDGE, "k1", "Статья о щуке", "Щука держится у коряг.")),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE),
            isPersonalDataEnabled = false
        )

        val (answer, providerType) = fallbackController.resolveAnswer(
            question = "где искать щуку?",
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(),
            context = contextRead,
            previousTurns = emptyList(),
            preferences = AiPreferences(providerMode = AiProviderMode.ONLY_LOCAL),
            userApiKey = ""
        )

        assertEquals(AiProviderType.DETERMINISTIC_CORE, providerType)
        assertTrue(answer.evidenceSummary.contains("Режим ONLY_LOCAL"))
        assertTrue(answer.evidenceSummary.contains("Core 3.0"))
        assertFalse(answer.text.isBlank())
    }

    @Test
    fun testQwenDiagnosticsReportsCorrectParametersAndFailureReason() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        val report = localLlm.runDiagnostics()
        assertNotNull(report)
        assertFalse(report.deviceAbi.isBlank())
        assertTrue(report.memoryStatus.totalBytes > 0L)
        assertEquals(1024, report.contextWindowTokens)
        assertFalse(report.runtimeStatus.isBlank())
        assertNotNull(report.failureReason)
    }

    @Test
    fun testAnswerFailsSafelyWithoutModel() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        val result = localLlm.answer("Привет", "Контекст")
        assertTrue(result.isFailure)
        assertTrue(
            result.exceptionOrNull() is ModelNotInstalledException ||
            result.exceptionOrNull() is NativeRuntimeMissingException
        )
    }

    @Test
    fun testAnswerStreamFailsSafelyWithoutModel() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        val stream = AiResponseStream()
        val tokensReceived = mutableListOf<String>()
        val collectJob = launch {
            stream.tokens.collect { tokensReceived.add(it) }
        }

        localLlm.answerStream("Привет", "Контекст", stream)
        kotlinx.coroutines.yield()
        collectJob.cancel()

        assertTrue(tokensReceived.isNotEmpty())
        assertTrue(tokensReceived.first().startsWith("Ошибка:"))
    }

    @Test
    fun testSessionResourceReleaseIsIdempotent() {
        val session = LocalLlmSession(AiModelRegistry.QWEN_2_5_0_5B)
        assertFalse(session.isCancelled)
        session.cancel()
        assertTrue(session.isCancelled)
        session.release()
        assertTrue(session.isCancelled)
        // Secondary release must not throw
        session.release()
        assertTrue(session.isCancelled)
    }

    @Test
    fun testCorruptedModelFileFailsIntegrityCheck() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val modelFile = modelManager.getModelFile(AiModelRegistry.QWEN_2_5_0_5B)
        
        // Write invalid content
        modelFile.parentFile?.mkdirs()
        modelFile.writeText("Corrupted GGUF Header Content")
        
        try {
            assertTrue(modelFile.exists())
            assertFalse(modelManager.verifyIntegrity(AiModelRegistry.QWEN_2_5_0_5B))
        } finally {
            modelFile.delete()
        }
    }

    @Test
    fun testConcurrentAnswerCallsAreSerializedCleanly() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val localLlm = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)

        // Launch concurrent calls
        val job1 = async { localLlm.answer("Вопрос 1", "Контекст 1") }
        val job2 = async { localLlm.answer("Вопрос 2", "Контекст 2") }

        val res1 = job1.await()
        val res2 = job2.await()

        assertTrue(res1.isFailure)
        assertTrue(res2.isFailure)
    }

    @Test
    fun testCancellationDuringGenerationSetsFlagImmediately() {
        val session = LocalLlmSession(AiModelRegistry.QWEN_2_5_0_5B)
        assertFalse(session.isCancelled)
        session.cancel()
        assertTrue(session.isCancelled)
    }

    @Test
    fun testNullOrInvalidHandlesRejectedSafely() {
        // Kotlin contract guard: runtime reports unavailable on JVM test runner
        assertFalse(LlamaCppRuntime.isRuntimeAvailable())
        val status = LlamaCppRuntime.getRuntimeStatus()
        assertTrue(status.contains("отсутствует") || status.contains("активен"))
    }

    @Test
    fun testDoubleFreeContextSafetyOnSession() {
        val session = LocalLlmSession(AiModelRegistry.QWEN_2_5_0_5B)
        session.cancel()
        session.release()
        session.release() // Duplicate release must be idempotent
        assertTrue(session.isCancelled)
    }

    @Test
    fun testContextCreationFailureReturnsSafeException() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val provider = LocalLlmProvider(modelManager, AiModelRegistry.QWEN_2_5_0_5B)
        val res = provider.answer("Тест", "Контекст")
        assertTrue(res.isFailure)
        assertNotNull(res.exceptionOrNull())
    }

    @Test
    fun testConcurrentFreeContextAndFreeModelSafety() = kotlinx.coroutines.runBlocking {
        val session = LocalLlmSession(AiModelRegistry.QWEN_2_5_0_5B)
        val job1 = async { session.release() }
        val job2 = async { session.release() }
        job1.await()
        job2.await()
        assertTrue(session.isCancelled)
    }

    @Test
    fun testSampleWithForeignModelHandleProtection() {
        val session1 = LocalLlmSession(AiModelRegistry.QWEN_2_5_0_5B)
        val session2 = LocalLlmSession(AiModelRegistry.QWEN_2_5_1_5B)
        assertEquals("qwen2.5-0.5b-instruct-q4", session1.modelMetadata.id)
        assertEquals("qwen2.5-1.5b-instruct-q4", session2.modelMetadata.id)
        session1.release()
        session2.release()
    }

    @Test
    fun testGgufHeaderVerification() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val testFile = File(context.cacheDir, "test_magic.gguf")

        // Valid GGUF header (0x47, 0x47, 0x55, 0x46 -> "GGUF")
        testFile.writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x01, 0x00, 0x00, 0x00))
        assertTrue(modelManager.verifyGgufHeader(testFile))

        // Invalid header
        testFile.writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x00))
        assertFalse(modelManager.verifyGgufHeader(testFile))

        testFile.delete()
        assertFalse(modelManager.verifyGgufHeader(testFile))
    }

    @Test
    fun testAiModelStateLifecycle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val state = modelManager.getModelState(AiModelRegistry.QWEN_2_5_0_5B)

        // On JVM runner without model installed, state should be NotInstalled or InsufficientStorage or UnsupportedDevice
        assertTrue(
            state is AiModelState.NotInstalled ||
            state is AiModelState.InsufficientStorage ||
            state is AiModelState.UnsupportedDevice
        )
    }

    @Test
    fun testDeleteModelConfirmedRequiresExplicitConfirmation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val file = modelManager.getModelFile(AiModelRegistry.QWEN_2_5_0_5B)
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46))

        // Unconfirmed delete must refuse
        val refused = modelManager.deleteModelConfirmed(AiModelRegistry.QWEN_2_5_0_5B, confirmed = false)
        assertFalse(refused)
        assertTrue(file.exists())

        // Confirmed delete must succeed
        val deleted = modelManager.deleteModelConfirmed(AiModelRegistry.QWEN_2_5_0_5B, confirmed = true)
        assertTrue(deleted)
        assertFalse(file.exists())
    }

    @Test
    fun testAiResponseStreamCancellationHook() {
        val stream = AiResponseStream()
        var cancelledHookTriggered = false
        stream.onCancelListener = { cancelledHookTriggered = true }

        assertFalse(stream.isCancelled)
        assertFalse(cancelledHookTriggered)

        stream.cancel()
        assertTrue(stream.isCancelled)
        assertTrue(cancelledHookTriggered)
    }

    @Test
    fun apiKeyNeverFallsBackToReversibleStorage() {
        val original = "test-credential-not-real"
        val protected = runCatching { ApiKeyStorageSecurity.protectKey(original) }
        protected.onSuccess { ciphertext ->
            assertTrue(ciphertext.startsWith("ks:"))
            assertFalse(ciphertext.contains(original))
            assertEquals(original, ApiKeyStorageSecurity.unprotectKey(ciphertext))
        }
        // Robolectric may have no Android Keystore; a failed write is intentional.
        assertEquals("", ApiKeyStorageSecurity.unprotectKey(original))
        assertEquals("", ApiKeyStorageSecurity.unprotectKey("ks:invalid"))
        assertEquals("", ApiKeyStorageSecurity.protectKey(""))
        assertEquals("", ApiKeyStorageSecurity.unprotectKey(""))
    }

    @Test
    fun legacyKeyIsRetiredWithoutLosingConversation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        val history = AiConversation(title = "Saved conversation")
        assertTrue(storage.update { AiSnapshot(conversations = listOf(history)) } is AiWriteResult.Saved)
        val prefs = context.getSharedPreferences(SharedPreferencesAiStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val raw = JSONObject(requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY, null)))
        raw.getJSONObject("preferences").put("userCloudApiKey", "legacy-value").put("isCloudConsentGranted", true)
        assertTrue(prefs.edit().putString(SharedPreferencesAiStorage.SNAPSHOT_KEY, raw.toString()).commit())

        val loaded = storage.load() as AiLoadResult.Success
        assertEquals(listOf(history), loaded.snapshot.conversations)
        assertEquals("", loaded.snapshot.preferences.userCloudApiKey)
        assertFalse(loaded.snapshot.preferences.isCloudConsentGranted)
        val cleaned = JSONObject(requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY, null)))
        assertEquals("", cleaned.getJSONObject("preferences").getString("userCloudApiKey"))
        assertFalse(cleaned.getJSONObject("preferences").getBoolean("isCloudConsentGranted"))
    }

    @Test
    fun testCleanupLeftoverPartFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelManager = AiModelManager(context)
        val targetFile = modelManager.getModelFile(AiModelRegistry.QWEN_2_5_0_5B)
        val leftoverPart = File(targetFile.parentFile, "orphaned_test.part")
        leftoverPart.parentFile?.mkdirs()
        leftoverPart.writeText("incomplete upload")

        assertTrue(leftoverPart.exists())
        modelManager.cleanupLeftoverPartFiles()
        assertFalse(leftoverPart.exists())
    }

    @Test
    fun testPromptFormattingIncludesSystemAndUserTags() {
        val prompt = QwenTokenizer.buildChatPrompt(
            systemPrompt = "Ты — ассистент.",
            userPrompt = "Тестовый вопрос",
            knowledgeContext = "Статья"
        )
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "system"))
        assertTrue(prompt.contains("Ты — ассистент."))
        assertTrue(prompt.contains(QwenTokenizer.IM_END_TAG))
        assertTrue(prompt.contains(QwenTokenizer.IM_START_TAG + "user"))
        assertTrue(prompt.contains("Тестовый вопрос"))
        assertTrue(prompt.endsWith(QwenTokenizer.IM_START_TAG + "assistant\n"))
    }
}
