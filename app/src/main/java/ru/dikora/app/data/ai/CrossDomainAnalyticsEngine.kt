package ru.dikora.app.data.ai

import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OutingSummary(
    val id: String,
    val title: String,
    val kind: String,
    val startedAt: Long,
    val completedAt: Long?,
    val catchCount: Int,
    val species: List<String>,
    val gearItems: List<String>,
    val gearKits: List<String>,
    val weatherPressure: Float?,
    val weatherTemp: Float?,
    val weatherWind: Float?,
    val placeId: String?,
    val hasRecordedCatch: Boolean = catchCount > 0
)

data class SpeciesStat(
    val species: String,
    val totalCount: Int,
    val outingCount: Int,
    val effectiveLures: List<String> = emptyList()
)

data class WeatherCorrelationStat(
    val isSampleSufficient: Boolean,
    val sampleSize: Int,
    val minRequiredSampleSize: Int = 5,
    val correlationDisclaimer: String,
    val insights: List<String>,
    val warnings: List<String>
)

data class OutingComparisonResult(
    val outing1: OutingSummary,
    val outing2: OutingSummary,
    val comparisonPoints: List<String>,
    val hypotheses: List<String>
)

data class GearAnalytics(
    val mostUsedGear: List<Pair<String, Int>>,
    val effectiveGear: List<Pair<String, Int>>,
    val maintenanceAlerts: List<String>
)

data class CrossAnalyticsReport(
    val totalOutings: Int,
    val totalCatches: Int,
    val speciesStats: List<SpeciesStat>,
    val weatherCorrelation: WeatherCorrelationStat,
    val gearAnalytics: GearAnalytics,
    val detectedPatterns: List<String>,
    val epistemicStatements: List<EpistemicStatement>
)

/**
 * Cross-Domain Analytics Engine (STAGE 55: Intelligence 3.0).
 *
 * Combines data across JOURNAL, GEAR, PLANNER, MAP, and WEATHER modules.
 * Enforces strict sample size verification and correlation != causation disclaimers.
 */
class CrossDomainAnalyticsEngine {

    private fun unambiguousEvents(records: List<AiLocalRecord>): List<AiLocalRecord> =
        records.filter { it.module == AiModule.JOURNAL && it.kind == "event" }
            .distinct()
            .groupBy { it.fields["eventId"]?.takeIf(String::isNotBlank) ?: it }
            .values.mapNotNull { it.singleOrNull() }

