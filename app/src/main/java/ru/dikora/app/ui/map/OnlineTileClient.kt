package ru.dikora.app.ui.map

import android.content.Context
import android.net.http.HttpResponseCache
import android.os.SystemClock
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal class OnlineTileClient(context: Context) {
    private val cacheReady = synchronized(cacheLock) {
        runCatching {
            HttpResponseCache.getInstalled()
                ?: HttpResponseCache.install(File(context.applicationContext.cacheDir, "online-map-http"), 32L * 1024 * 1024)
        }.isSuccess
    }

    suspend fun load(tile: OnlineTileCoordinates): ByteArray = withContext(Dispatchers.IO) {
        check(cacheReady) { "Кеш онлайн-карт недоступен" }
        if (SystemClock.elapsedRealtime() < blockedUntilElapsed) {
            throw OnlineTileRequestPausedException("Сервер карты временно ограничил запросы.")
        }
        val url = URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false
            connection.useCaches = true
            connection.setRequestProperty("User-Agent", "DIKORA/1.1.0 (https://github.com/turrope13/DIKORA)")
            connection.setRequestProperty("Accept", "image/png")
            val status = connection.responseCode
            if (status != 200) {
                if (status == 403 || status == 429 || status == 503) {
                    val retrySeconds = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                    val retryDate = connection.getHeaderFieldDate("Retry-After", -1L)
                    val wait = onlineTileRetryDelayMillis(status, retrySeconds, retryDate, System.currentTimeMillis())
                    synchronized(cacheLock) {
                        val now = SystemClock.elapsedRealtime()
                        blockedUntilElapsed = maxOf(blockedUntilElapsed, now + wait.coerceAtMost(Long.MAX_VALUE - now))
                    }
                    throw OnlineTileRequestPausedException("Сервер карты временно ограничил запросы: HTTP $status")
                }
                if (status == 404 || status == 410) throw OnlineTileMissingException("Тайл недоступен: HTTP $status")
                throw IOException("Карта недоступна: HTTP $status")
            }
            check(connection.contentType?.substringBefore(';')?.trim()?.equals("image/png", ignoreCase = true) == true) { "Неверный формат тайла" }
            check(connection.contentLength <= MAX_TILE_BYTES) { "Тайл превышает допустимый размер" }
            coroutineContext.ensureActive()
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    coroutineContext.ensureActive()
                    val count = input.read(buffer)
                    if (count == -1) break
                    if (count == 0) throw IOException("Чтение тайла остановилось")
                    check(output.size() + count <= MAX_TILE_BYTES) { "Тайл превышает допустимый размер" }
                    output.write(buffer, 0, count)
                }
                coroutineContext.ensureActive()
                check(output.size() > 0) { "Получен пустой тайл" }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val cacheLock = Any()
        @Volatile var blockedUntilElapsed = 0L
        const val MAX_TILE_BYTES = 1024 * 1024
    }
}
