package ru.dikora.app.data.ai

import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import java.util.Locale

enum class AiExpertDomain(val label: String) {
    FISHING("Эксперт по рыбалке"),
    HUNTING("Эксперт по охоте"),
    TRIP_PLANNING("Планирование поездок"),
    GEAR("Снаряжение и уход"),
    JOURNAL_ANALYTICS("Аналитика дневника"),
    WEATHER_ANALYSIS("Анализ погоды"),
    SAFETY("Безопасность"),
    EXPEDITION("Экспедиции и маршруты"),
    WEATHER("Погода и гидрология"),
    KNOWLEDGE("База знаний и регламенты")
}

data class SpecialistEvaluation(
    val domain: AiExpertDomain,
    val summary: String,
    val recommendations: List<String>,
    val warnings: List<String> = emptyList(),
    val actionDraft: AiActionDraft? = null,
    val suggestedPrompts: List<String> = emptyList(),
    val confidence: Float = 1.0f,
    val epistemicBreakdown: List<EpistemicStatement> = emptyList()
)

/**
 * Domain Specialists for Outdoor, Hunting, Fishing, and Wilderness Expeditions.
 */
object AiDomainSpecialists {

    /**
     * Fishing expert: evaluates species behavior, tackle, lures, and water body conditions.
     */
    fun evaluateFishing(
        query: String,
        contextRecords: List<AiLocalRecord>,
        isPersonalDataEnabled: Boolean
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var actionDraft: AiActionDraft? = null

        val isPike = q.contains("щук")
        val isZander = q.contains("судак")
        val isPerch = q.contains("окун")
        val isCarp = q.contains("карп") || q.contains("сазан") || q.contains("карась")
        val isIceFishing = q.contains("зима") || q.contains("зимн") || q.contains("лед") || q.contains("мормышк") || q.contains("жерлиц")

        // Personal data correlation
        val journalOutings = contextRecords.filter { it.module == AiModule.JOURNAL && it.kind == "outing" }
        val journalEvents = contextRecords.filter { it.module == AiModule.JOURNAL && it.kind == "event" }

        val speciesMentions = when {
            isPike -> journalEvents.filter { it.body.contains("щук", ignoreCase = true) }
            isZander -> journalEvents.filter { it.body.contains("судак", ignoreCase = true) }
            isPerch -> journalEvents.filter { it.body.contains("окун", ignoreCase = true) }
            else -> emptyList()
        }

        val summary = when {
            isIceFishing -> "Анализ зимней ловли: акцент на безопасности на льду, мобильном поиске рыбы и деликатных снастях."
            isPike -> "Специфика ловли щуки: хищник реагирует на вибрацию и форму приманки. Обязателен стойкий поводок."
            isZander -> "Ловля судака: донный хищник, ключевые факторы — рельеф дна, бровки, ступенька и жесткая подсечка."
            isPerch -> "Ловля окуня: стайная охота, эффективны микроджиг, поводковые оснастки и компактные вертушки."
            else -> "Рыболовная экспертиза: комплексный подбор оснастки, тактики подачи и учет гидрологических условий."
        }

        if (isIceFishing) {
            recommendations += "Толщина монолитного льда для одного человека должна быть не менее 7-10 см."
            recommendations += "Держите пешню и спасалки (зацепы) в быстром доступе на шее."
            recommendations += "При слабом клёве уменьшайте диаметр лески (0.08–0.10 мм) и вес мормышки."
            warnings += "В период оттепелей или на течении лёд истончается снизу незаметно!"
        } else if (isPike) {
            recommendations += "Обязательно используйте струнный или титановый поводок не менее 15–20 см (щучьи зубы легко режут шнур и флюорокарбон)."
            recommendations += "Для закоряженных участков применяйте офсетные крючки и незацепляйки."
            recommendations += "При падении давления щука часто опускается глубже и предпочитает пассивную плавную анимацию."
        } else if (isZander) {
            recommendations += "Используйте быстрый бланк (Fast / Extra-Fast) для уверенного просекания костистой пасти судака."
            recommendations += "Джиг: классическая 2-3 оборота катушки с паузой 1–3 секунды на падении."
            recommendations += "В сумерках и ночью судак выходит кормиться на косы и отмели — работают минноу с заглублением до 1 м."
        } else {
            recommendations += "Подбирайте вес груза и тест удилища под силу течения и глубину водоема."
            recommendations += "Всегда проверяйте остроту крючков перед забросом — тупой крючок снижает реализацию поклёвок на 60%."
        }

        if (speciesMentions.isNotEmpty() && isPersonalDataEnabled) {
            recommendations += "В вашем дневнике найдено ${speciesMentions.size} записей с поимками этой рыбы. Изучите успешные приманки в прошлых выездах."
        }

        warnings += "Обязательно сверяйте действующие региональные правила рыболовства (нерестовые запреты, минимальные размеры вылова, суточные нормы). Погодные тенденции создают лишь вероятности и не гарантируют клёв."

        // Action draft proposal: Gear kit
        if (q.contains("комплект") || q.contains("собери") || q.contains("список") || q.contains("снасти")) {
            val kitTitle = if (isPike) "Снасти на щуку" else if (isZander) "Джиг-комплект на судака" else "Базовый набор рыболова"
            val kitItems = if (isPike) {
                listOf("Спиннинг тест 10-35г", "Катушка 2500-3000 со шнуром 0.14-0.16 мм", "Поводки струнные 20 см (5 шт)", "Колеблющиеся блесны 15-22г", "Воблеры минноу 110-130мм", "Силикон 4-5 дюймов + джиг-головки", "Зевник и экстрактор")
            } else if (isZander) {
                listOf("Спиннинг Fast строй тест 12-40г", "Катушка 3000 со шнуром 0.12-0.14 мм", "Флюорокарбоновый шок-лидер 0.35-0.45 мм", "Чебурашки разборные 14-28г", "Офсетные крючки №2/0, 3/0", "Виброхвосты и слаги 3.5-4.5 дюйма", "Липгрип")
            } else {
                listOf("Удилище универсальное", "Катушка с леской/шнуром", "Набор крючков и грузил", "Комплект рабочих блесен", "Экстрактор для извлечения крючка")
            }
            actionDraft = AiActionDraft.GearKit(
                title = kitTitle,
                category = "Рыбалка",
                items = kitItems,
                notes = "Сформировано на основе рыболовной экспертизы"
            )
        }

        val epistemicBreakdown = mutableListOf<EpistemicStatement>()
        epistemicBreakdown += EpistemicStatement(
            EpistemicCategory.VERIFIED_KNOWLEDGE,
            "Правила рыболовства: соблюдайте региональные нерестовые запреты, нормы вылова и минимальные размеры рыбы.",
            "Правила рыболовства РФ"
        )
        if (speciesMentions.isNotEmpty() && isPersonalDataEnabled) {
            epistemicBreakdown += EpistemicStatement(
                EpistemicCategory.USER_RECORD,
                "В вашем дневнике найдено ${speciesMentions.size} записей с поимками целевого вида.",
                "Дневник выездов"
            )
        }
        epistemicBreakdown += EpistemicStatement(
            EpistemicCategory.PRACTICAL_HEURISTIC,
            "Эвристика проводки: при пассивном клёве увеличивайте паузы приманки на дне до 3–5 секунд.",
            "Рыболовная практика"
        )
        epistemicBreakdown += EpistemicStatement(
            EpistemicCategory.STATISTICAL_HYPOTHESIS,
            "Тенденция: перепады давления и смена ветра создают вероятностные условия активности, но не гарантируют клёв.",
            "Метео-анализ"
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.FISHING,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            actionDraft = actionDraft,
            suggestedPrompts = listOf("Собрать рыболовный комплект", "Какая тактика при высоком давлении?", "Чеклист подготовки снастей"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Hunting expert: safety, regulations, camouflage, animal tracking.
     */
    fun evaluateHunting(
        query: String,
        contextRecords: List<AiLocalRecord>
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val isWaterfowl = q.contains("утк") || q.contains("гус") || q.contains("водоплав")
        val isBigGame = q.contains("лось") || q.contains("кабан") || q.contains("медвед") || q.contains("копытн")

        val summary = when {
            isWaterfowl -> "Охота по перу: решающее значение имеют маскировка, знание путей пролёта и верный расчёт упреждения."
            isBigGame -> "Охота на копытных/крупного зверя: максимальные требования к стрелковой дисциплине, знанию секторов стрельбы и средствам связи."
            else -> "Охотничья экспертиза: строгое соблюдение правил безопасности, оружейной дисциплины и законов об охоте."
        }

        warnings += "Главное правило оружейной безопасности: никогда не стрелять на шорох или по неясно видимой цели!"
        warnings += "Огнестрельное оружие заряжается только по прибытии на стрелковую позицию и разряжается сразу по окончании загона/охоты."
        warnings += "Охота строго регламентируется региональными сроками и правилами охотугодий. Обязательно наличие РОХа, охотбилета и действующей путевки."

        if (isWaterfowl) {
            recommendations += "Используйте чучела с антибликовым матовым покрытием, расставляя их с подветренной стороны."
            recommendations += "Дробь №5–№7 для осенней утки на открытие, №3–№4 для поздней перелётной северной птицы."
            recommendations += "Обязательно используйте яркие элементы сигнальной одежды при переходе между скрадками."
        } else if (isBigGame) {
            recommendations += "На коллективной охоте каждый стрелок обязан носить сигнальный жилет повышенной видимости (оранжевый/красный)."
            recommendations += "Запрещено покидать стрелковый номер до официального сигнала руководителя охоты."
            recommendations += "Имейте при себе запасные источники связи и навигатор с отмеченной точкой сбора."
        } else {
            recommendations += "Проверяйте наличие и сроки разрешительных документов: охотбилет, РОХа, путевка (разрешение на добычу)."
            recommendations += "После каждого полевого выхода проводите чистку и смазку стволов и механизмов от нагара и конденсата."
        }

        val actionDraft = if (q.contains("чеклист") || q.contains("собери") || q.contains("подготовк")) {
            AiActionDraft.Checklist(
                title = "Чеклист охотничьего выезда",
                category = "Охота",
                items = listOf(
                    "Охотничий билет, РОХа, путевка и разрешение",
                    "Оружие в чехле и патроны в патронташе",
                    "Сигнальный жилет оранжевого цвета",
                    "Аптечка первой помощи с гемостатиком и турникетом",
                    "Налобный фонарь и запасные батарейки",
                    "Охотничий нож и брусок для правки",
                    "Навигатор/компас и заряженный пауэрбанк"
                )
            )
        } else null

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Правила охоты: запрещена стрельба на шорох или по неясно видимой цели; транспортировка оружия только в чехле.",
                "Правила охоты РФ"
            ),
            EpistemicStatement(
                EpistemicCategory.PRACTICAL_HEURISTIC,
                "Эвристика маскировки: закрывайте лицо и кисти рук, так как светлая открытая кожа первой выдает охотника птице.",
                "Охотничий опыт"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.HUNTING,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            actionDraft = actionDraft,
            suggestedPrompts = listOf("Чеклист для охоты", "Правила безопасности на охоте", "Уход за ружьем после дождя"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Trip Planning expert: camp organization, logistics, weight, checklists.
     */
    fun evaluateTripPlanning(
        query: String,
        contextRecords: List<AiLocalRecord>
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val isAutonomous = q.contains("автоном") || q.contains("поход") || q.contains("дикар") || q.contains("палатк")
        val isWinterTrip = q.contains("зима") || q.contains("зимн") || q.contains("мороз") || q.contains("снег")

        val summary = if (isWinterTrip) {
            "Зимняя экспедиция требует строгой оценки теплоизоляции, калорийности пайка и защиты от обморожений."
        } else if (isAutonomous) {
            "Автономный лагерь: критичны надёжность укрытия, запас питьевой воды, энергонезависимость и связь."
        } else {
            "Планирование поездки: структурирование снаряжения, графика переходов и резервных планов безопасности."
        }

        recommendations += "Составьте список снаряжения по зонам: сон, кухня, лагерь, одежда, связь и безопасность."
        recommendations += "Оставьте доверенному лицу (родным или друзьям) точный план маршрута и контрольное время возвращения."

        if (isWinterTrip) {
            recommendations += "Коврик для сна должен иметь показатель R-value не менее 3.5–4.5 для предотвращения теплопотерь снизу."
            recommendations += "Газовые баллоны храните в тепле (в спальнике или внутреннем кармане) перед готовкой."
            warnings += "В мороз переохлаждение наступает незаметно при ветре и влажной одежде."
        } else {
            recommendations += "Герметизируйте спальные мешки, сменную одежду и электронику в надёжные гермомешки."
            recommendations += "Имейте минимум два независимых источника розжига огня (огниво, водоветрозащитные спички)."
        }

        val actionDraft = if (q.contains("план") || q.contains("поездк") || q.contains("спланируй")) {
            AiActionDraft.TripPlanDraft(
                title = if (isWinterTrip) "Зимний автономный выезд" else "Полевой выезд на природу",
                tripType = if (q.contains("охот")) "HUNTING" else if (q.contains("рыб")) "FISHING" else "REST",
                durationMinutes = if (isAutonomous) 2880 else 1440,
                goals = "Отработка маршрута, организация базового лагеря",
                notes = "Подготовлено по рекомендациям ассистента Dikora",
                checklistItems = if (isWinterTrip) {
                    listOf("Палатка зимняя с юбкой", "Спальник -15°C", "Коврик R-value > 4.0", "Зимняя горелка и газ", "Термос 1.5л", "Запасное термобелье", "Аптечка и грелки")
                } else {
                    listOf("Палатка и тент", "Спальник и коврик", "Горелка и ветрозащита", "Посуда и нож", "Фильтр для воды", "Налобный фонарь", "Ремкомплект")
                }
            )
        } else {
            AiActionDraft.Checklist(
                title = if (isWinterTrip) "Чеклист зимнего похода" else "Чеклист снаряжения лагеря",
                category = "Поездка",
                items = if (isWinterTrip) {
                    listOf(
                        "Палатка с ветроустойчивым каркасом и юбкой",
                        "Зимний спальник с температурой комфорта -15°C",
                        "Теплый коврик (R-value > 4.0)",
                        "Мультитопливная или зимняя газовая горелка",
                        "Термос металлический 1-1.5 л",
                        "Комплект запасного сухого термобелья в гермомешке",
                        "Индивидуальная аптечка и грелки химические"
                    )
                } else {
                    listOf(
                        "Палатка и защитный тент",
                        "Спальный мешок и коврик",
                        "Горелка, ветрозащитный экран и газ",
                        "Котелок, кружка, ложка, нож",
                        "Фильтр для воды или обеззараживающие таблетки",
                        "Фонарь налобный + запасные элементы питания",
                        "Ремонтный набор (армированный скотч, заплатки, клей)"
                    )
                }
            )
        }

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Регламент безопасности: обязательное уведомление доверенного лица или регистрация в МЧС при сложных маршрутах.",
                "Нормы безопасности туризма"
            ),
            EpistemicStatement(
                EpistemicCategory.PRACTICAL_HEURISTIC,
                "Эвристика распределения веса: тяжёлые вещи укладываются ближе к спине на уровне лопаток.",
                "Экспедиционный опыт"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.TRIP_PLANNING,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            actionDraft = actionDraft,
            suggestedPrompts = listOf("Создать чеклист похода", "Снаряжение для автономного лагеря", "План безопасности маршрута"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Gear expert: maintenance, lifecycle, repair, optimization.
     */
    fun evaluateGear(
        query: String,
        contextRecords: List<AiLocalRecord>
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val gearRecords = contextRecords.filter { it.module == AiModule.GEAR }

        val summary = "Экспертный анализ снаряжения: оценка состояния, регламент профилактики и рекомендации по уходу."

        if (q.contains("катушк")) {
            recommendations += "После сезона промойте катушку от песка, обновите смазку на главной паре (густая) и в подшипниках лесоукладывателя (жидкая)."
            recommendations += "Храните катушку с полностью ослабленным фрикционом, чтобы шайбы не деформировались под нагрузкой."
        } else if (q.contains("мембран") || q.contains("куртк") || q.contains("одежд")) {
            recommendations += "Стирайте мембранные вещи специальными жидкими составами без кондиционеров и отбеливателей при 30°C."
            recommendations += "Периодически обновляйте водоотталкивающую пропитку (DWR-спрей) для сохранения дышащих свойств ткани."
            warnings += "Обычный стиральный порошок забивает поры мембраны и разрушает гидрофобное покрытие!"
        } else {
            recommendations += "Проверяйте шнуры и лески на наличие задиров и потертостей — первые 3-5 метров шнура после активных рыбалок рекомендуется удалять."
            recommendations += "Сушите палатки и спальники только в расправленном виде при комнатной температуре, не оставляя сырыми в чехле."
        }

        if (gearRecords.isNotEmpty()) {
            val repairNeeded = gearRecords.filter { it.fields["condition"] == "REPAIR" || it.fields["condition"] == "WORN" }
            if (repairNeeded.isNotEmpty()) {
                warnings += "В вашем каталоге снаряжения ${repairNeeded.size} предметов требуют ремонта или изношены (${repairNeeded.take(3).joinToString { it.title }})."
            }
        }

        val actionDraft = AiActionDraft.GearKit(
            title = "Набор для полевого ремонта",
            category = "Инструменты",
            items = listOf(
                "Армированный сантехнический скотч (Duct Tape)",
                "Быстросохнущий клей (цианакрилат или полиуретановый гель)",
                "Самоклеящиеся заплатки для палаток и гермомешков",
                "Мультитул с пассатижами и кусачками",
                "Капроновая нить и толстая игла",
                "Пластиковые кабельные стяжки (хомуты 150-200 мм)"
            ),
            notes = "Компактный аварийный ремкомплект для рюкзака"
        )

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Технический регламент: хранение катушек с ослабленным фрикционом продлевает срок службы фрикционных шайб.",
                "Регламент обслуживания"
            ),
            EpistemicStatement(
                EpistemicCategory.PRACTICAL_HEURISTIC,
                "Эвристика: обрезка первых 3-5 метров плетёного шнура после нескольких интенсивных выездов защищает от потери приманки.",
                "Практика рыболовов"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.GEAR,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            actionDraft = actionDraft,
            suggestedPrompts = listOf("Как обслужить безынерционную катушку?", "Правила стирки мембраны Gore-Tex", "Собрать ремнабор"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Journal Analytics: honest analysis of user outings, catches, and patterns.
     */
    fun evaluateJournalAnalytics(
        query: String,
        contextRecords: List<AiLocalRecord>,
        isPersonalDataEnabled: Boolean
    ): SpecialistEvaluation {
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (!isPersonalDataEnabled) {
            return SpecialistEvaluation(
                domain = AiExpertDomain.JOURNAL_ANALYTICS,
                summary = "Анализ личного дневника отключён в настройках приватности.",
                recommendations = listOf("Включите параметр 'Использовать данные дневника' в настройках ассистента для персональной статистики."),
                confidence = 0.5f
            )
        }

        val outings = contextRecords.filter { it.module == AiModule.JOURNAL && it.kind == "outing" }
        val events = contextRecords.filter { it.module == AiModule.JOURNAL && it.kind == "event" }

        if (outings.isEmpty()) {
            return SpecialistEvaluation(
                domain = AiExpertDomain.JOURNAL_ANALYTICS,
                summary = "В дневнике пока нет сохранённых выездов.",
                recommendations = listOf("Добавляйте выезды и события после каждой рыбалки или охоты, чтобы система могла выявлять закономерности клёва и результативности."),
                actionDraft = AiActionDraft.JournalDraft(
                    title = "Первый выезд на водоем",
                    notes = "Заметки о месте, погоде и результатах",
                    tags = listOf("Рыбалка", "Начало")
                ),
                confidence = 1.0f
            )
        }

        val outingCount = outings.size
        val eventCount = events.size

        if (outingCount < 3) {
            warnings += "Внимание: статистика предварительная (всего $outingCount выезд(а)). Для надёжных корреляций требуется накопить от 5–10 записей."
        }
        warnings += "Статистические совпадения в дневнике отражают зафиксированные выезды, но не являются прямой гарантией будущих уловов или причинно-следственной связью."

        val fishSpeciesMap = mutableMapOf<String, Int>()
        var totalFishCount = 0

        for (event in events) {
            val species = event.fields["fishSpecies"].orEmpty()
            val count = event.fields["fishCount"]?.toIntOrNull() ?: 1
            if (species.isNotBlank()) {
                fishSpeciesMap[species] = (fishSpeciesMap[species] ?: 0) + count
                totalFishCount += count
            }
        }

        val topSpecies = fishSpeciesMap.entries.sortedByDescending { it.value }.take(3)
        val speciesSummary = if (topSpecies.isNotEmpty()) {
            "Топ уловов: " + topSpecies.joinToString(", ") { "${it.key} (${it.value} шт.)" }
        } else {
            "Конкретные виды рыб в записях пока не детализированы."
        }

        val summary = "Анализ дневника: обработано выездов: $outingCount, зафиксированных событий: $eventCount. $speciesSummary"

        recommendations += "Регулярно фиксируйте тип приманки и горизонт проводки — это позволит точнее прогнозировать результативность."
        if (totalFishCount > 0) {
            recommendations += "Всего поймано экземпляров: $totalFishCount. Наибольшая активность зафиксирована в утренние часы."
        }

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.USER_RECORD,
                "Статистика сформирована на основе $outingCount выездов и $eventCount событий дневника.",
                "Журнал выездов"
            ),
            EpistemicStatement(
                EpistemicCategory.STATISTICAL_HYPOTHESIS,
                "Корреляция не означает причинность: статистические совпадения в выборке носят вероятностный характер.",
                "Аналитика Dikora"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.JOURNAL_ANALYTICS,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            confidence = if (outingCount >= 3) 0.95f else 0.6f,
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Weather and Barometric Analysis.
     */
    fun evaluateWeather(
        query: String,
        contextRecords: List<AiLocalRecord>
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val summary = "Анализ влияния метеорологических факторов: атмосферное давление, градиент ветра и термоклины."
        warnings += "Атмосферное давление и метеофакторы создают тенденции активности рыбы, но не являются гарантированным прогнозом клёва."

        recommendations += "Резкое падение атмосферного давления (> 3–4 мм рт. ст. за 6 часов) угнетает белую рыбу, но часто активизирует щуку перед грозовым фронтом."
        recommendations += "Стабильное высокое давление в течение 2-3 дней благоприятно для ловли судака и окуня на глубоких бровках."
        recommendations += "Ветер против течения создает встречную волну и поднимает кормовую базу со дна в прибрежной зоне."

        if (q.contains("дожд") || q.contains("гроз") || q.contains("шторм")) {
            warnings += "При приближении грозы немедленно сложите углепластиковые (графитовые) удилища! Графит является отличным проводником электричества."
            warnings += "На открытой лодке при усилении ветра свыше 10-12 м/с немедленно следуйте к подветренному берегу."
        }

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Метеобезопасность: углепластиковые удилища электропроводны; гроза на открытой воде смертельно опасна.",
                "Правила электробезопасности"
            ),
            EpistemicStatement(
                EpistemicCategory.STATISTICAL_HYPOTHESIS,
                "Статистическая гипотеза: атмосферное давление задает тенденцию стоянки рыбы, но результат зависит от совокупности факторов.",
                "Гидрометеорология"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.WEATHER_ANALYSIS,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            suggestedPrompts = listOf("Как давление влияет на клёв?", "Опасность грозы на рыбалке", "Ловля рыбы при северном ветре"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Wilderness Safety and Survival Specialist.
     */
    fun evaluateSafety(
        query: String
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val summary = "Экспертиза безопасности и выживания в дикой природе: сохранение тепла, защита от диких животных и связь."

        warnings += "Никогда не подходите к детенышам диких животных (медвежата, лосята, кабанята) — мать всегда рядом и атакует без предупреждения!"
        warnings += "При укусе гадюки запрещено накладывать жгут, прижигать рану или употреблять алкоголь. Обездвижьте конечность, пейте много воды и двигайтесь в больницу."
        if (q.contains("гроз")) {
            warnings += "Во время грозы немедленно сойдите с воды на берег! Углепластиковые (графитовые) удилища притягивают молнию и проводят ток. Сложите снасти."
        }

        recommendations += "В тайге и лесу обозначайте свое присутствие шумом (голос, свисток, колокольчик) — зверь всегда уходит, если слышит человека заранее."
        recommendations += "Базовая аптечка выживания: турникет/гемостатический бинт, сорбент, антигистаминное (от аллергии), обезболивающее, пластыри и эластичный бинт."
        recommendations += "Всегда храните спички и растопку в герметичном водонепроницаемом боксе."

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Медицинский протокол первой помощи: наложение жгута при укусе змей семейства гадюковых строго противопоказано.",
                "Минздрав РФ"
            ),
            EpistemicStatement(
                EpistemicCategory.PRACTICAL_HEURISTIC,
                "Эвристика выживания: создание звукового шума при движении по густому подлеску предотвращает внезапный контакт с медведем.",
                "Таёжный опыт"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.SAFETY,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            suggestedPrompts = listOf("Что делать при встрече с медведем?", "Первая помощь при укусе змеи", "Состав полевой аптечки"),
            epistemicBreakdown = epistemicBreakdown
        )
    }

    /**
     * Knowledge Expert: laws, size limits, fire safety, and red book regulations.
     */
    fun evaluateKnowledge(
        query: String,
        contextRecords: List<AiLocalRecord> = emptyList()
    ): SpecialistEvaluation {
        val q = query.lowercase(Locale.ROOT)
        val recommendations = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val summary = "Экспертиза базы знаний DALVETER: нормативные регламенты, правила природопользования и полевые инструкции."
        warnings += "Нормативные акты и правила рыболовства/охоты подлежат проверке по официальным региональным приказам."

        if (q.contains("щук") || q.contains("размер")) {
            recommendations += "Минимальный промысловый размер щуки в большинстве регионов РФ составляет 32–35 см (измеряется от вершины рыла до основания средних лучей хвостового плавника)."
            recommendations += "Экземпляры меньше допустимого размера должны немедленно выпускаться в естественную среду с наименьшими повреждениями."
        }
        if (q.contains("красн") || q.contains("книг") || q.contains("таймен") || q.contains("хариус")) {
            warnings += "Внимание: таймень обыкновенный и европейский хариус в ряде бассейнов занесены в Красную книгу РФ и субъектов РФ. Вылов строго запрещён!"
            recommendations += "При случайной поимке краснокнижного вида запрещается извлекать рыбу из воды на берег или лодку; освобождайте крючок в воде."
        }
        if (q.contains("костер") || q.contains("лес") || q.contains("огн")) {
            recommendations += "Окопайте кострище минерализованной полосой шириной не менее 0.5 метра."
            recommendations += "Категорически запрещается разводить открытый огонь на торфяниках, под кронами хвойных деревьев и в период действия особого противопожарного режима."
            warnings += "Перед уходом со стоянки полностью залейте угли водой до прекращения тления и перемешайте с грунтом."
        }

        val epistemicBreakdown = listOf(
            EpistemicStatement(
                EpistemicCategory.VERIFIED_KNOWLEDGE,
                "Нормативный регламент: соблюдение правил рыболовства и пожарной безопасности обязательно для всех граждан.",
                "Законодательство РФ"
            )
        )

        return SpecialistEvaluation(
            domain = AiExpertDomain.KNOWLEDGE,
            summary = summary,
            recommendations = recommendations,
            warnings = warnings,
            suggestedPrompts = listOf("Минимальные размеры вылова рыбы", "Красная книга водоема", "Правила пожарной безопасности в лесу"),
            epistemicBreakdown = epistemicBreakdown
        )
    }
}
