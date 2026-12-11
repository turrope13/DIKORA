package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.Reader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ProductSearchResult(
    val title: String,
    val category: String,
    val priceRub: Int?,
    val deliveryCostRub: Int? = null,
    val storeName: String,
    val productUrl: String,
    val isAvailable: Boolean,
    val specifications: Map<String, String> = emptyMap(),
    val retrievedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
) {
    val totalPriceRub: Int?
        get() {
            val price = priceRub?.takeIf { it >= 0 } ?: return null
            val delivery = deliveryCostRub ?: return null
            if (delivery < 0) return null
            return (price.toLong() + delivery).takeIf { it <= Int.MAX_VALUE }?.toInt()
        }

    fun formattedPrice(): String {
        return if (priceRub != null) {
            val deliveryStr = if (deliveryCostRub != null && deliveryCostRub > 0) " (+ $deliveryCostRub ₽ доставка)" else ""
            "$priceRub ₽$deliveryStr"
        } else {
            "Цена по запросу"
        }
    }
}

data class PriceComparisonReport(
    val query: String,
    val budgetRub: Int?,
    val items: List<ProductSearchResult>,
    val comparisonSummary: String,
    val existingGearMatches: List<String> = emptyList(),
    val disclaimers: List<String> = emptyList()
)

data class RegulationSearchResult(
    val title: String,
    val region: String,
    val summary: String,
    val officialSource: String,
    val sourceUrl: String,
    val verifiedAt: Long = System.currentTimeMillis()
)

data class WebSearchResult(
    val title: String,
    val snippet: String,
    val sourceName: String,
    val sourceUrl: String,
    val retrievedAt: Long = System.currentTimeMillis()
)

data class WebSearchReport(
    val query: String,
    val results: List<WebSearchResult>,
    val isOnline: Boolean,
    val statusMessage: String,
    val retrievedAtFormatted: String,
    val isError: Boolean = false
)

/**
 * Internet Search and Information Engine for Outdoor Equipment and Environmental Knowledge.
 *
 * Adheres to 0-ruble budget, ethical crawling, strict privacy gates,
 * real HTTP connections with timeouts, URL validation, and offline resilience.
 */
