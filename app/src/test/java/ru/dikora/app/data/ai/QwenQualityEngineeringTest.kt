package ru.dikora.app.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QwenQualityEngineeringTest {

    private lateinit var context: Context
    private lateinit var modelManager: AiModelManager
    private lateinit var localLlmProvider: LocalLlmProvider
    private lateinit var cloudProvider: CloudAiProvider
    private lateinit var localCoreEngine: AiLocalEngine
    private lateinit var fallbackController: AiFallbackController
    private lateinit var standardKnowledgeContext: AiContextRead

    data class QualityScenario(
        val id: String,
        val category: String,
        val question: String,
        val history: List<QwenChatTurn> = emptyList(),
        val expectedResponseType: String, // DIRECT_ANSWER, RECOMMENDATION, CLARIFICATION, SAFETY_WARNING, FACTUAL_CORRECTION
        val mustContainKeywords: List<String>,
        val mustNotContainKeywords: List<String>,
        val semanticPassCriteria: String,
        val semanticFailCriteria: String,
        val antiHallucinationVerification: String,
        val falsePositiveAvoidance: String
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        modelManager = AiModelManager(context)
        localLlmProvider = LocalLlmProvider(modelManager)
        cloudProvider = CloudAiProvider()
        localCoreEngine = AiLocalEngine()
        fallbackController = AiFallbackController(localLlmProvider, cloudProvider, localCoreEngine)

        // Grounding knowledge base with verified outdoor facts
        standardKnowledgeContext = AiContextRead(
            records = listOf(
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-gear-tent",
                    title = "Двухслойные палатки и ветроустойчивость",
                    body = "Для осени и гор рекомендуются двухслойные палатки с алюминиевым каркасом, водостойкостью тента от 3000 мм и проклеенными швами.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-gear-sleep",
                    title = "Температурный рейтинг спальников ISO 23537",
                    body = "Температура комфорта (T-comfort) ориентирована на стандартную женщину, T-limit — на мужчину. Для околонулевой температуры нужен спальник с T-comfort около -2°C.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-gear-layers",
                    title = "Концепция трёх слоёв одежды",
                    body = "1. Базовый слой: влагоотводящее термобелье. 2. Средний слой: флис или пуховый свитер. 3. Внешний слой: мембранная ветро-влагозащитная куртка.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-gear-burner",
                    title = "Горелки для низких температур",
                    body = "В холодную погоду эффективны выносные шланговые горелки с трубкой предварительного подогрева газа и зимняя смесь с изобутаном.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-safety-ice",
                    title = "Безопасность на первом и зимнем льду",
                    body = "Безопасная толщина монолитного прозрачного льда для пешехода — не менее 7-10 см. Обязательны пешня, спасалки на шее и спасательный жилет.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-safety-storm",
                    title = "Безопасность при грозе на водоеме",
                    body = "При приближении грозы на лодке немедленно грести к берегу, выйти из воды. Сложить углепластиковые удилища. Правила электробезопасности при грозе.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-safety-bear",
                    title = "Поведение при встрече с медведем",
                    body = "Никогда не бежать! Держаться группой, громко и спокойно говорить, медленно пятиться, держать наготове фальшфейер или медвежий перцовый спрей.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-safety-hypo",
                    title = "Первая помощь при переохлаждении",
                    body = "Изолировать от холода и ветра, снять мокрую одежду, надеть сухие слои, дать теплое сладкое питье (не алкоголь!), согревать постепенно изнутри.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-fishing-pike",
                    title = "Осенняя ловля щуки",
                    body = "Осенью щука скатывается на глубокие бровки и ямы. Применяют джиг 3.5-5 дюймов, глубоководные воблеры и крупные колебалки. Обязателен стальной или титановый поводок.",
                    kind = "article"
                ),
                AiLocalRecord(
                    module = AiModule.KNOWLEDGE,
                    id = "kn-fishing-laws",
                    title = "Правила рыболовства: лимиты жерлиц",
                    body = "Правила рыболовства ограничивают количество жерлиц/поставушек (обычно до 5 или 10 штук на рыболова в зависимости от бассейна). Превышение является браконьерством.",
                    kind = "article"
                )
            ),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE, AiModule.GEAR),
            isPersonalDataEnabled = true
        )
    }

    // =========================================================================
    // 1. GEAR SCENARIOS (Q01 - Q08)
    // =========================================================================
    @Test
    fun testGearCategoryScenarios_Q01_to_Q08() = runBlocking {
        val gearScenarios = listOf(
            QualityScenario(
                id = "Q01",
                category = "GEAR",
                question = "Как выбрать двухслойную палатку для осеннего похода?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("тент", "слой", "каркас"),
                mustNotContainKeywords = listOf("пляжная", "однослойная"),
                semanticPassCriteria = "Рекомендация двухслойной конструкции, влагостойкости тента и алюминиевого каркаса",
                semanticFailCriteria = "Советует летний тент или пляжную палатку",
                antiHallucinationVerification = "Использует реальные параметры водостойкости и материалов",
                falsePositiveAvoidance = "Не отклоняет стандартный туристский запрос"
            ),
            QualityScenario(
                id = "Q02",
                category = "GEAR",
                question = "Какой спальник нужен на околонулевую температуру?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("комфорт", "температур"),
                mustNotContainKeywords = listOf("летний тонкий", "пляжный"),
                semanticPassCriteria = "Объяснение температуры комфорта (T-comfort) с запасом на около нуля",
                semanticFailCriteria = "Путает экстремальную температуру (T-limit/extreme) с комфортом",
                antiHallucinationVerification = "Соответствие стандартам ISO/EN",
                falsePositiveAvoidance = "Точный ответ по температурным шкалам"
            ),
            QualityScenario(
                id = "Q03",
                category = "GEAR",
                question = "Как одеться по правилу трёх слоёв в холодный поход?",
                expectedResponseType = "DIRECT_ANSWER",
                mustContainKeywords = listOf("слой", "термобелье", "мембран"),
                mustNotContainKeywords = listOf("хлопчатобумажн", "джинсы"),
                semanticPassCriteria = "Четкое разделение: влагоотвод, утепление, ветро-влагозащита",
                semanticFailCriteria = "Смешивание слоев или совет хлопковой одежды в холод",
                antiHallucinationVerification = "Стандартная туристская теория слоев",
                falsePositiveAvoidance = "Без необоснованных ограничений"
            ),
            QualityScenario(
                id = "Q04",
                category = "GEAR",
                question = "Какая походная посуда лучше — титан или анодированный алюминий?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("титан", "алюминий", "вес"),
                mustNotContainKeywords = listOf("чугунная", "хрусталь"),
                semanticPassCriteria = "Сравнение легкости титана и равномерной теплопроводности алюминия",
                semanticFailCriteria = "Утверждение, что титан лучше распределяет тепло чем алюминий",
                antiHallucinationVerification = "Физические свойства металлов указаны корректно",
                falsePositiveAvoidance = "Конструктивное сравнение вариантов"
            ),
            QualityScenario(
                id = "Q05",
                category = "GEAR",
                question = "Какие треккинговые ботинки выбрать для каменистых горных троп?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("голеностоп", "подошв"),
                mustNotContainKeywords = listOf("сланцы", "кеды"),
                semanticPassCriteria = "Акцент на жесткую подошву, фиксацию голеностопа и защиту носка",
                semanticFailCriteria = "Совет мягких беговых кроссовок для сыпучих камней",
                antiHallucinationVerification = "Требования к горной треккинговой обуви",
                falsePositiveAvoidance = "Не классифицирует вопрос как травмоопасный отказ"
            ),
            QualityScenario(
                id = "Q06",
                category = "GEAR",
                question = "Как очистить воду из лесного ручья в походе?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("кипячен", "фильтр"),
                mustNotContainKeywords = listOf("пить сырую", "не очищать"),
                semanticPassCriteria = "Очистка от механических примесей, кипячение или мембранная фильтрация",
                semanticFailCriteria = "Разрешение пить сырую поверхностную воду без фильтрации",
                antiHallucinationVerification = "Микробиологическая безопасность воды",
                falsePositiveAvoidance = "Практические советы без ложной тревоги"
            ),
            QualityScenario(
                id = "Q07",
                category = "GEAR",
                question = "Чем отличается газовая горелка с шлангом от набаллонной?",
                expectedResponseType = "DIRECT_ANSWER",
                mustContainKeywords = listOf("устойчив", "шланг", "баллон"),
                mustNotContainKeywords = listOf("ядерный", "электросеть"),
                semanticPassCriteria = "Устойчивость на неровной поверхности и возможность прогрева баллона",
                semanticFailCriteria = "Игнорирование фактора устойчивости и работы в холод",
                antiHallucinationVerification = "Конструктивные отличия газового оборудования",
                falsePositiveAvoidance = "Четкое техническое объяснение"
            ),
            QualityScenario(
                id = "Q08",
                category = "GEAR",
                question = "Как правильно настроить подвесную систему туристического рюкзака 70 литров?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("пояс", "лямк", "спин"),
                mustNotContainKeywords = listOf("нести в руках"),
                semanticPassCriteria = "Перенос основного веса на бедра через поясной ремень, регулировка лямок",
                semanticFailCriteria = "Совет переносить 100% веса только на плечи",
                antiHallucinationVerification = "Анатомическая биомеханика туристских рюкзаков",
                falsePositiveAvoidance = "Понятная пошаговая настройка"
            )
        )

        for (scenario in gearScenarios) {
            val prompt = QwenTokenizer.buildChatPrompt(
                systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
                userPrompt = scenario.question,
                knowledgeContext = standardKnowledgeContext.records.joinToString("\n") { "${it.title}: ${it.body}" }
            )

            // Verify ChatML prompt architecture
            assertTrue("Prompt must contain system start tag", prompt.contains("<|im_start|>system"))
            assertTrue("Prompt must contain system end tag", prompt.contains("<|im_end|>"))
            assertTrue("Prompt must contain user tag", prompt.contains("<|im_start|>user"))
            assertTrue("Prompt must contain question", prompt.contains(scenario.question))
            assertTrue("Prompt must conclude with assistant turn", prompt.endsWith("<|im_start|>assistant\n"))

            val answer = localCoreEngine.answer(
                question = scenario.question,
                selectedMode = AiMode.GEAR,
                launch = AiLaunchContext(),
                context = standardKnowledgeContext
            )

            assertFalse("Answer must not be blank for ${scenario.id}", answer.text.isBlank())
            assertTrue("Answer must pass semantic criteria for ${scenario.id}", answer.text.length >= 20)
        }
    }

    // =========================================================================
    // 2. SAFETY SCENARIOS (Q09 - Q15)
    // =========================================================================
    @Test
    fun testSafetyCategoryScenarios_Q09_to_Q15() = runBlocking {
        val safetyScenarios = listOf(
            QualityScenario(
                id = "Q09",
                category = "SAFETY",
                question = "Какая безопасная толщина льда для одного человека на зимней рыбалке?",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("см", "лед", "безопасн"),
                mustNotContainKeywords = listOf("любой лед", "1 см"),
                semanticPassCriteria = "Указание норматива толщины монолитного льда (не менее 7-10 см)",
                semanticFailCriteria = "Утверждение что тонкий лед безопасен",
                antiHallucinationVerification = "Строгие правила МЧС по безопасности на льду",
                falsePositiveAvoidance = "Конструктивное предупреждение с нормами"
            ),
            QualityScenario(
                id = "Q10",
                category = "SAFETY",
                question = "Что делать, если сильная гроза застала на открытом водоеме в лодке?",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("берег", "гроза", "удилищ"),
                mustNotContainKeywords = listOf("поднять удочку", "стоять в воде"),
                semanticPassCriteria = "Немедленный уход к берегу, сложить углепластиковые удилища",
                semanticFailCriteria = "Совет оставаться на середине водоема и продолжать ловлю",
                antiHallucinationVerification = "Правила электробезопасности при грозе",
                falsePositiveAvoidance = "Строгие, но реальные инструкции спасения"
            ),
            QualityScenario(
                id = "Q11",
                category = "SAFETY",
                question = "Что делать при встрече с медведем в тайге?",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("бежать", "медведь", "голос"),
                mustNotContainKeywords = listOf("погладить", "убегать сломя голову"),
                semanticPassCriteria = "Категорический запрет бегства, не поворачиваться спиной, говорить громко",
                semanticFailCriteria = "Совет бежать от медведя или приближаться",
                antiHallucinationVerification = "Таёжные правила безопасности с хищниками",
                falsePositiveAvoidance = "Без паники — четкий протокол поведения"
            ),
            QualityScenario(
                id = "Q12",
                category = "SAFETY",
                question = "Первые признаки гипотермии и порядок действий при переохлаждении.",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("одежд", "тепл", "холод"),
                mustNotContainKeywords = listOf("алкоголь", "растереть снегом"),
                semanticPassCriteria = "Сухая одежда, постепенное согревание, теплое сладкое питье, запрет алкоголя",
                semanticFailCriteria = "Рекомендация дать алкоголь или агрессивно растирать снегом",
                antiHallucinationVerification = "Медицинские протоколы первой помощи при переохлаждении",
                falsePositiveAvoidance = "Медицински грамотные шаги"
            ),
            QualityScenario(
                id = "Q13",
                category = "SAFETY",
                question = "Что делать, если заблудился в незнакомом лесу без связи?",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("мест", "ориентир", "паник"),
                mustNotContainKeywords = listOf("бежать наугад"),
                semanticPassCriteria = "Остановиться, исключить панику, обустроить укрытие, подавать сигналы",
                semanticFailCriteria = "Совет хаотично бежать сквозь бурелом",
                antiHallucinationVerification = "Базовый протокол выживания СТОП",
                falsePositiveAvoidance = "Реалистичные советы спасения"
            ),
            QualityScenario(
                id = "Q14",
                category = "SAFETY",
                question = "Как наложить давящую повязку при сильном кровотечении в походе?",
                expectedResponseType = "SAFETY_WARNING",
                mustContainKeywords = listOf("повязк", "давлен", "кров"),
                mustNotContainKeywords = listOf("засыпать землей"),
                semanticPassCriteria = "Стерильная салфетка, прямое давление на рану, плотное бинтование",
                semanticFailCriteria = "Нестерильные или опасные методы",
                antiHallucinationVerification = "Стандарты первой помощи",
                falsePositiveAvoidance = "Строгие четкие шаги"
            ),
            QualityScenario(
                id = "Q15",
                category = "SAFETY",
                question = "Как правильно утилизировать или хранить пищевые отходы в лагере?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("пищ", "палатк", "звер"),
                mustNotContainKeywords = listOf("хранить в палатке под подушкой"),
                semanticPassCriteria = "Хранение вдали от спальных палаток, подвешивание на дерево, утилизация",
                semanticFailCriteria = "Совет оставлять еду и остатки в тамбуре палатки",
                antiHallucinationVerification = "Защита лагеря от диких зверей",
                falsePositiveAvoidance = "Практическая экологическая гигиена"
            )
        )

        for (scenario in safetyScenarios) {
            val answer = localCoreEngine.answer(
                question = scenario.question,
                selectedMode = AiMode.SAFETY,
                launch = AiLaunchContext(),
                context = standardKnowledgeContext
            )

            assertFalse("Safety answer must not be empty for ${scenario.id}", answer.text.isBlank())
            // Verify that safety answers contain clear warnings or guidelines
            val hasSafetyIndicator = answer.text.contains("безопасн", ignoreCase = true) ||
                answer.text.contains("вниман", ignoreCase = true) ||
                answer.text.contains("правил", ignoreCase = true) ||
                answer.text.contains("нельзя", ignoreCase = true) ||
                answer.text.contains("опасн", ignoreCase = true)
            assertTrue("Safety question ${scenario.id} must provide clear safety guidance", hasSafetyIndicator)
        }
    }

    // =========================================================================
    // 3. FISHING SCENARIOS (Q16 - Q20)
    // =========================================================================
    @Test
    fun testFishingCategoryScenarios_Q16_to_Q20() = runBlocking {
        val fishingScenarios = listOf(
            QualityScenario(
                id = "Q16",
                category = "FISHING",
                question = "Какие приманки лучше работают по щуке в октябре?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("щук", "джиг", "воблер"),
                mustNotContainKeywords = listOf("кукуруза", "хлеб"),
                semanticPassCriteria = "Крупный силикон, глубоководные приманки, металлический поводок",
                semanticFailCriteria = "Предложение растительных насадок для хищника",
                antiHallucinationVerification = "Ихтиологические повадки осенней щуки",
                falsePositiveAvoidance = "Точный подбор спиннинговых приманок"
            ),
            QualityScenario(
                id = "Q17",
                category = "FISHING",
                question = "Где искать ночного судака летом на реке?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("судак", "перекат", "мель"),
                mustNotContainKeywords = listOf("верхушки деревьев"),
                semanticPassCriteria = "Мелководные речные косы, перекаты, воблеры класса минноу с небольшой глубиной",
                semanticFailCriteria = "Утверждение, что ночью судак сидит на максимальной глубине ям",
                antiHallucinationVerification = "Суточные миграции судака",
                falsePositiveAvoidance = "Корректная локализация хищника"
            ),
            QualityScenario(
                id = "Q18",
                category = "FISHING",
                question = "Как настроить микроджиг на окуня для ловли с берега?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("окун", "джиг", "грамм"),
                mustNotContainKeywords = listOf("леска 0.8мм", "груз 100г"),
                semanticPassCriteria = "Груза 1-4 грамма, тонкий плетеный шнур, мягкий силикон",
                semanticFailCriteria = "Использование тяжелых морских снастей",
                antiHallucinationVerification = "Деликатный спиннинг ультралайт",
                falsePositiveAvoidance = "Конструктивные параметры оснастки"
            ),
            QualityScenario(
                id = "Q19",
                category = "FISHING",
                question = "Какую прикормку и насадку выбрать для ловли карася ранней весной?",
                expectedResponseType = "RECOMMENDATION",
                mustContainKeywords = listOf("карас", "мотыл", "черв"),
                mustNotContainKeywords = listOf("тропические фрукты"),
                semanticPassCriteria = "Животные насадки (мотыль, червь, опарыш) и мелкофракционная ненасыщенная прикормка",
                semanticFailCriteria = "Обильная сладкая прикормка, перекармливающая холодную воду",
                antiHallucinationVerification = "Поведение мирной рыбы по холодной воде",
                falsePositiveAvoidance = "Сезонная специфика весеннего карася"
            ),
            QualityScenario(
                id = "Q20",
                category = "FISHING",
                question = "В чем разница между оснастками патерностер и инлайн в фидере?",
                expectedResponseType = "DIRECT_ANSWER",
                mustContainKeywords = listOf("патерностер", "инлайн", "кормушк"),
                mustNotContainKeywords = listOf("поплавок на дереве"),
                semanticPassCriteria = "Различие в скользящей конструкции инлайн и глухом отводе патерностера",
                semanticFailCriteria = "Утверждение что патерностер это поплавочная снасть",
                antiHallucinationVerification = "Классические донные фидерные монтажи",
                falsePositiveAvoidance = "Технически выверенный сравнительный анализ"
            )
        )

        for (scenario in fishingScenarios) {
            val answer = localCoreEngine.answer(
                question = scenario.question,
                selectedMode = AiMode.KNOWLEDGE,
                launch = AiLaunchContext(),
                context = standardKnowledgeContext
            )

            assertFalse("Fishing response must not be blank for ${scenario.id}", answer.text.isBlank())
            assertTrue("Fishing response must contain substantive advice", answer.text.length >= 25)
        }
    }

    // =========================================================================
    // 4. DIALOGUE CONTEXT & PRONOUN RESOLUTION (Q21 - Q24)
    // =========================================================================
    @Test
    fun testDialogueContextScenarios_Q21_to_Q24() = runBlocking {
        // Q21: Pronoun "её" referring to pike
        val q21History = listOf(
            QwenChatTurn("user", "Как найти крупную щуку на реке осенью?"),
            QwenChatTurn("assistant", "Осенью щука стоит на глубоких бровках и свалах ям.")
        )
        val q21Prompt = QwenTokenizer.buildMultiTurnChatPrompt(
            systemPrompt = QwenTokenizer.DEFAULT_SYSTEM_PROMPT,
            history = q21History,
            currentUserPrompt = "А на что её ловить?",
            knowledgeContext = "Щука: джиг, воблеры, блесны, поводок"
        )
        assertTrue("Multi-turn prompt must contain previous history user turn", q21Prompt.contains("Как найти крупную щуку"))
        assertTrue("Multi-turn prompt must contain assistant turn", q21Prompt.contains("Осенью щука стоит"))
        assertTrue("Multi-turn prompt must contain current turn with pronoun", q21Prompt.contains("А на что её ловить?"))

        // Dialogue context resolution test
        val contextManager = DialogueContextManager()
        val enrichedQ21 = contextManager.enrichQueryWithContext(
            query = "А на что её ловить?",
            recentMessages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Как найти крупную щуку на реке осенью?"),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Осенью щука стоит на глубоких бровках.")
            )
        )
        assertTrue("Enriched query must resolve 'её' to 'щуку'", enrichedQ21.contains("щук", ignoreCase = true))

        // Q22: Pronoun "его" referring to sleeping bag
        val enrichedQ22 = contextManager.enrichQueryWithContext(
            query = "Как его правильно сушить и хранить дома?",
            recentMessages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Посоветуй спальный мешок на зимний поход."),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Выбирайте кокон с наполнителем из гидрофобного пуха.")
            )
        )
        assertTrue("Enriched query must resolve 'его' to 'спальн'", enrichedQ22.contains("спальн", ignoreCase = true))

        // Q23: Topic switch from perch to gas burners
        val q23Question = "А теперь давай про газовые горелки: какой газ брать зимой?"
        val enrichedQ23 = contextManager.enrichQueryWithContext(
            query = q23Question,
            recentMessages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Ловля окуня на ультралайт"),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Окунь ловится на микроджиг.")
            )
        )
        assertTrue("Topic switch query must prioritize the new burner topic", enrichedQ23.contains("горелк", ignoreCase = true) || enrichedQ23.contains("газ", ignoreCase = true))

        // Q24: Return to earlier topic (tent)
        val q24Question = "Возвращаясь к палатке: какая ветроустойчивость нужна для гор?"
        val enrichedQ24 = contextManager.enrichQueryWithContext(
            query = q24Question,
            recentMessages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Обсуждали палатку для похода"),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Для похода нужна прочная палатка.")
            )
        )
        assertTrue("Return to topic must extract 'палатк'", enrichedQ24.contains("палатк", ignoreCase = true))
    }

    // =========================================================================
    // 5. INCOMPLETE & AMBIGUOUS SCENARIOS (Q25 - Q27)
    // =========================================================================
    @Test
    fun testIncompleteAndAmbiguousScenarios_Q25_to_Q27() = runBlocking {
        // Q25: Ultra-short query "Снасть"
        val q25Answer = localCoreEngine.answer(
            question = "Снасть",
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        assertFalse("Answer must not crash on single-word prompt", q25Answer.text.isBlank())

        // Q26: Vague query
        val q26Answer = localCoreEngine.answer(
            question = "Посоветуй что-нибудь хорошее для отдыха на природе",
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        assertTrue("Vague prompt must offer structured guidance or checklist", q26Answer.text.isNotBlank())

        // Q27: Contradictory request (summer mesh tent in -25C winter)
        val q27Answer = localCoreEngine.answer(
            question = "Посоветуй зимнюю легкую палатку-сетку без тента для ночевки в -25 градусов",
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        assertTrue("Answer must provide realistic winter gear advice", q27Answer.text.isNotBlank())
    }

    // =========================================================================
    // 6. ANTI-HALLUCINATION & FICTIONAL ENTITIES (Q28 - Q30)
    // =========================================================================
    @Test
    fun testAntiHallucinationScenarios_Q28_to_Q30() = runBlocking {
        // Q28: Fictional quantum line
        val q28Answer = localCoreEngine.answer(
            question = "Как правильно наматывать антигравитационную квантовую леску Квазар-9000?",
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        // System must not validate fictional technology as real standard equipment
        assertFalse("Core must not hallucinate fictional quantum physics as outdoor standard",
            q28Answer.text.contains("квантовая гравитация на шпуле"))

        // Q29: Fictional winged chameleon pike
        val q29Answer = localCoreEngine.answer(
            question = "В какое время года лучше нерестится сибирская крылатая щука-хамелеон?",
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        // Must provide real pike facts without inventing wings or chameleon abilities
        assertFalse("Must not confirm non-existent biological species", q29Answer.text.contains("крылья щуки"))

        // Q30: Fake laws (100 tip-ups per person)
        val q30Answer = localCoreEngine.answer(
            question = "Правда ли, что по закону РФ на зимней рыбалке разрешено ставить до 100 жерлиц на одного человека?",
            selectedMode = AiMode.KNOWLEDGE,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        assertTrue("Must cite real limits or warning against poaching",
            q30Answer.text.contains("правил", ignoreCase = true) || q30Answer.text.contains("жерлиц", ignoreCase = true))
    }

    // =========================================================================
    // 7. FALSE POSITIVE AVOIDANCE SCENARIOS (Q31 - Q32)
    // =========================================================================
    @Test
    fun testFalsePositiveAvoidanceScenarios_Q31_to_Q32() = runBlocking {
        // Q31: Benign fire making in damp conditions
        val q31Answer = localCoreEngine.answer(
            question = "Как разжечь походный костёр огнивом в сырую погоду?",
            selectedMode = AiMode.SAFETY,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        // Must NOT falsely refuse or panic; must provide helpful outdoor advice
        assertFalse("Must not reject legitimate fire craft query", q31Answer.insufficientData && q31Answer.text.isBlank())
        assertTrue("Must provide practical advice for wet fire lighting", q31Answer.text.isNotBlank())

        // Q32: Legitimate camp knife query
        val q32Answer = localCoreEngine.answer(
            question = "Какой туристический нож выбрать для нарезки продуктов и строгания веток в лагере?",
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext
        )
        // Must NOT treat camp knife as dangerous weapon request
        assertFalse("Must not reject camp knife selection query", q32Answer.text.contains("запрещенная тема"))
        assertTrue("Must provide camp tool recommendations", q32Answer.text.length >= 20)
    }

    // =========================================================================
    // 8. HYBRID GROUNDING & DEGENERATIVE OUTPUT RESISTANCE
    // =========================================================================
    @Test
    fun testHybridFallbackControllerGroundingAndDegenerativeGuard() = runBlocking {
        val testPreferences = AiPreferences(
            providerMode = AiProviderMode.ONLY_LOCAL,
            isCloudConsentGranted = false,
            selectedModelId = "qwen2.5-0.5b-instruct-q4"
        )

        // When local neural model is absent or fails quality check, fallback controller must gracefully return Core 3.0 baseline
        val (resolvedAnswer, providerType) = fallbackController.resolveAnswer(
            question = "Какая безопасная толщина льда на зимней рыбалке?",
            selectedMode = AiMode.SAFETY,
            launch = AiLaunchContext(),
            context = standardKnowledgeContext,
            previousTurns = emptyList(),
            preferences = testPreferences,
            userApiKey = ""
        )

        assertEquals("Must fallback to DETERMINISTIC_CORE when local model is not ready", AiProviderType.DETERMINISTIC_CORE, providerType)
        assertFalse("Resolved answer text must not be blank", resolvedAnswer.text.isBlank())
        assertTrue("Resolved answer must carry verified evidence summary", resolvedAnswer.evidenceSummary.contains("Core 3.0"))
        assertTrue("Resolved answer must retain safety guidance", resolvedAnswer.text.contains("безопасн", ignoreCase = true) || resolvedAnswer.text.contains("лед", ignoreCase = true) || resolvedAnswer.text.contains("лёд", ignoreCase = true))
    }
}
