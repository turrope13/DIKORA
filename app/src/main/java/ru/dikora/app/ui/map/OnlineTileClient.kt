package ru.dikora.app.ui.map

import android.content.Context
import android.net.http.HttpResponseCache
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
        val url = URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false
            connection.useCaches = true
            connection.setRequestProperty("User-Agent", "DIKORA/1.1.0 (https://github.com/turrope13/DIKORA)")
            connection.setRequestProperty("Accept", "image/png")
            check(connection.responseCode == 200) { "Карта недоступна: HTTP ${connection.responseCode}" }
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
        const val MAX_TILE_BYTES = 1024 * 1024
    }
}
