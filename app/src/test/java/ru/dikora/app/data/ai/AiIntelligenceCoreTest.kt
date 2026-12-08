package ru.dikora.app.data.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
}
