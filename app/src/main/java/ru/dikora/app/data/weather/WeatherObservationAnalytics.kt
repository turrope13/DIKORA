package ru.dikora.app.data.weather

enum class ObservationMetric(val label: String, val unit: String, val limits: ClosedFloatingPointRange<Double>) {
    TEMPERATURE("Температура", "°C", -100.0..70.0),
    FEELS_LIKE("Ощущаемая температура", "°C", -100.0..70.0),
    CLOUD_COVER("Облачность", "%", 0.0..100.0),
    PRESSURE("Давление", "гПа", 100.0..1200.0),
    WIND("Скорость ветра", "м/с", 0.0..150.0),
    HUMIDITY("Влажность", "%", 0.0..100.0),
    PRECIPITATION("Осадки", "мм", 0.0..1000.0),
    VISIBILITY("Видимость", "км", 0.0..1000.0);

    fun read(row: WeatherObservation): Double? = when (this) {
        TEMPERATURE -> row.temperatureC
        FEELS_LIKE -> row.feelsLikeC
        CLOUD_COVER -> row.cloudCoverPercent?.toDouble()
        PRESSURE -> row.pressureHpa
        WIND -> row.windSpeedMps
        HUMIDITY -> row.humidityPercent?.toDouble()
        PRECIPITATION -> row.precipitationMm
        VISIBILITY -> row.visibilityKm
    }?.takeIf { it.isFinite() && it in limits }
}

enum class ObservationScopeKind { PLACE, OUTING }
data class ObservationScope(val kind: ObservationScopeKind, val id: String)
data class ObservationGroup(val scope: ObservationScope, val label: String, val records: Int)
data class ObservationMetricSummary(val metric: ObservationMetric, val count: Int,
    val minimum: Double, val maximum: Double, val mean: Double, val latestValue: Double?,
    val firstTime: Long, val lastTime: Long, val endpointDifference: Double?)
data class WeatherObservationSummary(val recordCount: Int, val metrics: List<ObservationMetricSummary>,
    val excludedIdentityCount: Int = 0)

private fun WeatherObservation.matches(scope: ObservationScope): Boolean = when (scope.kind) {
    ObservationScopeKind.PLACE -> mapPlaceId == scope.id
    ObservationScopeKind.OUTING -> outingId == scope.id
}
private fun confirmedObservations(rows: List<WeatherObservation>): List<WeatherObservation> =
    rows.groupBy { it.id }.values.mapNotNull { copies ->
        copies.distinct().singleOrNull()?.takeIf { it.id.isNotBlank() && it.observedAt > 0L }
    }

fun observationGroups(rows: List<WeatherObservation>, kind: ObservationScopeKind): List<ObservationGroup> =
    confirmedObservations(rows).mapNotNull { row ->
        val id = when (kind) { ObservationScopeKind.PLACE -> row.mapPlaceId; ObservationScopeKind.OUTING -> row.outingId }
        id?.takeIf { it.isNotBlank() }?.let { it to row }
    }.groupBy({ it.first }, { it.second }).map { (id, members) ->
        val name = members.asSequence().filter { it.locationName.isNotBlank() }
            .minWithOrNull(compareByDescending<WeatherObservation> { it.observedAt }.thenBy { it.id })
            ?.locationName?.trim()
        val label = when (kind) {
            ObservationScopeKind.PLACE -> name ?: "Место без названия"
            ObservationScopeKind.OUTING -> "Выезд · ${name ?: "место не указано"}"
        }
        ObservationGroup(ObservationScope(kind, id), "$label · ${id.take(8)}", members.size)
    }.sortedWith(compareByDescending<ObservationGroup> { it.records }.thenBy { it.label }.thenBy { it.scope.id })

/** Descriptive statistics of saved samples only; no forecast or time-weighted average. */
fun summarizeWeatherObservations(rows: List<WeatherObservation>, scope: ObservationScope? = null): WeatherObservationSummary {
    // Resolve identities before filtering so a conflicting copy cannot become a
    // valid observation merely by selecting its place or outing.
    val confirmed = confirmedObservations(rows)
    val confirmedIds = confirmed.mapTo(hashSetOf()) { it.id }
    val excluded = rows.asSequence().filter { scope == null || it.matches(scope) }
        .map { it.id }.filter { it !in confirmedIds }.distinct().count()
    val selected = confirmed.filter { scope == null || it.matches(scope) }
    val metrics = ObservationMetric.entries.mapNotNull { metric ->
        val accumulator = ObservationAccumulator()
        for (row in selected) {
            metric.read(row)?.let { accumulator.add(row.observedAt, it) }
        }
        accumulator.summary(metric, scope != null)
    }
    return WeatherObservationSummary(selected.size, metrics, excluded)
}

/** Constant auxiliary memory per metric; ambiguous simultaneous endpoints remain unknown. */
private class ObservationAccumulator {
    private var count = 0
    private var sum = 0.0
    private var minimum = Double.POSITIVE_INFINITY
    private var maximum = Double.NEGATIVE_INFINITY
    private var firstTime = Long.MAX_VALUE
    private var lastTime = Long.MIN_VALUE
    private var firstValue: Double? = null
    private var lastValue: Double? = null
    private var firstConflict = false
    private var lastConflict = false

    fun add(time: Long, value: Double) {
        count++
        sum += value
        minimum = minOf(minimum, value)
        maximum = maxOf(maximum, value)
        if (firstValue == null || time < firstTime) {
            firstTime = time
            firstValue = value
            firstConflict = false
        } else if (time == firstTime && firstValue?.toBits() != value.toBits()) {
            firstConflict = true
        }
        if (lastValue == null || time > lastTime) {
            lastTime = time
            lastValue = value
            lastConflict = false
        } else if (time == lastTime && lastValue?.toBits() != value.toBits()) {
            lastConflict = true
        }
    }

    fun summary(metric: ObservationMetric, scoped: Boolean): ObservationMetricSummary? {
        if (count == 0) return null
        val first = firstValue.takeUnless { firstConflict }
        val latest = lastValue.takeUnless { lastConflict }
        val difference = if (scoped && firstTime < lastTime && first != null && latest != null)
            latest - first else null
        return ObservationMetricSummary(metric, count, minimum, maximum, sum / count,
            latest, firstTime, lastTime, difference)
    }
}
