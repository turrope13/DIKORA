package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherDataIntegrityTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var storage: SharedPreferencesWeatherStorage
    private lateinit var photos: WeatherPhotoStore
    private lateinit var repository: WeatherRepository

    @Before fun setup() {
        context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        storage = SharedPreferencesWeatherStorage(context)
        photos = WeatherPhotoStore(context)
        repository = WeatherRepository(storage, photos)
    }

    private fun photo(name: String) = photos.file(name).apply {
        parentFile?.mkdirs()
        writeText("fixture")
    }

    @Test fun malformedForecastArrayAndSchemaArePreserved() {
        repository.saveNamedPlace("Место")
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val valid = requireNotNull(prefs.getString("weather_v1", null))
        for (raw in listOf(
            org.json.JSONObject(valid).put("forecasts", "broken").toString(),
            org.json.JSONObject(valid).put("schemaVersion", "1").toString(),
            org.json.JSONObject(valid).put("schemaVersion", 1.5).toString()
        )) {
            prefs.edit().putString("weather_v1", raw).commit()
            assertTrue(storage.load() is WeatherLoadResult.Failure)
            assertTrue(repository.saveNamedPlace("Новое") is WeatherWriteResult.Failure)
            assertEquals(raw, prefs.getString("weather_v1", null))
        }
    }

    @Test fun ambiguousMapLocationsCannotBeSaved() {
        val first = WeatherLocation(id = "a", name = "A", mapPlaceId = "map")
        val second = first.copy(id = "b")
        assertTrue(storage.update { it.copy(locations = listOf(first, second)) } is WeatherWriteResult.Failure)
        assertTrue((storage.load() as WeatherLoadResult.Success).locations.isEmpty())
    }

    @Test fun exhaustedWeatherVersionsNeverWrapOrDecrease() {
        val location = WeatherLocation(id = "loc", name = "Место", mapPlaceId = "map", lastUsedAt = Long.MAX_VALUE)
        val observation = WeatherObservation(id = "obs", updatedAt = Long.MAX_VALUE)
        assertTrue(storage.update { it.copy(locations = listOf(location), observations = listOf(observation)) } is WeatherWriteResult.Updated)
        assertTrue(repository.saveMapPlace("Место", "map", null, null) is WeatherWriteResult.Failure)
        assertTrue(repository.setObservationFavorite("obs", true) is WeatherWriteResult.Failure)
        assertEquals(listOf(observation), (storage.load() as WeatherLoadResult.Success).observations)
        assertEquals(listOf(location), (storage.load() as WeatherLoadResult.Success).locations)
    }

    @Test fun weatherPhotoDeletionRejectsDirectoriesAndInvalidNames() {
        val directory = photos.file("directory.jpg")
        directory.parentFile?.mkdirs()
        assertTrue(directory.mkdirs())
        assertFalse(photos.delete(directory.name))
        assertTrue(directory.isDirectory)
        assertFalse(photos.delete("bad\u0000.jpg"))
    }

    @Test fun sharedPhotoSurvivesReplacementAndLastReferenceControlsDeletion() {
        val old = photo("shared.jpg")
        val replacement = photo("replacement.jpg")
        val first = WeatherObservation(id = "first", photoFileName = old.name)
        val second = WeatherObservation(id = "second", photoFileName = old.name)
        assertTrue(repository.saveObservation(first) is WeatherWriteResult.Updated)
        assertTrue(repository.saveObservation(second) is WeatherWriteResult.Updated)
        assertTrue(repository.saveObservation(first.copy(photoFileName = replacement.name)) is WeatherWriteResult.Updated)
        assertTrue(old.exists())
        assertFalse(repository.discardPhoto(old.name))
        assertTrue(repository.deleteObservation(second.id) is WeatherWriteResult.Updated)
        assertFalse(old.exists())
        assertTrue(replacement.exists())
        assertTrue(repository.deleteObservation(first.id) is WeatherWriteResult.Updated)
        assertFalse(replacement.exists())
    }

    @Test fun corruptedMetadataNeverAuthorizesPhotoDeletion() {
        val file = photo("retained.jpg")
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putString("weather_v1", "{broken").commit())
        assertFalse(repository.discardPhoto(file.name))
        assertTrue(repository.deleteObservation("missing") is WeatherWriteResult.Failure)
        assertTrue(file.exists())
        assertEquals("{broken", prefs.getString("weather_v1", null))
    }

    @Test fun forecastForAnotherLocationIsRejectedAndCacheIsIdentified() = runBlocking {
        repository.saveMapPlace("A", "a", 60.0, 30.0)
        repository.saveMapPlace("B", "b", 61.0, 31.0)
        val a = requireNotNull(repository.locationForMapPlace("a"))
        val b = requireNotNull(repository.locationForMapPlace("b"))
        val stored = WeatherForecast(a.id, 1000, 3000, "test", "test")
        assertTrue(repository.saveForecast(stored) is WeatherWriteResult.Updated)
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation) =
                WeatherForecastResult.Available(stored.copy(locationId = b.id))
        }
        assertTrue(WeatherRepository(storage, photos, provider).fetchForecast(a) is WeatherForecastResult.Failure)
        assertNull(repository.cachedForecast(b.id))
        val cached = repository.fetchForecast(a) as WeatherForecastResult.Available
        assertTrue(cached.fromCache)
        assertEquals(stored, cached.forecast)
        assertEquals(WeatherDataStatus.STALE, stored.status(999))
        assertEquals(WeatherDataStatus.STALE, stored.copy(validUntil = 900).status(1500))
        assertEquals(WeatherDataStatus.CURRENT, stored.status(1500))
    }

    @Test fun staleObservationCannotOverwriteOrRecreateDeletedRecord() {
        val original = WeatherObservation(id = "obs", comment = "Первичная запись")
        val created = (repository.saveObservation(original) as WeatherWriteResult.Updated).snapshot.observations.single()
        val updated = (repository.saveObservation(created.copy(comment = "Новые данные"), created.updatedAt) as WeatherWriteResult.Updated).snapshot.observations.single()
        assertTrue(repository.saveObservation(created.copy(comment = "Старый черновик"), created.updatedAt) is WeatherWriteResult.Failure)
        assertEquals(updated, (repository.load() as WeatherLoadResult.Success).observations.single())
        repository.deleteObservation(updated.id)
        assertTrue(repository.saveObservation(created, created.updatedAt) is WeatherWriteResult.Failure)
        assertTrue((repository.load() as WeatherLoadResult.Success).observations.isEmpty())
    }

    @Test fun renamedMapPlaceWithoutCoordinatesInvalidatesOnlyItsOwnForecast() {
        repository.saveMapPlace("Старое название", "named", null, null)
        repository.saveMapPlace("Привязанное место", "coordinates", 60.0, 30.0)
        val named = requireNotNull(repository.locationForMapPlace("named"))
        val coordinates = requireNotNull(repository.locationForMapPlace("coordinates"))
        val forecast = WeatherForecast(named.id, 1000, 3000, "test", "test")
        val unrelatedForecast = forecast.copy(locationId = coordinates.id)
        assertTrue(repository.saveForecast(forecast) is WeatherWriteResult.Updated)
        assertTrue(repository.saveForecast(unrelatedForecast) is WeatherWriteResult.Updated)

        assertTrue(repository.saveMapPlace("Новое название", "named", null, null) is WeatherWriteResult.Updated)
        assertEquals(named.id, repository.locationForMapPlace("named")?.id)
        assertNull(repository.cachedForecast(named.id))
        assertEquals(unrelatedForecast, repository.cachedForecast(coordinates.id))
    }

    @Test fun delayedForecastCannotOverwriteNewerCacheOrChangedLocation() = runBlocking {
        assertTrue(repository.saveMapPlace("Test", "place", 60.0, 30.0) is WeatherWriteResult.Updated)
        val location = requireNotNull(repository.locationForMapPlace("place"))
        val newer = WeatherForecast(location.id, 2000, 3000, "test", "test")
        assertTrue(repository.saveForecast(newer) is WeatherWriteResult.Updated)
        assertTrue(repository.saveForecast(newer.copy(fetchedAt = 1000)) is WeatherWriteResult.Failure)
        assertEquals(newer, repository.cachedForecast(location.id))
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                repository.saveMapPlace("Test", "place", 61.0, 31.0)
                return WeatherForecastResult.Available(newer.copy(fetchedAt = 4000))
            }
        }
        val other = WeatherRepository(storage, photos, provider)
        assertTrue(other.fetchForecast(location) is WeatherForecastResult.Failure)
        assertNull(repository.cachedForecast(location.id))
    }
}
