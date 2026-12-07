package ru.dikora.app.data.weather

import android.net.Uri
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.Locale
import java.util.UUID

class WeatherRepository(
    private val storage: WeatherStorage,
    private val photoStore: WeatherPhotoStore,
    val forecastProvider: WeatherForecastProvider = NotConfiguredWeatherProvider()
) {
    fun load(): WeatherLoadResult = storage.load()

    fun saveMapPlace(name: String, placeId: String, latitude: Double?, longitude: Double?): WeatherWriteResult {
        require(name.isNotBlank() && placeId.isNotBlank()) { "Место MAP имеет неверные данные." }
        require((latitude == null) == (longitude == null)) { "У места MAP отсутствует пара координат." }
        return storage.update { snapshot ->
            val existing = snapshot.locations.singleOrNull { it.mapPlaceId == placeId }
            val row = (existing ?: WeatherLocation(name = name.trim(), mapPlaceId = placeId)).copy(
                name = name.trim(), latitude = latitude, longitude = longitude,
                lastUsedAt = maxOf(System.currentTimeMillis(), (existing?.lastUsedAt ?: 0L) + 1L)
            )
            val forecasts = if (existing != null && (existing.latitude != latitude || existing.longitude != longitude)) snapshot.forecasts.filterNot { it.locationId == existing.id } else snapshot.forecasts
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt), forecasts = forecasts)
        }
    }

    fun saveNamedPlace(name: String): WeatherWriteResult {
        val clean = name.trim()
        require(clean.isNotBlank()) { "Укажи населённый пункт или название места." }
        return storage.update { snapshot ->
            val existing = snapshot.locations.firstOrNull { it.mapPlaceId == null && it.latitude == null && it.name.equals(clean, ignoreCase = true) }
            val row = (existing ?: WeatherLocation(name = clean)).copy(
                name = clean,
                lastUsedAt = maxOf(System.currentTimeMillis(), (existing?.lastUsedAt ?: 0L) + 1L)
            )
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt))
        }
    }

    fun saveGpsPlace(latitude: Double, longitude: Double): WeatherWriteResult {
        require(latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Координаты устройства указаны неверно." }
        // Deliberately retain only four decimals: MET Norway forbids higher precision, if it is chosen later.
        val lat = kotlin.math.round(latitude * 10_000.0) / 10_000.0
        val lon = kotlin.math.round(longitude * 10_000.0) / 10_000.0
        return storage.update { snapshot ->
            val existing = snapshot.locations.firstOrNull { it.mapPlaceId == null && it.latitude == lat && it.longitude == lon }
            val row = (existing ?: WeatherLocation(name = "Текущая точка", latitude = lat, longitude = lon)).copy(
                lastUsedAt = maxOf(System.currentTimeMillis(), (existing?.lastUsedAt ?: 0L) + 1L)
            )
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt))
        }
    }

    fun setLocationFavorite(id: String, favorite: Boolean): WeatherWriteResult = storage.update { snapshot ->
        require(snapshot.locations.count { it.id == id } == 1) { "Погодное место не найдено или его ID неоднозначен." }
        snapshot.copy(locations = snapshot.locations.map { if (it.id == id) it.copy(isFavorite = favorite) else it })
    }

    fun forgetLocation(id: String): WeatherWriteResult = storage.update { snapshot ->
        val matches = snapshot.locations.filter { it.id == id }
        require(matches.size == 1) { "Погодное место не найдено или его ID неоднозначен." }
        val target = matches.single()
        require(snapshot.observations.none { row -> row.mapPlaceId != null && row.mapPlaceId == target.mapPlaceId && target.mapPlaceId != null }) {
            "Это место сохранено в погодных наблюдениях. Удаление ссылки отклонено, чтобы сохранить историю."
        }
        snapshot.copy(locations = snapshot.locations.filterNot { it.id == id }, forecasts = snapshot.forecasts.filterNot { it.locationId == id })
    }

    fun saveObservation(draft: WeatherObservation): WeatherWriteResult {
        val oldPhoto = (storage.load() as? WeatherLoadResult.Success)?.observations?.singleOrNull { it.id == draft.id }?.photoFileName
        val result = storage.update { snapshot ->
            val now = System.currentTimeMillis()
            val previousMatches = snapshot.observations.filter { it.id == draft.id }
            require(previousMatches.size <= 1) { "ID погодной записи неоднозначен." }
            val previous = previousMatches.singleOrNull()
            val saved = draft.copy(
                id = previous?.id ?: draft.id.takeIf(String::isNotBlank) ?: UUID.randomUUID().toString(),
                locationName = draft.locationName.trim(),
                comment = draft.comment.trim(),
                createdAt = previous?.createdAt ?: now,
                updatedAt = maxOf(now, (previous?.updatedAt ?: now - 1L) + 1L),
                isFavorite = previous?.isFavorite ?: draft.isFavorite
            )
            val updated = if (previous == null) listOf(saved) + snapshot.observations else snapshot.observations.map { if (it.id == saved.id) saved else it }
            val locations = if (saved.mapPlaceId != null && snapshot.locations.none { it.mapPlaceId == saved.mapPlaceId }) {
                listOf(WeatherLocation(name = saved.locationName.ifBlank { "Место MAP" }, mapPlaceId = saved.mapPlaceId, lastUsedAt = now)) + snapshot.locations
            } else snapshot.locations
            snapshot.copy(locations = locations, observations = updated.sortedByDescending(WeatherObservation::observedAt))
        }
        if (result is WeatherWriteResult.Updated && oldPhoto != null && oldPhoto != draft.photoFileName) photoStore.delete(oldPhoto)
        return result
    }

    fun deleteObservation(id: String): WeatherWriteResult {
        val before = (storage.load() as? WeatherLoadResult.Success)?.observations?.singleOrNull { it.id == id }
            ?: return WeatherWriteResult.Failure("Погодная запись не найдена или хранилище недоступно.")
        val result = storage.update { snapshot ->
            require(snapshot.observations.count { it.id == id } == 1) { "Удаление отклонено: ID записи неоднозначен." }
            snapshot.copy(observations = snapshot.observations.filterNot { it.id == id })
        }
        if (result is WeatherWriteResult.Updated) before.photoFileName?.let(photoStore::delete)
        return result
    }

    fun setObservationFavorite(id: String, favorite: Boolean): WeatherWriteResult = storage.update { snapshot ->
        require(snapshot.observations.count { it.id == id } == 1) { "Погодная запись не найдена или её ID неоднозначен." }
        snapshot.copy(observations = snapshot.observations.map { if (it.id == id) it.copy(isFavorite = favorite, updatedAt = maxOf(System.currentTimeMillis(), it.updatedAt + 1L)) else it })
    }

    fun copyPhoto(uri: Uri): Result<String> = runCatching { photoStore.copyFrom(uri) }
    fun photoFile(name: String): File = photoStore.file(name)
    fun discardPhoto(name: String): Boolean {
        val references = (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().any { it.photoFileName == name }
        return if (references) false else photoStore.delete(name)
    }

    fun cachedForecast(locationId: String): WeatherForecast? =
        (storage.load() as? WeatherLoadResult.Success)?.forecasts?.singleOrNull { it.locationId == locationId }

    fun saveForecast(forecast: WeatherForecast): WeatherWriteResult = storage.update { snapshot ->
        require(snapshot.locations.any { it.id == forecast.locationId }) { "Нельзя сохранить прогноз для невыбранного места." }
        val updated = snapshot.forecasts.filterNot { it.locationId == forecast.locationId } + forecast
        snapshot.copy(forecasts = updated.sortedByDescending(WeatherForecast::fetchedAt))
    }

    suspend fun fetchForecast(location: WeatherLocation): WeatherForecastResult = try {
        when (val result = forecastProvider.fetch(location)) {
            is WeatherForecastResult.Available -> when (val saved = saveForecast(result.forecast)) {
                is WeatherWriteResult.Updated -> result
                is WeatherWriteResult.Failure -> WeatherForecastResult.Failure("Прогноз получен, но его локальное сохранение не подтверждено: ${saved.message}")
            }
            WeatherForecastResult.NotConfigured -> cachedForecast(location.id)?.let { WeatherForecastResult.Available(it) } ?: result
            is WeatherForecastResult.Unavailable -> cachedForecast(location.id)?.let { WeatherForecastResult.Available(it) } ?: result
            is WeatherForecastResult.Failure -> cachedForecast(location.id)?.let { WeatherForecastResult.Available(it) } ?: result
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        cachedForecast(location.id)?.let { WeatherForecastResult.Available(it) }
            ?: WeatherForecastResult.Failure(error.message ?: "Не удалось получить прогноз.")
    }

    fun observationsForPlace(placeId: String): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { it.mapPlaceId == placeId }

    fun observationsForOuting(outingId: String): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { it.outingId == outingId }

    fun observationsForPeriod(placeId: String?, from: Long, until: Long): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { row ->
            (placeId == null || row.mapPlaceId == placeId) && row.observedAt in from..until
        }

    fun locationForMapPlace(placeId: String): WeatherLocation? =
        (storage.load() as? WeatherLoadResult.Success)?.locations?.singleOrNull { it.mapPlaceId == placeId }

    fun findPlaceById(id: String): WeatherLocation? =
        (storage.load() as? WeatherLoadResult.Success)?.locations?.singleOrNull { it.id == id }
}