    fun extractOutingSummaries(records: List<AiLocalRecord>): List<OutingSummary> {
        val outingRecords = records.filter { it.module == AiModule.JOURNAL && it.kind == "outing" }.distinctBy { it.id }
        val eventRecords = unambiguousEvents(records)
        val weatherRecords = records.filter { it.module == AiModule.WEATHER && it.kind == "observation" }

        val eventsByOuting = eventRecords.groupBy { it.fields["outingId"].orEmpty().ifBlank { it.id } }
        val weatherByOuting = weatherRecords.groupBy { it.fields["outingId"].orEmpty() }

        return outingRecords.map { out ->
            val relEvents = eventsByOuting[out.id].orEmpty()
            val relWeather = weatherByOuting[out.id].orEmpty()
                .filter { row -> listOf("pressureHpa", "temperatureC", "windMps").any { key ->
                    row.fields[key]?.toFloatOrNull()?.isFinite() == true
                } }
                .sortedWith(compareByDescending<AiLocalRecord> { it.date ?: Long.MIN_VALUE }.thenBy { it.id })
                .firstOrNull()

            val speciesList = mutableListOf<String>()
            var catchCount = 0
            var hasRecordedCatch = false
            relEvents.forEach { ev ->
                val sp = ev.fields["fishSpecies"].orEmpty().ifBlank { ev.fields["animalSpecies"].orEmpty() }
                val cnt = explicitFishCount(ev.fields)
                if (cnt != null) {
                    hasRecordedCatch = true
                    catchCount = (catchCount.toLong() + cnt).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
                if (sp.isNotBlank()) speciesList += sp
            }

            val gearStr = out.fields["gear"].orEmpty()
            val gearList = if (gearStr.isNotBlank()) gearStr.split(";", "·", ",").map { it.trim() }.filter { it.isNotBlank() } else emptyList()
            val kitId = out.fields["actualGearKitId"].orEmpty()

            OutingSummary(
                id = out.id,
                title = out.title,
                kind = out.fields["kind"] ?: "FISHING",
                startedAt = out.date ?: 0L,
                completedAt = out.fields["completedAt"]?.toLongOrNull(),
                catchCount = catchCount,
                species = speciesList.distinct(),
                gearItems = gearList,
                gearKits = if (kitId.isNotBlank()) listOf(kitId) else emptyList(),
                weatherPressure = relWeather?.fields["pressureHpa"]?.toFloatOrNull()?.takeIf { it.isFinite() },
                weatherTemp = relWeather?.fields["temperatureC"]?.toFloatOrNull()?.takeIf { it.isFinite() },
                weatherWind = relWeather?.fields["windMps"]?.toFloatOrNull()?.takeIf { it.isFinite() },
                placeId = out.fields["mapPlaceId"],
                hasRecordedCatch = hasRecordedCatch
            )
        }
    }

    fun analyzeWeatherCorrelation(outings: List<OutingSummary>): WeatherCorrelationStat {
        val withWeather = outings.filter { it.hasRecordedCatch && (it.weatherPressure?.isFinite() == true || it.weatherTemp?.isFinite() == true) }
        val sampleSize = withWeather.size
        val isSufficient = sampleSize >= 5
        val warnings = mutableListOf<String>()
        val insights = mutableListOf<String>()

        val disclaimer = if (!isSufficient) {
            "⚠️ Недостаточный размер выборки (всего $sampleSize выезд(а/ов)). Пять выездов — минимальный порог отображения, а не доказательство статистической надёжности. Статистическая корреляция не означает причинно-следственную связь; совпадения в имеющейся выборке не гарантируют аналогичный клёв или активность дичи в будущем."
        } else {
            "⚠️ Статистическая корреляция не означает причинно-следственную связь. Погодные данные в выборке ($sampleSize выездов) отражают зафиксированные совпадения, но не являются прямой гарантией будущих результатов."
        }

        if (!isSufficient) {
            warnings += "Выборка выездов мала ($sampleSize < 5). Выводы носят ориентировочный характер."
        }

        if (withWeather.isEmpty()) {
            insights += "Нет выездов с одновременно указанным количеством улова и замерами давления или температуры. Добавляйте погодные наблюдения к выездам для корреляционного анализа."
        } else {
            val successful = withWeather.filter { it.catchCount > 0 }
            if (successful.isNotEmpty()) {
                val avgPressure = successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() } }.average()
                if (!avgPressure.isNaN()) {
                    insights += "В результативных выездах среднее атмосферное давление составило %.1f hPa (наблюдаемый диапазон: %.0f–%.0f hPa).".format(
                        Locale.ROOT, avgPressure,
                        successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() } }.minOrNull() ?: avgPressure,
                        successful.mapNotNull { it.weatherPressure?.takeIf { value -> value.isFinite() } }.maxOrNull() ?: avgPressure
                    )
                }

