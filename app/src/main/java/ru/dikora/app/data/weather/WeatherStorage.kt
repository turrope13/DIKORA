package ru.dikora.app.data.weather

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.util.Locale

interface WeatherStorage {
    fun load(): WeatherLoadResult
    fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult
}

/** New, isolated local store. A corrupt snapshot is never replaced with an empty one. */
class SharedPreferencesWeatherStorage(context: Context) : WeatherStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): WeatherLoadResult = synchronized(STORE_LOCK) { loadUnsafe() }

    override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return WeatherWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(STORE_LOCK) {
                val before = when (val result = loadUnsafe()) {
                    is WeatherLoadResult.Success -> WeatherSnapshot(result.locations, result.observations, result.forecasts)
                    is WeatherLoadResult.Failure -> return@synchronized WeatherWriteResult.Failure(result.message)
                }
                val updated = try {
                    transform(before).also(::validate)
                } catch (error: Exception) {
                    return@synchronized WeatherWriteResult.Failure(error.message ?: "Изменение WEATHER отклонено.")
                }
                val encoded = runCatching { updated.toJson().toString() }.getOrElse {
                    return@synchronized WeatherWriteResult.Failure(it.message ?: "Не удалось подготовить запись WEATHER.")
                }
                val committed = runCatching { preferences.edit().putString(SNAPSHOT_KEY, encoded).commit() }.getOrDefault(false)
                val after = loadUnsafe()
                if (committed && after is WeatherLoadResult.Success && after.locations == updated.locations && after.observations == updated.observations && after.forecasts == updated.forecasts) {
                    WeatherWriteResult.Updated(updated)
                } else {
                    WeatherWriteResult.Failure(
                        if (committed) "Сохранение WEATHER не подтверждено повторным чтением. Исходная запись могла сохраниться; проверь данные перед повтором."
                        else "Не удалось подтвердить сохранение WEATHER. Исходная запись могла сохраниться; проверь данные перед повтором.",
                        uncertain = true
                    )
                }
            }
        }
    }

    private fun loadUnsafe(): WeatherLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) WeatherSnapshot() else JSONObject(raw).toSnapshot()
        validate(snapshot)
        WeatherLoadResult.Success(snapshot.locations, snapshot.observations, snapshot.forecasts)
    } catch (error: Exception) {
        WeatherLoadResult.Failure("Не удалось прочитать локальные данные WEATHER. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}")
    }

    private fun JSONObject.toSnapshot(): WeatherSnapshot {
        if (ru.dikora.app.data.core.StoredNumbers.exactInt(opt("schemaVersion")) != SCHEMA_VERSION) throw JSONException("Неизвестная версия локального хранилища WEATHER.")
        val locations = optJSONArray("locations") ?: throw JSONException("В хранилище отсутствует список мест.")
        val observations = optJSONArray("observations") ?: throw JSONException("В хранилище отсутствует список наблюдений.")
        val forecasts = if (!has("forecasts")) JSONArray() else optJSONArray("forecasts")
            ?: throw JSONException("Список прогнозов повреждён.")
        return WeatherSnapshot(
            locations = buildList {
                for (index in 0 until locations.length()) add(locations.optJSONObject(index)?.toLocation() ?: throw JSONException("Место №${index + 1} имеет неверный формат."))
            },
            observations = buildList {
                for (index in 0 until observations.length()) add(observations.optJSONObject(index)?.toObservation() ?: throw JSONException("Наблюдение №${index + 1} имеет неверный формат."))
            },
            forecasts = buildList {
                for (index in 0 until forecasts.length()) add(forecasts.optJSONObject(index)?.toForecast() ?: throw JSONException("Кэш прогноза №${index + 1} имеет неверный формат."))
            }
        )
    }

    private fun JSONObject.toLocation(): WeatherLocation {
        if (!has("isFavorite") || opt("isFavorite") !is Boolean) throw JSONException("Флаг избранного места повреждён.")
        return WeatherLocation(
            id = requiredString("id"),
            name = requiredString("name"),
            mapPlaceId = optionalString("mapPlaceId"),
            latitude = optionalDouble("latitude"),
            longitude = optionalDouble("longitude"),
            isFavorite = getBoolean("isFavorite"),
            lastUsedAt = requiredLong("lastUsedAt")
        )
    }

    private fun JSONObject.toObservation(): WeatherObservation {
        if (!has("isFavorite") || opt("isFavorite") !is Boolean) throw JSONException("Флаг избранного наблюдения повреждён.")
        return WeatherObservation(
            id = requiredString("id"), observedAt = requiredLong("observedAt"),
            locationName = requiredString("locationName", allowBlank = true),
            mapPlaceId = optionalString("mapPlaceId"), outingId = optionalString("outingId"),
            kind = runCatching { WeatherObservationKind.valueOf(optString("kind", WeatherObservationKind.MANUAL.name)) }.getOrElse { throw JSONException("Тип погодной записи неизвестен.") },
            temperatureC = optionalDouble("temperatureC"), feelsLikeC = optionalDouble("feelsLikeC"),
            windSpeedMps = optionalDouble("windSpeedMps"), windDirectionDegrees = optionalInt("windDirectionDegrees"),
            precipitationMm = optionalDouble("precipitationMm"), cloudCoverPercent = optionalInt("cloudCoverPercent"),
            pressureHpa = optionalDouble("pressureHpa"), humidityPercent = optionalInt("humidityPercent"),
            visibilityKm = optionalDouble("visibilityKm"), comment = requiredString("comment", allowBlank = true),
            photoFileName = optionalString("photoFileName"), isFavorite = getBoolean("isFavorite"),
            createdAt = requiredLong("createdAt"), updatedAt = requiredLong("updatedAt")
        )
    }

    private fun WeatherSnapshot.toJson() = JSONObject()
        .put("schemaVersion", SCHEMA_VERSION)
        .put("locations", JSONArray().apply { locations.forEach { put(it.toJson()) } })
        .put("observations", JSONArray().apply { observations.forEach { put(it.toJson()) } })
        .put("forecasts", JSONArray().apply { forecasts.forEach { put(it.toJson()) } })

    private fun WeatherLocation.toJson() = JSONObject()
        .put("id", id).put("name", name).put("mapPlaceId", mapPlaceId ?: JSONObject.NULL)
        .put("latitude", latitude ?: JSONObject.NULL).put("longitude", longitude ?: JSONObject.NULL)
        .put("isFavorite", isFavorite).put("lastUsedAt", lastUsedAt)

    private fun WeatherObservation.toJson() = JSONObject()
        .put("id", id).put("observedAt", observedAt).put("locationName", locationName)
        .put("mapPlaceId", mapPlaceId ?: JSONObject.NULL).put("outingId", outingId ?: JSONObject.NULL).put("kind", kind.name)
        .put("temperatureC", temperatureC ?: JSONObject.NULL).put("feelsLikeC", feelsLikeC ?: JSONObject.NULL)
        .put("windSpeedMps", windSpeedMps ?: JSONObject.NULL).put("windDirectionDegrees", windDirectionDegrees ?: JSONObject.NULL)
        .put("precipitationMm", precipitationMm ?: JSONObject.NULL).put("cloudCoverPercent", cloudCoverPercent ?: JSONObject.NULL)
        .put("pressureHpa", pressureHpa ?: JSONObject.NULL).put("humidityPercent", humidityPercent ?: JSONObject.NULL)
        .put("visibilityKm", visibilityKm ?: JSONObject.NULL).put("comment", comment)
        .put("photoFileName", photoFileName ?: JSONObject.NULL).put("isFavorite", isFavorite)
        .put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.toForecast(): WeatherForecast {
        val hourly = optJSONArray("hourly") ?: throw JSONException("В прогнозе отсутствуют почасовые точки.")
        val daily = optJSONArray("daily") ?: throw JSONException("В прогнозе отсутствуют суточные точки.")
        val current = if (!has("current") || isNull("current")) null else optJSONObject("current")?.toForecastPoint() ?: throw JSONException("Текущие данные прогноза повреждены.")
        return WeatherForecast(
            locationId = requiredString("locationId"), fetchedAt = requiredLong("fetchedAt"),
            validUntil = optionalLong("validUntil"), sourceName = requiredString("sourceName"),
            attribution = requiredString("attribution"), current = current,
            hourly = buildList { for (index in 0 until hourly.length()) add(hourly.optJSONObject(index)?.toForecastPoint() ?: throw JSONException("Почасовая точка №${index + 1} повреждена.")) },
            daily = buildList { for (index in 0 until daily.length()) add(daily.optJSONObject(index)?.toForecastPoint() ?: throw JSONException("Суточная точка №${index + 1} повреждена.")) }
        )
    }

    private fun JSONObject.toForecastPoint(): WeatherForecastPoint = WeatherForecastPoint(
        time = requiredLong("time"), temperatureC = optionalDouble("temperatureC"), feelsLikeC = optionalDouble("feelsLikeC"),
        precipitationProbabilityPercent = optionalInt("precipitationProbabilityPercent"), precipitationMm = optionalDouble("precipitationMm"),
        windSpeedMps = optionalDouble("windSpeedMps"), windDirectionDegrees = optionalInt("windDirectionDegrees"),
        windGustMps = optionalDouble("windGustMps"), humidityPercent = optionalInt("humidityPercent"),
        pressureHpa = optionalDouble("pressureHpa"), cloudCoverPercent = optionalInt("cloudCoverPercent"),
        visibilityKm = optionalDouble("visibilityKm"), sunriseAt = optionalLong("sunriseAt"), sunsetAt = optionalLong("sunsetAt")
    )

    private fun WeatherForecast.toJson() = JSONObject()
        .put("locationId", locationId).put("fetchedAt", fetchedAt).put("validUntil", validUntil ?: JSONObject.NULL)
        .put("sourceName", sourceName).put("attribution", attribution)
        .put("current", current?.toJson() ?: JSONObject.NULL)
        .put("hourly", JSONArray().apply { hourly.forEach { put(it.toJson()) } })
        .put("daily", JSONArray().apply { daily.forEach { put(it.toJson()) } })

    private fun WeatherForecastPoint.toJson() = JSONObject()
        .put("time", time).put("temperatureC", temperatureC ?: JSONObject.NULL).put("feelsLikeC", feelsLikeC ?: JSONObject.NULL)
        .put("precipitationProbabilityPercent", precipitationProbabilityPercent ?: JSONObject.NULL).put("precipitationMm", precipitationMm ?: JSONObject.NULL)
        .put("windSpeedMps", windSpeedMps ?: JSONObject.NULL).put("windDirectionDegrees", windDirectionDegrees ?: JSONObject.NULL)
        .put("windGustMps", windGustMps ?: JSONObject.NULL).put("humidityPercent", humidityPercent ?: JSONObject.NULL)
        .put("pressureHpa", pressureHpa ?: JSONObject.NULL).put("cloudCoverPercent", cloudCoverPercent ?: JSONObject.NULL)
        .put("visibilityKm", visibilityKm ?: JSONObject.NULL).put("sunriseAt", sunriseAt ?: JSONObject.NULL).put("sunsetAt", sunsetAt ?: JSONObject.NULL)

    private fun validate(snapshot: WeatherSnapshot) {
        require(snapshot.locations.size <= MAX_LOCATIONS) { "Достигнут локальный предел сохранённых погодных мест ($MAX_LOCATIONS). Удали ненужные места вручную." }
        require(snapshot.observations.size <= MAX_OBSERVATIONS) { "Достигнут локальный предел наблюдений ($MAX_OBSERVATIONS). Экспорт или архивирование пока не предусмотрены." }
        require(snapshot.locations.map { it.id }.distinct().size == snapshot.locations.size) { "У погодных мест повторяются ID." }
        val mapIds = snapshot.locations.mapNotNull { it.mapPlaceId }
        require(mapIds.none(String::isBlank) && mapIds.distinct().size == mapIds.size) { "Связи погодных мест с MAP неоднозначны или повреждены." }
        require(snapshot.observations.map { it.id }.distinct().size == snapshot.observations.size) { "У погодных записей повторяются ID." }
        require(snapshot.forecasts.map { it.locationId }.distinct().size == snapshot.forecasts.size) { "В кэше прогноза повторяются ID мест." }
        require(snapshot.forecasts.sumOf { 1 + it.hourly.size + it.daily.size } <= MAX_TOTAL_FORECAST_POINTS) { "Общий локальный кэш прогноза превышает допустимый размер." }
        snapshot.locations.forEach { location ->
            require(location.id.isNotBlank() && location.name.isNotBlank() && location.name.length <= MAX_NAME_LENGTH) { "У погодного места отсутствует ID или название." }
            require((location.latitude == null) == (location.longitude == null)) { "У места должна быть сохранена пара координат." }
            if (location.latitude != null && location.longitude != null) require(location.latitude.isFinite() && location.longitude.isFinite() && location.latitude in -90.0..90.0 && location.longitude in -180.0..180.0) { "Координаты погодного места указаны неверно." }
            require(location.lastUsedAt > 0L) { "Время последнего выбора места указано неверно." }
        }
        snapshot.observations.forEach { row ->
            require(row.id.isNotBlank() && row.observedAt > 0L && row.createdAt > 0L && row.updatedAt >= row.createdAt) { "У погодной записи неверны ID или временные метки." }
            require(row.mapPlaceId == null || row.mapPlaceId.isNotBlank()) { "ID места наблюдения указан неверно." }
            require(row.outingId == null || row.outingId.isNotBlank()) { "ID выезда наблюдения указан неверно." }
            require(row.locationName.length <= MAX_NAME_LENGTH && row.comment.length <= MAX_COMMENT_LENGTH) { "Название места или заметка превышает допустимый размер." }
            require(row.temperatureC == null || row.temperatureC.isFinite() && row.temperatureC in -100.0..70.0) { "Температура указана вне допустимого диапазона." }
            require(row.feelsLikeC == null || row.feelsLikeC.isFinite() && row.feelsLikeC in -100.0..70.0) { "Ощущаемая температура указана вне допустимого диапазона." }
            require(row.windSpeedMps == null || row.windSpeedMps.isFinite() && row.windSpeedMps in 0.0..150.0) { "Скорость ветра указана неверно." }
            require(row.windDirectionDegrees == null || row.windDirectionDegrees in 0..359) { "Направление ветра укажи от 0 до 359 градусов." }
            require(row.precipitationMm == null || row.precipitationMm.isFinite() && row.precipitationMm in 0.0..1000.0) { "Количество осадков указано неверно." }
            require(row.cloudCoverPercent == null || row.cloudCoverPercent in 0..100) { "Облачность укажи от 0 до 100 процентов." }
            require(row.pressureHpa == null || row.pressureHpa.isFinite() && row.pressureHpa in 100.0..1200.0) { "Давление указано вне допустимого диапазона." }
            require(row.humidityPercent == null || row.humidityPercent in 0..100) { "Влажность укажи от 0 до 100 процентов." }
            require(row.visibilityKm == null || row.visibilityKm.isFinite() && row.visibilityKm in 0.0..1000.0) { "Видимость указана неверно." }
            require(row.photoFileName == null || isSafePhotoName(row.photoFileName)) { "Имя файла фотографии повреждено." }
            require(row.kind != WeatherObservationKind.OUTING_ACTUAL || !row.outingId.isNullOrBlank()) { "Фактическая запись выезда должна иметь стабильный ID выезда." }
            require(row.mapPlaceId == null || snapshot.locations.any { it.mapPlaceId == row.mapPlaceId }) { "Погодное наблюдение ссылается на отсутствующее погодное место." }
        }
        snapshot.forecasts.forEach { forecast ->
            require(forecast.locationId.isNotBlank() && snapshot.locations.any { it.id == forecast.locationId }) { "Кэш прогноза ссылается на отсутствующее погодное место." }
            require(forecast.fetchedAt > 0L && (forecast.validUntil == null || forecast.validUntil > 0L)) { "Время получения прогноза повреждено." }
            require(forecast.sourceName.isNotBlank() && forecast.sourceName.length <= 200 && forecast.attribution.length <= 1000) { "Источник прогноза указан неверно." }
            require((listOfNotNull(forecast.current) + forecast.hourly + forecast.daily).size <= MAX_FORECAST_POINTS) { "В локальном прогнозе слишком много временных точек." }
            (listOfNotNull(forecast.current) + forecast.hourly + forecast.daily).forEach { point ->
                require(point.time > 0L) { "Время погодной точки указано неверно." }
                require(listOfNotNull(point.temperatureC, point.feelsLikeC).all { it.isFinite() && it in -100.0..70.0 }) { "Температура прогноза вне допустимого диапазона." }
                require(listOfNotNull(point.windSpeedMps, point.windGustMps).all { it.isFinite() && it >= 0.0 }) { "Скорость ветра прогноза указана неверно." }
                require(listOfNotNull(point.precipitationMm, point.pressureHpa, point.visibilityKm).all { it.isFinite() && it >= 0.0 }) { "Числовое поле прогноза указано неверно." }
                require(listOfNotNull(point.precipitationProbabilityPercent, point.humidityPercent, point.cloudCoverPercent).all { it in 0..100 }) { "Процентное поле прогноза указано неверно." }
                require(point.windDirectionDegrees == null || point.windDirectionDegrees in 0..359) { "Направление ветра прогноза указано неверно." }
            }
        }
    }

    private fun isSafePhotoName(value: String): Boolean = ru.dikora.app.data.isSafeLocalPhotoName(value) && value.endsWith(".jpg")
    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }
    private fun JSONObject.optionalString(key: String): String? = if (!has(key) || isNull(key)) null else (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalDouble(key: String): Double? = if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toDouble() ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    }
    private fun JSONObject.optionalInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val number = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
        if (number !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Поле $key вне допустимого диапазона.")
        return number.toInt()
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_weather"
        private const val SNAPSHOT_KEY = "weather_v1"
        private const val SCHEMA_VERSION = 1
        private const val MAX_LOCATIONS = 100
        private const val MAX_OBSERVATIONS = 500
        private const val MAX_NAME_LENGTH = 180
        private const val MAX_COMMENT_LENGTH = 2000
        private const val MAX_FORECAST_POINTS = 500
        private const val MAX_TOTAL_FORECAST_POINTS = 5_000
        private val STORE_LOCK = Any()
    }
}