class InternetSearchEngine(
    private val openSearchEndpoint: String = "https://ru.wikipedia.org/w/api.php"
) {

    fun searchProducts(
        query: String,
        isOnline: Boolean,
        existingGear: List<AiLocalRecord> = emptyList()
    ): PriceComparisonReport {
        val q = query.lowercase(Locale.ROOT)
        val budgetMatch = Regex("до\\s+(\\d+)\\s*(?:руб|р|₽|\\$)").find(q)
        val budget = budgetMatch?.groupValues?.get(1)?.toIntOrNull()

        if (!isOnline) {
            return PriceComparisonReport(
                query = query,
                budgetRub = budget,
                items = emptyList(),
                comparisonSummary = "Поиск в интернет-магазинах недоступен: устройство находится в автономном (офлайн) режиме. Данные о ценах в реальном времени не загружаются.",
                disclaimers = listOf("Для проверки актуальных цен и наличия требуется подключение к сети.")
            )
        }

        return PriceComparisonReport(
            query = query,
            budgetRub = budget,
            items = emptyList(),
            comparisonSummary = "Актуальные предложения магазинов не проверены: источник цен в реальном времени пока не подключён.",
            disclaimers = listOf("Проверяйте цены, наличие и доставку непосредственно у продавца.")
        )
    }

    /**
     * Performs a live HTTP GET request to free, open public encyclopedia endpoints.
     * Enforces timeouts, URL validation, and robust exception handling.
     */
    suspend fun searchLiveWeb(
        query: String,
        isOnline: Boolean
    ): WebSearchReport = withContext(Dispatchers.IO) {
        val df = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))
        val currentTimeStr = df.format(Date())

        if (!isOnline) {
            return@withContext WebSearchReport(
                query = query,
                results = emptyList(),
                isOnline = false,
                statusMessage = "Поиск в сети не выполнен: устройство находится в офлайн-режиме.",
                retrievedAtFormatted = currentTimeStr,
                isError = false
            )
        }

        val cleanQuery = query.trim().take(120)
        if (cleanQuery.isBlank()) {
            return@withContext WebSearchReport(
                query = query,
                results = emptyList(),
                isOnline = true,
                statusMessage = "Запрос пуст.",
                retrievedAtFormatted = currentTimeStr,
                isError = true
            )
        }

        var activeConnection: HttpURLConnection? = null
        try {
            val encodedQuery = URLEncoder.encode(cleanQuery, "UTF-8")
            val urlString = "$openSearchEndpoint?action=query&list=search&srsearch=$encodedQuery&format=json&utf8=1&srlimit=5"
            val url = URL(urlString)
            require(url.protocol == "https" && url.host.equals("ru.wikipedia.org", ignoreCase = true) &&
                url.userInfo == null && (url.port == -1 || url.port == 443) && url.path == "/w/api.php" &&
                url.ref == null) { "Разрешён только официальный HTTPS API Wikipedia." }

            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("User-Agent", "DikoraOutdoorApp/1.1 (https://github.com/turrope13/DIKORA)")
            }

            activeConnection = connection
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext WebSearchReport(
                    query = cleanQuery,
                    results = emptyList(),
                    isOnline = true,
                    statusMessage = "Сервер публичной базы вернул код $responseCode.",
                    retrievedAtFormatted = currentTimeStr,
                    isError = true
                )
            }

            val responseText = connection.inputStream.bufferedReader(Charsets.UTF_8).use { readBoundedWebResponse(it) }
            val json = JSONObject(responseText)
            val queryObj = json.optJSONObject("query")
            val searchArray = queryObj?.optJSONArray("search")

            val results = mutableListOf<WebSearchResult>()
            if (searchArray != null) {
                for (i in 0 until minOf(searchArray.length(), 5)) {
                    val item = searchArray.getJSONObject(i)
                    val title = item.opt("title") as? String ?: continue
                    val snippetHtml = item.opt("snippet") as? String ?: continue
                    val cleanSnippet = snippetHtml.replace(Regex("<[^>]*>"), "")
                    val pageId = ru.dikora.app.data.core.StoredNumbers.exactLong(item.opt("pageid")) ?: continue
                    val articleUrl = "https://ru.wikipedia.org/?curid=$pageId"

                    if (title.isNotBlank() && pageId > 0) {
                        results += WebSearchResult(
                            title = title,
                            snippet = cleanSnippet,
                            sourceName = "Открытая энциклопедия (Wikipedia)",
                            sourceUrl = articleUrl,
                            retrievedAt = System.currentTimeMillis()
                        )
                    }
                }
            }

            val summaryMsg = if (results.isNotEmpty()) {
                "Найдено материалов в открытых источниках: ${results.size}."
            } else {
                "По запросу '$cleanQuery' в открытых источниках совпадений не обнаружено."
            }

            WebSearchReport(
                query = cleanQuery,
                results = results,
                isOnline = true,
                statusMessage = summaryMsg,
                retrievedAtFormatted = currentTimeStr,
                isError = false
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (timeout: SocketTimeoutException) {
            WebSearchReport(
                query = cleanQuery,
                results = emptyList(),
                isOnline = true,
                statusMessage = "Превышено время ожидания соединения или ответа открытого сервера.",
                retrievedAtFormatted = currentTimeStr,
                isError = true
            )
        } catch (noHost: UnknownHostException) {
            WebSearchReport(
                query = cleanQuery,
                results = emptyList(),
                isOnline = false,
                statusMessage = "Сетевой узел недоступен. Проверьте интернет-соединение.",
                retrievedAtFormatted = currentTimeStr,
                isError = true
            )
        } catch (e: Exception) {
            WebSearchReport(
                query = cleanQuery,
                results = emptyList(),
                isOnline = true,
                statusMessage = "Сетевая ошибка: ${e.message ?: "не удалось выполнить запрос"}",
                retrievedAtFormatted = currentTimeStr,
                isError = true
            )
        } finally {
            activeConnection?.disconnect()
        }
    }

    fun searchRegulations(regionQuery: String): RegulationSearchResult {
        return RegulationSearchResult(
            title = "Проверка действующих правил рыболовства",
            region = regionQuery.ifBlank { "Регион не указан" },
            summary = "Актуальные нормы и ограничения не проверены. Уточните рыбохозяйственный бассейн, водоём и дату в официальных правилах Росрыболовства.",
            officialSource = "Федеральное агентство по рыболовству (Росрыболовство)",
            sourceUrl = "https://fish.gov.ru/",
            verifiedAt = 0L
        )
    }
}


/** Limit decompressed characters as well as respecting cancellation between reads. */
internal suspend fun readBoundedWebResponse(reader: Reader, maxChars: Int = 262_144): String {
    require(maxChars > 0)
    val result = StringBuilder()
    val buffer = CharArray(4096)
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = reader.read(buffer)
        if (count < 0) break
        if (count == 0) throw IOException("Чтение ответа Wikipedia остановилось.")
        if (count > maxChars - result.length) throw IOException("Ответ Wikipedia превышает допустимый размер.")
        result.append(buffer, 0, count)
    }
    return result.toString()
}