                val avgTemp = successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() } }.average()
                if (!avgTemp.isNaN()) {
                    insights += "Температурный диапазон результативных выездов: от %.1f°C до %.1f°C (в среднем %.1f°C).".format(
                        Locale.ROOT,
                        successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() } }.minOrNull() ?: avgTemp,
                        successful.mapNotNull { it.weatherTemp?.takeIf { value -> value.isFinite() } }.maxOrNull() ?: avgTemp,
                        avgTemp
                    )
                }
            } else {
                insights += "Среди выездов с сохранённой погодой пока не зафиксировано уловов."
            }
        }

        return WeatherCorrelationStat(
            isSampleSufficient = isSufficient,
            sampleSize = sampleSize,
            minRequiredSampleSize = 5,
            correlationDisclaimer = disclaimer,
            insights = insights,
            warnings = warnings
        )
    }

    fun compareOutings(
        outingId1: String,
        outingId2: String,
        records: List<AiLocalRecord>
    ): OutingComparisonResult? {
        val summaries = extractOutingSummaries(records)
        val out1 = summaries.firstOrNull { it.id == outingId1 } ?: return null
        val out2 = summaries.firstOrNull { it.id == outingId2 } ?: return null

        val points = mutableListOf<String>()
        val hypotheses = mutableListOf<String>()

        val df = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))
        val date1 = if (out1.startedAt > 0) df.format(Date(out1.startedAt)) else "не указана"
        val date2 = if (out2.startedAt > 0) df.format(Date(out2.startedAt)) else "не указана"

        points += "Дата: '${out1.title}' ($date1) vs '${out2.title}' ($date2)"
        fun resultLabel(out: OutingSummary): String = if (out.hasRecordedCatch) "${out.catchCount} экз." else "количество не указано"
        points += "Результат: ${resultLabel(out1)} vs ${resultLabel(out2)}"

        if (out1.weatherPressure != null && out2.weatherPressure != null) {
            val diff = out1.weatherPressure - out2.weatherPressure
            points += "Давление: %.1f hPa vs %.1f hPa (разница: %+.1f hPa)".format(Locale.ROOT, out1.weatherPressure, out2.weatherPressure, diff)
            if (Math.abs(diff) > 5) {
                hypotheses += "Давление различалось; по двум выездам нельзя установить его влияние на поведение рыбы."
            }
        }

        if (out1.weatherTemp != null && out2.weatherTemp != null) {
            points += "Температура воздуха: %.1f°C vs %.1f°C".format(Locale.ROOT, out1.weatherTemp, out2.weatherTemp)
        }

        val sharedGear = out1.gearItems.intersect(out2.gearItems.toSet())
        val unique1 = out1.gearItems - sharedGear
        val unique2 = out2.gearItems - sharedGear

        if (sharedGear.isNotEmpty()) {
            points += "Общее снаряжение: ${sharedGear.joinToString()}"
        }
        if (unique1.isNotEmpty() || unique2.isNotEmpty()) {
            points += "Отличия по снаряжению: [${out1.title}: ${unique1.joinToString().ifBlank { "—" }}] vs [${out2.title}: ${unique2.joinToString().ifBlank { "—" }}]"
        }

        if (out1.hasRecordedCatch && out2.hasRecordedCatch && out1.catchCount != out2.catchCount) {
            val moreSuccessful = if (out1.catchCount > out2.catchCount) out1 else out2
            hypotheses += "В более результативном выезде '${moreSuccessful.title}' зафиксирован улов ${moreSuccessful.catchCount} экз. Обратите внимание на выбранную тактику и снасти."
        }

        return OutingComparisonResult(
            outing1 = out1,
            outing2 = out2,
            comparisonPoints = points,
            hypotheses = hypotheses
        )
    }

    fun analyzeGearUsage(records: List<AiLocalRecord>): GearAnalytics {
        val gearRecords = records.filter { it.module == AiModule.GEAR && it.kind == "item" }
        val outings = extractOutingSummaries(records)

        val usageCounts = mutableMapOf<String, Int>()
        val effectiveCounts = mutableMapOf<String, Int>()

        outings.forEach { outing ->
            outing.gearItems.distinct().forEach { item ->
                usageCounts[item] = (usageCounts[item] ?: 0) + 1
                if (outing.catchCount > 0) {
                    effectiveCounts[item] = (effectiveCounts[item] ?: 0) + 1
                }
            }
        }

        val mostUsed = usageCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
        val effective = effectiveCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }

        val maintenanceAlerts = mutableListOf<String>()
        gearRecords.forEach { gr ->
            val condition = gr.fields["condition"]
            if (condition == "REPAIR" || condition == "WORN") {
                maintenanceAlerts += "Требует внимания: '${gr.title}' (состояние: $condition)"
            }
        }

        return GearAnalytics(
            mostUsedGear = mostUsed,
            effectiveGear = effective,
            maintenanceAlerts = maintenanceAlerts
        )
    }

    fun generateReport(records: List<AiLocalRecord>, userProfile: AiUserProfile? = null): CrossAnalyticsReport {
        val outings = extractOutingSummaries(records)
        val eventRecords = unambiguousEvents(records)
        val knowledgeRecords = records.filter { it.module == AiModule.KNOWLEDGE &&
            it.verifiedAt != null && it.verifiedAt > 0L && it.fields["status"] == KnowledgeSourceStatus.VERIFIED.label &&
            it.fields["archived"] != "true" }.distinctBy { it.id }

        val speciesMap = mutableMapOf<String, Pair<Int, MutableSet<String>>>() // species -> (count, outingIds)
        var totalCatches = 0
        val outingIds = outings.mapTo(hashSetOf()) { it.id }

        eventRecords.forEach { ev ->
            val sp = ev.fields["fishSpecies"].orEmpty().ifBlank { ev.fields["animalSpecies"].orEmpty() }
            val cnt = recordedFishCount(ev.fields)
            val outingId = ev.fields["outingId"].orEmpty().ifBlank { ev.id }
            if (outingId !in outingIds) return@forEach
            totalCatches = (totalCatches.toLong() + cnt).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            if (sp.isNotBlank()) {
                val current = speciesMap.getOrPut(sp) { 0 to mutableSetOf() }
                current.second.add(outingId)
                speciesMap[sp] = (current.first.toLong() + cnt).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() to current.second
            }
        }

        val speciesStats = speciesMap.entries.map { (sp, pair) ->
            SpeciesStat(species = sp, totalCount = pair.first, outingCount = pair.second.size)
        }.sortedByDescending { it.totalCount }

        val weatherStat = analyzeWeatherCorrelation(outings)
        val gearAnalytics = analyzeGearUsage(records)

        val patterns = mutableListOf<String>()
        if (outings.size >= 3) {
            val months = outings.mapNotNull { out ->
                if (out.startedAt > 0) SimpleDateFormat("MMMM", Locale("ru")).format(Date(out.startedAt)) else null
            }
            val popularMonth = months.groupBy { it }.maxByOrNull { it.value.size }
            if (popularMonth != null) {
                patterns += "Наибольшее число выездов приходится на ${popularMonth.key} (${popularMonth.value.size} выезда)."
            }
        }

        // Epistemic classification
        val epistemicStatements = mutableListOf<EpistemicStatement>()

        if (knowledgeRecords.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.VERIFIED_KNOWLEDGE,
                statement = "Локальная база знаний содержит ${knowledgeRecords.size} верифицированных статей о повадках, тактиках и безопасности.",
                sourceReference = "KNOWLEDGE"
            )
        }

        if (outings.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.USER_RECORD,
                statement = "В журнале зафиксировано ${outings.size} выездов и $totalCatches рыб с указанным количеством.",
                sourceReference = "JOURNAL"
            )
        }

        epistemicStatements += EpistemicStatement(
            category = EpistemicCategory.PRACTICAL_HEURISTIC,
            statement = "Правило опытных рыболовов: при резкой смене ветра или давления меняйте горизонт проводки и снижайте темп анимации.",
            sourceReference = "Эвристика outdoor-экспертов"
        )

        if (weatherStat.insights.isNotEmpty()) {
            epistemicStatements += EpistemicStatement(
                category = EpistemicCategory.STATISTICAL_HYPOTHESIS,
                statement = weatherStat.insights.first() + " (" + weatherStat.correlationDisclaimer + ")",
                sourceReference = "Перекрёстная аналитика WEATHER+JOURNAL"
            )
        }

        return CrossAnalyticsReport(
            totalOutings = outings.size,
            totalCatches = totalCatches,
            speciesStats = speciesStats,
            weatherCorrelation = weatherStat,
            gearAnalytics = gearAnalytics,
            detectedPatterns = patterns,
            epistemicStatements = epistemicStatements
        )
    }
}

internal fun recordedFishCount(fields: Map<String, String>): Int =
    explicitFishCount(fields) ?: 0

internal fun explicitFishCount(fields: Map<String, String>): Int? =
    if (fields["eventType"] == "FISHING_RESULT") fields["fishCount"]?.toIntOrNull()?.takeIf { it >= 0 } else null
