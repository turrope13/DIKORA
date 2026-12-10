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
