package ru.dikora.app.data.knowledge.v2

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import java.io.Reader
import java.math.BigDecimal

/** Strict, read-only decoder for the v2 asset. Unknown fields are ignored; source text is never repaired. */
internal const val MAX_JSON_DEPTH = 128
private const val MAX_JSON_VALUES = 1_000_000
private const val MAX_GENERIC_ARRAY_ITEMS = 100_000
private const val MAX_PARSE_DIAGNOSTICS = 2_000
private const val MAX_SKIPPED_OPTIONAL_MEDIA = 100_000

private data class RawArticleSpan(val start: Int, val end: Int, val utf8Size: Int, val id: String?)
private data class RawArticleScan(val articles: List<RawArticleSpan>)
private enum class JsonScanKind { OBJECT, ARRAY }
private enum class JsonScanState {
    OBJECT_FIRST_KEY_OR_END, OBJECT_KEY_AFTER_COMMA, OBJECT_COLON, OBJECT_VALUE, OBJECT_AFTER_VALUE,
    ARRAY_FIRST_VALUE_OR_END, ARRAY_VALUE_AFTER_COMMA, ARRAY_AFTER_VALUE
}
private class JsonScanFrame(
    val kind: JsonScanKind,
    var state: JsonScanState,
    val depth: Int,
    val valueStart: Int,
    val isArticlesArray: Boolean = false,
    val isArticleObject: Boolean = false,
    var keyIsArticles: Boolean = false,
    var keyIsId: Boolean = false,
    var articleId: String? = null
)
private class JsonScanDepthExceeded : Exception()
private class JsonScanValueLimitExceeded : Exception()
private class JsonScanFailure(message: String) : Exception(message)

object KnowledgeV2Parser {

    fun parse(
        json: String,
        context: KnowledgeV2ValidationContext = KnowledgeV2ValidationContext()
    ): KnowledgeV2ParseResult {
        val decodeIssues = mutableListOf<ValidationIssue>()
        if (json.length > KnowledgeV2Limits.MAX_CATALOG_BYTES) {
            return failure("json.catalog_size", "JSON превышает лимит 50 MiB.", "root")
        }
        if (utf8LengthAtMost(json, KnowledgeV2Limits.MAX_CATALOG_BYTES) > KnowledgeV2Limits.MAX_CATALOG_BYTES) {
            return failure("json.catalog_size", "JSON превышает лимит 50 MiB.", "root")
        }
        // Locate Article spans iteratively before model decoding. Oversized spans are replaced
        // in a bounded Reader view so no JsonValue tree is built for those Article objects.
        val rawArticleScan = try {
            scanRawArticleSpans(json) ?: return failure(
                "root.required_array", "Корневой объект должен содержать массив articles.", "articles"
            )
        } catch (_: JsonScanDepthExceeded) {
            return failure("json.depth_limit", "Превышена максимальная глубина JSON.", "root")
        } catch (_: JsonScanValueLimitExceeded) {
            return failure("json.value_limit", "Превышен лимит JSON values.", "root")
        } catch (error: JsonScanFailure) {
            return failure("json.invalid", error.message ?: "Некорректная или усечённая JSON-грамматика.", "root")
        }

        val oversizedArticleSpans = rawArticleScan.articles.filter {
            it.utf8Size > KnowledgeV2Limits.MAX_ARTICLE_BYTES
        }
        val root = try {
            StrictJsonReader.read(json, oversizedArticleSpans)
        } catch (error: StrictJsonException) {
            return failure("json.invalid", error.message ?: "Повреждённый JSON.", "root")
        } catch (error: Exception) {
            return failure("json.invalid", error.message ?: "Не удалось разобрать JSON.", "root")
        }
        val rootObject = root as? JsonValue.ObjectValue
            ?: return failure("root.type", "Корень документа должен быть JSON object.", "root")

        val schemaVersion = try {
            rootObject.requiredInt("schemaVersion", "schemaVersion")
        } catch (error: DecodeException) {
            return failure("root.schema_version", error.message ?: "Некорректный schemaVersion.", error.path)
        }
        if (schemaVersion != 2) return failure("root.schema_version", "Поддерживается только schemaVersion 2.", "schemaVersion")

        val revision = try {
            rootObject.requiredInt("revision", "revision")
        } catch (error: DecodeException) {
            return failure("root.revision", error.message ?: "Некорректный revision.", error.path)
        }
        if (revision <= 0) return failure("root.revision", "revision должен быть положительным целым числом.", "revision")

        val rootArrays = try {
            listOf("taxonomy", "tags", "entities", "synonyms", "sources", "articles").associateWith { key ->
                rootObject.requiredArray(key, key)
            }
        } catch (error: DecodeException) {
            return failure("root.required_array", error.message ?: "Некорректный обязательный массив.", error.path)
        }

        val rawDuplicate = findRawGlobalIdDuplicates(rootArrays)
        if (rawDuplicate != null) return failure("catalog.duplicate_id", "Повтор ID в глобальном registry: ${rawDuplicate.second}.", rawDuplicate.first)
        val taxonomy = try {
            rootArrays.getValue("taxonomy").mapIndexed { index, value ->
                value.asObject("taxonomy[$index]").toTaxonomy("taxonomy[$index]")
            }
        } catch (error: DecodeException) {
            return failure("taxonomy.invalid", error.message ?: "Повреждён глобальный taxonomy registry.", error.path)
        }

        if (taxonomy.size > KnowledgeV2Limits.MAX_TAXONOMY) {
            return failure("catalog.array_limit", "taxonomy превышает лимит.", "taxonomy")
        }
        if (rootArrays.getValue("tags").size > KnowledgeV2Limits.MAX_TAGS ||
            rootArrays.getValue("entities").size > KnowledgeV2Limits.MAX_ENTITIES ||
            rootArrays.getValue("synonyms").size > KnowledgeV2Limits.MAX_SYNONYMS ||
            rootArrays.getValue("sources").size > KnowledgeV2Limits.MAX_SOURCES ||
            rootArrays.getValue("articles").size > KnowledgeV2Limits.MAX_CATALOG_ARTICLES
        ) {
            return failure("catalog.array_limit", "Один или несколько root arrays превышают лимит контракта.", "root")
        }

        val tags = decodeRecords(rootArrays.getValue("tags"), "tags", decodeIssues, ValidationSeverity.RECORD_ERROR) { value, path ->
            value.asObject(path).toTag(path)
        }
        val entities = decodeRecords(rootArrays.getValue("entities"), "entities", decodeIssues, ValidationSeverity.RECORD_ERROR) { value, path ->
            value.asObject(path).toEntity(path)
        }
        val synonyms = decodeRecords(rootArrays.getValue("synonyms"), "synonyms", decodeIssues, ValidationSeverity.WARNING) { value, path ->
            value.asObject(path).toSynonym(path)
        }
        val sources = decodeRecords(rootArrays.getValue("sources"), "sources", decodeIssues, ValidationSeverity.RECORD_ERROR) { value, path ->
            value.asObject(path).toSource(path)
        }
        val articles = mutableListOf<Article>()
        rootArrays.getValue("articles").forEachIndexed { index, value ->
            val path = "articles[$index]"
            val objectValue = value as? JsonValue.ObjectValue
            val id = (objectValue?.values?.get("id") as? JsonValue.StringValue)?.value
            val rawArticle = rawArticleScan?.articles?.getOrNull(index)
            if (rawArticle != null && rawArticle.utf8Size > KnowledgeV2Limits.MAX_ARTICLE_BYTES) {
                addDiagnostic(decodeIssues, ValidationIssue(
                    "json.article_size", "Исходный JSON-фрагмент Article превышает лимит 1 MiB.", path,
                    ValidationSeverity.ARTICLE_ERROR, rawArticle.id ?: id
                ))
            } else {
                val preflight = objectValue?.let { collectArticleShapeIssues(it, path, id) }.orEmpty()
                if (preflight.isNotEmpty()) {
                    preflight.forEach { addDiagnostic(decodeIssues, it) }
                } else {
                    try {
                        articles += (objectValue ?: throw DecodeException(path, "Ожидался JSON object.", id))
                            .toArticle(path, decodeIssues)
                    } catch (error: DecodeException) {
                        addDiagnostic(decodeIssues, ValidationIssue(
                            "json.record_decode", error.message ?: "Запись не разобрана.", error.path,
                            ValidationSeverity.ARTICLE_ERROR, error.articleId ?: id
                        ))
                    }
                }
            }
        }

        val catalog = KnowledgeV2Catalog(
            schemaVersion = schemaVersion,
            revision = revision,
            taxonomy = taxonomy,
            tags = tags,
            entities = entities,
            synonyms = synonyms,
            sources = sources,
            articles = articles
        )
        val validation = KnowledgeV2Validator.validate(catalog, context)
        val allIssues = (decodeIssues + validation.issues)
            .distinctBy { Triple(it.code, it.path, it.articleId) }
        val mergedIssues = if (allIssues.size <= MAX_PARSE_DIAGNOSTICS) allIssues else {
            allIssues.take(MAX_PARSE_DIAGNOSTICS - 1) + ValidationIssue(
                "json.diagnostics_limit", "Достигнут общий лимит диагностики; каталог закрыт fail-closed.",
                "root", ValidationSeverity.FATAL_CATALOG
            )
        }
        val undecodedIds = decodeIssues.filter { it.severity == ValidationSeverity.ARTICLE_ERROR }.mapNotNull { it.articleId }.toSet()
        val hasParserFatal = mergedIssues.any { it.severity == ValidationSeverity.FATAL_CATALOG }
        val report = validation.copy(
            issues = mergedIssues,
            effectiveVerificationStatuses = validation.effectiveVerificationStatuses.mapValues { (_, status) ->
                if (hasParserFatal) EffectiveVerificationStatus.UNVERIFIED else status
            },
            synonymIndex = if (hasParserFatal) emptyMap() else validation.synonymIndex,
            usableSynonymIndices = if (hasParserFatal) emptySet() else validation.usableSynonymIndices,
            usableArticleIds = if (hasParserFatal) emptySet() else validation.usableArticleIds - undecodedIds,
            usableSourceIds = if (hasParserFatal) emptySet() else validation.usableSourceIds,
            usableEntityIds = if (hasParserFatal) emptySet() else validation.usableEntityIds,
            usableTagIds = if (hasParserFatal) emptySet() else validation.usableTagIds,
            offlineCompleteness = if (hasParserFatal) emptyMap() else validation.offlineCompleteness,
            invalidMediaAssetIds = validation.invalidMediaAssetIds + decodeIssues.mapNotNull { it.recordId }
        )
        return if (report.hasFatalCatalogError) KnowledgeV2ParseResult.Failure(report)
        else KnowledgeV2ParseResult.Success(catalog, report)
    }

    private fun failure(code: String, message: String, path: String): KnowledgeV2ParseResult.Failure =
        KnowledgeV2ParseResult.Failure(
            KnowledgeV2ValidationReport(
                issues = listOf(ValidationIssue(code, message, path, ValidationSeverity.FATAL_CATALOG)),
                effectiveVerificationStatuses = emptyMap()
            )
        )

    private fun <T> decodeRecords(
        values: List<JsonValue>,
        name: String,
        issues: MutableList<ValidationIssue>,
        severity: ValidationSeverity,
        decode: (JsonValue, String) -> T
    ): List<T> {
        val result = mutableListOf<T>()
        values.forEachIndexed { index, value ->
            val path = "$name[$index]"
            try {
                result += decode(value, path)
            } catch (error: DecodeException) {
                addDiagnostic(issues, ValidationIssue(
                    code = "json.record_decode",
                    message = error.message ?: "Запись не разобрана.",
                    path = error.path,
                    severity = severity,
                    articleId = error.articleId
                ))
            }
        }
        return result
    }

    private fun findRawGlobalIdDuplicates(arrays: Map<String, List<JsonValue>>): Pair<String, String>? {
        fun duplicate(values: List<String>, path: String): Pair<String, String>? {
            val seen = mutableSetOf<String>()
            values.forEachIndexed { index, id -> if (!seen.add(id)) return "$path[$index].id" to id }
            return null
        }
        val taxonomySeen = mutableSetOf<String>()
        arrays.getValue("taxonomy").forEachIndexed { index, value ->
            val obj = value as? JsonValue.ObjectValue ?: return@forEachIndexed
            val id = (obj.values["id"] as? JsonValue.StringValue)?.value
            if (id != null && !taxonomySeen.add(id)) return "taxonomy[$index].id" to id
            val subcategories = obj.values["subcategories"] as? JsonValue.ArrayValue
            subcategories?.values?.forEachIndexed { subIndex, subValue ->
                val sub = subValue as? JsonValue.ObjectValue ?: return@forEachIndexed
                val subId = (sub.values["id"] as? JsonValue.StringValue)?.value ?: return@forEachIndexed
                if (!taxonomySeen.add(subId)) return "taxonomy[$index].subcategories[$subIndex].id" to subId
            }
        }
        listOf("tags", "entities", "sources", "articles").forEach { registry ->
            val ids = arrays.getValue(registry).mapNotNull { value ->
                ((value as? JsonValue.ObjectValue)?.values?.get("id") as? JsonValue.StringValue)?.value
            }
            duplicate(ids, registry)?.let { return it }
        }
        return null
    }




}

private sealed interface JsonValue {
    data class ObjectValue(val values: LinkedHashMap<String, JsonValue>) : JsonValue
    data class ArrayValue(val values: List<JsonValue>, val exceededMediaLimit: Boolean = false) : JsonValue
    data class StringValue(val value: String) : JsonValue
    data class NumberValue(val raw: String) : JsonValue
    data class BooleanValue(val value: Boolean) : JsonValue
    data object NullValue : JsonValue
}

private class StrictJsonException(message: String) : Exception(message)
private class DecodeException(val path: String, message: String, val articleId: String? = null) : Exception(message)

private object StrictJsonReader {
    fun read(text: String, oversizedArticles: List<RawArticleSpan> = emptyList()): JsonValue {
        val source: Reader = if (oversizedArticles.isEmpty()) StringReader(text)
            else ArticleOmittingReader(text, oversizedArticles)
        val reader = JsonReader(source)
        reader.setLenient(false)
        val valueCount = intArrayOf(0)
        val skippedMediaValues = intArrayOf(0)
        reader.use { jsonReader ->
            val value = readValue(jsonReader, 0, "root", valueCount, skippedMediaValues)
            if (jsonReader.peek() != JsonToken.END_DOCUMENT) throw StrictJsonException("После root найден лишний JSON content.")
            return value
        }
    }

    private fun readValue(
        reader: JsonReader,
        depth: Int,
        path: String,
        valueCount: IntArray,
        skippedMediaValues: IntArray
    ): JsonValue {
        if (depth > MAX_JSON_DEPTH) throw StrictJsonException("Превышена максимальная глубина JSON.")
        valueCount[0]++
        if (valueCount[0] > MAX_JSON_VALUES) throw StrictJsonException("Превышен лимит JSON values.")
        return when (reader.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                reader.beginObject()
                val values = linkedMapOf<String, JsonValue>()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    if (values.containsKey(name)) throw StrictJsonException("Повтор ключа '$name' в $path.")
                    values[name] = readValue(reader, depth + 1, "$path.$name", valueCount, skippedMediaValues)
                }
                reader.endObject()
                JsonValue.ObjectValue(values)
            }
            JsonToken.BEGIN_ARRAY -> {
                reader.beginArray()
                val values = mutableListOf<JsonValue>()
                val maxItems = arrayLimitForPath(path)
                var mediaOverflow = false
                while (reader.hasNext()) {
                    if (values.size >= maxItems) {
                        if (path.endsWith(".media")) {
                            skippedMediaValues[0]++
                            if (skippedMediaValues[0] > MAX_SKIPPED_OPTIONAL_MEDIA) {
                                throw StrictJsonException("Слишком много лишних media entries; безопасный лимит пропуска превышен.")
                            }
                            reader.skipValue()
                            mediaOverflow = true
                            continue
                        }
                        throw StrictJsonException("Массив $path превышает лимит $maxItems элементов.")
                    }
                    values += readValue(reader, depth + 1, "$path[${values.size}]", valueCount, skippedMediaValues)
                }
                reader.endArray()
                JsonValue.ArrayValue(values, mediaOverflow)
            }
            JsonToken.STRING -> JsonValue.StringValue(reader.nextString())
            JsonToken.NUMBER -> JsonValue.NumberValue(reader.nextString())
            JsonToken.BOOLEAN -> JsonValue.BooleanValue(reader.nextBoolean())
            JsonToken.NULL -> { reader.nextNull(); JsonValue.NullValue }
            else -> throw StrictJsonException("Недопустимый JSON token в $path.")
        }
    }
}

private fun JsonValue.asObject(path: String): JsonValue.ObjectValue = this as? JsonValue.ObjectValue
    ?: throw DecodeException(path, "Ожидался JSON object.")

private fun JsonValue.asArray(path: String): List<JsonValue> = (this as? JsonValue.ArrayValue)?.values
    ?: throw DecodeException(path, "Ожидался JSON array.")

private fun JsonValue.ObjectValue.requiredValue(key: String, path: String): JsonValue =
    values[key] ?: throw DecodeException("$path.$key", "Обязательное поле отсутствует.", rawArticleId())

private fun JsonValue.ObjectValue.requiredString(key: String, path: String): String =
    (requiredValue(key, path) as? JsonValue.StringValue)?.value
        ?: throw DecodeException("$path.$key", "Ожидалась string.", rawArticleId())

private fun JsonValue.ObjectValue.nullableString(key: String, path: String): String? = when (val value = requiredValue(key, path)) {
    JsonValue.NullValue -> null
    is JsonValue.StringValue -> value.value
    else -> throw DecodeException("$path.$key", "Ожидалась string или null.", rawArticleId())
}

private fun JsonValue.ObjectValue.optionalNullableString(key: String, path: String): String? =
    if (key !in values) null else nullableString(key, path)

private fun JsonValue.ObjectValue.requiredBoolean(key: String, path: String): Boolean =
    (requiredValue(key, path) as? JsonValue.BooleanValue)?.value
        ?: throw DecodeException("$path.$key", "Ожидался boolean.", rawArticleId())

private fun JsonValue.ObjectValue.requiredArray(key: String, path: String): List<JsonValue> =
    requiredValue(key, path).asArray("$path.$key")

private fun JsonValue.ObjectValue.optionalArray(key: String, path: String): List<JsonValue> =
    if (key !in values) emptyList() else requiredArray(key, path)

private fun JsonValue.ObjectValue.requiredInt(key: String, path: String): Int {
    val number = requiredValue(key, path) as? JsonValue.NumberValue
        ?: throw DecodeException("$path.$key", "Ожидался integer.", rawArticleId())
    if (!number.raw.matches(Regex("^-?(0|[1-9][0-9]*)$"))) throw DecodeException("$path.$key", "Ожидался JSON integer без дробной части.", rawArticleId())
    return try { BigDecimal(number.raw).intValueExact() }
    catch (_: Exception) { throw DecodeException("$path.$key", "Integer вне допустимого диапазона.", rawArticleId()) }
}

private fun JsonValue.ObjectValue.requiredLong(key: String, path: String): Long {
    val number = requiredValue(key, path) as? JsonValue.NumberValue
        ?: throw DecodeException("$path.$key", "Ожидался integer.", rawArticleId())
    if (!number.raw.matches(Regex("^-?(0|[1-9][0-9]*)$"))) throw DecodeException("$path.$key", "Ожидался JSON integer без дробной части.", rawArticleId())
    return try { BigDecimal(number.raw).longValueExact() }
    catch (_: Exception) { throw DecodeException("$path.$key", "Integer вне допустимого диапазона.", rawArticleId()) }
}

private fun JsonValue.ObjectValue.rawArticleId(): String? = (values["id"] as? JsonValue.StringValue)?.value

private fun JsonValue.ObjectValue.toTaxonomy(path: String): Taxonomy {
    val subcategories = requiredArray("subcategories", path).mapIndexed { index, value ->
        val childPath = "$path.subcategories[$index]"
        val child = value.asObject(childPath)
        Subcategory(child.requiredString("id", childPath), child.requiredString("label", childPath))
    }
    val types = requiredArray("allowedArticleTypes", path).mapIndexed { index, value ->
        parseEnum<ArticleType>(value, "$path.allowedArticleTypes[$index]")
    }
    return Taxonomy(requiredString("id", path), requiredString("label", path), subcategories, types)
}

private fun JsonValue.ObjectValue.toTag(path: String) = Tag(requiredString("id", path), requiredString("label", path))

private fun JsonValue.ObjectValue.toEntity(path: String): Entity = Entity(
    id = requiredString("id", path),
    entityType = parseEnum(requiredValue("entityType", path), "$path.entityType"),
    canonicalName = requiredString("canonicalName", path),
    scientificName = nullableString("scientificName", path)
)

private fun JsonValue.ObjectValue.toSynonym(path: String): Synonym = Synonym(
    term = requiredString("term", path),
    language = requiredString("language", path),
    targetType = parseEnum(requiredValue("targetType", path), "$path.targetType"),
    targetId = requiredString("targetId", path)
)

private fun JsonValue.ObjectValue.toSource(path: String): Source = Source(
    id = requiredString("id", path),
    title = requiredString("title", path),
    url = nullableString("url", path),
    sourceType = parseEnum(requiredValue("sourceType", path), "$path.sourceType"),
    organizationOrAuthor = nullableString("organizationOrAuthor", path),
    regionScopes = optionalArray("regionScopes", path).mapIndexed { index, value -> value.asObject("$path.regionScopes[$index]").toRegionScope("$path.regionScopes[$index]") },
    accessedAt = nullableString("accessedAt", path),
    checkedAt = nullableString("checkedAt", path),
    sourceStatus = parseEnum(requiredValue("sourceStatus", path), "$path.sourceStatus"),
    limitations = requiredString("limitations", path)
)

private fun JsonValue.ObjectValue.toRegionScope(path: String): RegionScope = RegionScope(
    id = requiredString("id", path),
    countryCode = nullableString("countryCode", path),
    adminRegionId = nullableString("adminRegionId", path),
    territoryId = nullableString("territoryId", path),
    label = requiredString("label", path),
    applicabilityNote = requiredString("applicabilityNote", path),
    validityStatus = parseEnum(requiredValue("validityStatus", path), "$path.validityStatus"),
    validFrom = nullableString("validFrom", path),
    validTo = nullableString("validTo", path)
)

private fun JsonValue.ObjectValue.toSeasonScope(path: String): SeasonScope = SeasonScope(
    id = requiredString("id", path),
    seasonId = parseSeason(requiredValue("seasonId", path), "$path.seasonId"),
    regionScopeId = nullableString("regionScopeId", path),
    startMonth = nullableInt("startMonth", path),
    endMonth = nullableInt("endMonth", path),
    note = requiredString("note", path)
)

private fun JsonValue.ObjectValue.nullableInt(key: String, path: String): Int? = when (val value = requiredValue(key, path)) {
    JsonValue.NullValue -> null
    is JsonValue.NumberValue -> {
        if (!value.raw.matches(Regex("^-?(0|[1-9][0-9]*)$"))) throw DecodeException("$path.$key", "Ожидался integer или null.", rawArticleId())
        try { BigDecimal(value.raw).intValueExact() }
        catch (_: Exception) { throw DecodeException("$path.$key", "Integer вне допустимого диапазона.", rawArticleId()) }
    }
    else -> throw DecodeException("$path.$key", "Ожидался integer или null.", rawArticleId())
}

private fun JsonValue.ObjectValue.toArticleLink(path: String): ArticleLink = ArticleLink(
    articleId = requiredString("articleId", path),
    relationType = parseEnum(requiredValue("relationType", path), "$path.relationType")
)

private fun JsonValue.ObjectValue.toArticleSourceLink(path: String): ArticleSourceLink = ArticleSourceLink(
    sourceId = requiredString("sourceId", path),
    relation = parseEnum(requiredValue("relation", path), "$path.relation"),
    supportsBlockIds = requiredArray("supportsBlockIds", path).mapIndexed { index, value -> value.asString("$path.supportsBlockIds[$index]") },
    supportsRegionScopeIds = requiredArray("supportsRegionScopeIds", path).mapIndexed { index, value -> value.asString("$path.supportsRegionScopeIds[$index]") },
    supportsSeasonScopeIds = requiredArray("supportsSeasonScopeIds", path).mapIndexed { index, value -> value.asString("$path.supportsSeasonScopeIds[$index]") },
    limitations = requiredString("limitations", path)
)

private fun JsonValue.ObjectValue.toMediaAsset(path: String): MediaAsset = MediaAsset(
    id = requiredString("id", path),
    assetPath = requiredString("assetPath", path),
    caption = nullableString("caption", path),
    altText = requiredString("altText", path),
    mimeType = requiredString("mimeType", path),
    width = requiredInt("width", path),
    height = requiredInt("height", path),
    byteSize = requiredLong("byteSize", path),
    credit = requiredString("credit", path),
    license = requiredString("license", path),
    sha256 = requiredString("sha256", path)
)

private fun JsonValue.ObjectValue.toOfflineAvailability(path: String): OfflineAvailability = OfflineAvailability(
    textBundled = requiredBoolean("textBundled", path),
    requiredAssetIds = requiredArray("requiredAssetIds", path).mapIndexed { index, value -> value.asString("$path.requiredAssetIds[$index]") }
)

private fun collectArticleShapeIssues(
    value: JsonValue.ObjectValue,
    path: String,
    articleId: String?
): List<ValidationIssue> {
    val result = mutableListOf<ValidationIssue>()
    fun add(field: String, expected: String) {
        result += ValidationIssue("json.field_shape", "Ожидалось $expected.", "$path.$field", ValidationSeverity.ARTICLE_ERROR, articleId)
    }
    val requiredStrings = listOf("id", "type", "title", "summary", "primaryCategoryId", "verificationStatus", "lifecycle")
    requiredStrings.forEach { field -> if (value.values[field] !is JsonValue.StringValue) add(field, "string") }
    val requiredArrays = listOf("contentBlocks")
    requiredArrays.forEach { field -> if (value.values[field] !is JsonValue.ArrayValue) add(field, "array") }
    val optionalArrays = listOf("tagIds", "regionScopes", "seasonality", "relatedArticles", "sourceRefs")
    optionalArrays.forEach { field ->
        if (field in value.values && value.values[field] !is JsonValue.ArrayValue) add(field, "array when present")
    }
    listOf("verifiedAt", "verificationNote").forEach { field ->
        if (field !in value.values || (value.values[field] !is JsonValue.StringValue && value.values[field] != JsonValue.NullValue)) {
            add(field, "string or null")
        }
    }
    listOf("subcategoryId", "canonicalEntityId").forEach { field ->
        if (field in value.values && value.values[field] !is JsonValue.StringValue && value.values[field] != JsonValue.NullValue) add(field, "string or null")
    }
    val revision = value.values["revision"]
    if (revision !is JsonValue.NumberValue || !revision.raw.matches(Regex("^-?(0|[1-9][0-9]*)$"))) add("revision", "integer")
    val offline = value.values["offlineAvailability"]
    if (offline !is JsonValue.ObjectValue) add("offlineAvailability", "object")
    else {
        if (offline.values["textBundled"] !is JsonValue.BooleanValue) add("offlineAvailability.textBundled", "boolean")
        if (offline.values["requiredAssetIds"] !is JsonValue.ArrayValue) add("offlineAvailability.requiredAssetIds", "array")
    }
    val scopeReview = value.values["editorialScopeReview"]
    if (scopeReview != null && scopeReview != JsonValue.NullValue && scopeReview !is JsonValue.ObjectValue) add("editorialScopeReview", "object or null")
    return result
}

private fun JsonValue.ObjectValue.toArticle(path: String, diagnostics: MutableList<ValidationIssue>): Article {
    val articleId = requiredString("id", path)
    try {
        val blocks = requiredArray("contentBlocks", path).mapIndexed { index, value ->
            val blockPath = "$path.contentBlocks[$index]"
            val block = value.asObject(blockPath)
            val id = block.requiredString("id", blockPath)
            val typeText = block.requiredString("type", blockPath)
            when (typeText) {
                "heading" -> HeadingBlock(id, block.requiredInt("level", blockPath), block.requiredString("text", blockPath))
                "paragraph" -> ParagraphBlock(id, block.requiredString("text", blockPath))
                "list" -> ListBlock(
                    id,
                    block.requiredBoolean("ordered", blockPath),
                    block.requiredArray("items", blockPath).mapIndexed { itemIndex, item -> item.asString("$blockPath.items[$itemIndex]") }
                )
                "recommendation" -> RecommendationBlock(id, block.requiredString("text", blockPath), block.nullableString("appliesWhen", blockPath))
                "warning" -> WarningBlock(
                    id,
                    parseEnum(block.requiredValue("severity", blockPath), "$blockPath.severity"),
                    block.requiredString("text", blockPath)
                )
                "steps" -> StepsBlock(
                    id,
                    block.requiredArray("steps", blockPath).mapIndexed { stepIndex, stepValue ->
                        val stepPath = "$blockPath.steps[$stepIndex]"
                        Step(stepValue.asObject(stepPath).requiredString("text", stepPath))
                    }
                )
                "table" -> TableBlock(
                    id,
                    block.requiredArray("columns", blockPath).mapIndexed { columnIndex, column -> column.asString("$blockPath.columns[$columnIndex]") },
                    block.requiredArray("rows", blockPath).mapIndexed { rowIndex, row ->
                        row.asArray("$blockPath.rows[$rowIndex]").mapIndexed { cellIndex, cell -> cell.asString("$blockPath.rows[$rowIndex][$cellIndex]") }
                    }
                )
                else -> throw DecodeException("$blockPath.type", "Неизвестный обязательный ContentBlock type '$typeText'.", articleId)
            }
        }
        val offline = requiredValue("offlineAvailability", path).asObject("$path.offlineAvailability").toOfflineAvailability("$path.offlineAvailability")
        val editorialReview = try {
            optionalEditorialScopeReview(path)
        } catch (error: DecodeException) {
            addDiagnostic(diagnostics, ValidationIssue(
                "json.editorial_review_decode", error.message ?: "Editorial scope review не разобран.", error.path,
                ValidationSeverity.WARNING, articleId
            ))
            null
        }
        return Article(
            id = articleId,
            type = parseEnum(requiredValue("type", path), "$path.type"),
            title = requiredString("title", path),
            summary = requiredString("summary", path),
            contentBlocks = blocks,
            primaryCategoryId = requiredString("primaryCategoryId", path),
            subcategoryId = optionalNullableString("subcategoryId", path),
            tagIds = optionalArray("tagIds", path).mapIndexed { index, value -> value.asString("$path.tagIds[$index]") },
            canonicalEntityId = optionalNullableString("canonicalEntityId", path),
            regionScopes = optionalArray("regionScopes", path).mapIndexed { index, value -> value.asObject("$path.regionScopes[$index]").toRegionScope("$path.regionScopes[$index]") },
            seasonality = optionalArray("seasonality", path).mapIndexed { index, value -> value.asObject("$path.seasonality[$index]").toSeasonScope("$path.seasonality[$index]") },
            relatedArticles = optionalArray("relatedArticles", path).mapIndexed { index, value -> value.asObject("$path.relatedArticles[$index]").toArticleLink("$path.relatedArticles[$index]") },
            sourceRefs = optionalArray("sourceRefs", path).mapIndexed { index, value -> value.asObject("$path.sourceRefs[$index]").toArticleSourceLink("$path.sourceRefs[$index]") },
            verificationStatus = parseEnum(requiredValue("verificationStatus", path), "$path.verificationStatus"),
            verifiedAt = nullableString("verifiedAt", path),
            verificationNote = nullableString("verificationNote", path),
            revision = requiredInt("revision", path),
            offlineAvailability = offline,
            media = decodeMediaAssets(path, articleId, diagnostics),
            lifecycle = parseEnum(requiredValue("lifecycle", path), "$path.lifecycle"),
            editorialScopeReview = editorialReview
        )
    } catch (error: DecodeException) {
        throw DecodeException(error.path, error.message ?: "Invalid Article.", error.articleId ?: articleId)
    }
}

private fun JsonValue.ObjectValue.decodeMediaAssets(
    path: String,
    articleId: String,
    diagnostics: MutableList<ValidationIssue>
): List<MediaAsset> {
    val raw = values["media"] ?: return emptyList()
    val array = raw as? JsonValue.ArrayValue
    if (array == null) {
        addDiagnostic(diagnostics, ValidationIssue(
            "json.media_decode", "Поле media не является массивом; текст статьи сохранён.", "$path.media",
            ValidationSeverity.MEDIA_ERROR, articleId
        ))
        return emptyList()
    }
    if (array.exceededMediaLimit) {
        addDiagnostic(diagnostics, ValidationIssue(
            "json.media_limit", "Часть необязательных MediaAsset пропущена по лимиту; текст статьи сохранён.", "$path.media",
            ValidationSeverity.MEDIA_ERROR, articleId
        ))
    }
    val result = mutableListOf<MediaAsset>()
    array.values.forEachIndexed { index, value ->
        val mediaPath = "$path.media[$index]"
        try {
            result += value.asObject(mediaPath).toMediaAsset(mediaPath)
        } catch (error: DecodeException) {
            val mediaId = ((value as? JsonValue.ObjectValue)?.values?.get("id") as? JsonValue.StringValue)?.value
            addDiagnostic(diagnostics, ValidationIssue(
                "json.media_decode", error.message ?: "MediaAsset не разобран.", error.path,
                ValidationSeverity.MEDIA_ERROR, articleId, mediaId
            ))
        }
    }
    return result
}

private fun JsonValue.ObjectValue.optionalEditorialScopeReview(path: String): EditorialScopeReview? {
    if ("editorialScopeReview" !in values || values["editorialScopeReview"] == JsonValue.NullValue) return null
    val obj = values["editorialScopeReview"]!!.asObject("$path.editorialScopeReview")
    fun confirmation(key: String): EditorialConfirmation? {
        if (key !in obj.values || obj.values[key] == JsonValue.NullValue) return null
        val p = "$path.editorialScopeReview.$key"
        val value = obj.values[key]!!.asObject(p)
        return EditorialConfirmation(
            reviewerId = value.requiredString("reviewerId", p),
            confirmedAt = value.requiredString("confirmedAt", p),
            verificationNoteSha256 = value.requiredString("verificationNoteSha256", p),
            articleRevision = value.values["articleRevision"]?.let { value.requiredInt("articleRevision", p) } ?: 0,
            scopeSha256 = value.optionalNullableString("scopeSha256", p).orEmpty(),
            claimsSha256 = value.optionalNullableString("claimsSha256", p).orEmpty()
        )
    }
    val noEndEvidence = if ("noEndDateEvidence" !in obj.values) emptyList() else
        obj.requiredArray("noEndDateEvidence", "$path.editorialScopeReview").mapIndexed { index, item ->
            val p = "$path.editorialScopeReview.noEndDateEvidence[$index]"
            val evidence = item.asObject(p)
            NoEndDateEditorialEvidence(
                regionScopeId = evidence.requiredString("regionScopeId", p),
                sourceId = evidence.requiredString("sourceId", p),
                reviewerId = evidence.requiredString("reviewerId", p),
                confirmedAt = evidence.requiredString("confirmedAt", p),
                verificationNoteSha256 = evidence.requiredString("verificationNoteSha256", p),
                articleRevision = evidence.values["articleRevision"]?.let { evidence.requiredInt("articleRevision", p) } ?: 0,
                scopeSha256 = evidence.optionalNullableString("scopeSha256", p).orEmpty(),
                claimsSha256 = evidence.optionalNullableString("claimsSha256", p).orEmpty(),
                sourceLinkSha256 = evidence.optionalNullableString("sourceLinkSha256", p).orEmpty()
            )
        }
    val safetyReview = if ("competentSafetyReview" !in obj.values || obj.values["competentSafetyReview"] == JsonValue.NullValue) null else {
        val p = "$path.editorialScopeReview.competentSafetyReview"
        val evidence = obj.values["competentSafetyReview"]!!.asObject(p)
        CompetentSafetyReviewEvidence(
            reviewerId = evidence.requiredString("reviewerId", p),
            reviewedAt = evidence.requiredString("reviewedAt", p),
            articleRevision = evidence.requiredInt("articleRevision", p),
            reviewedBlockIds = evidence.requiredArray("reviewedBlockIds", p).mapIndexed { index, id -> id.asString("$p.reviewedBlockIds[$index]") },
            verificationNoteSha256 = evidence.requiredString("verificationNoteSha256", p),
            reviewedFingerprintSha256 = evidence.optionalNullableString("reviewedFingerprintSha256", p).orEmpty()
        )
    }
    val unknownCountryEvidence = if ("unknownCountryEvidence" !in obj.values) emptyList() else
        obj.requiredArray("unknownCountryEvidence", "$path.editorialScopeReview").mapIndexed { index, item ->
            val p = "$path.editorialScopeReview.unknownCountryEvidence[$index]"
            val evidence = item.asObject(p)
            UnknownCountryEditorialEvidence(
                regionScopeId = evidence.requiredString("regionScopeId", p),
                reviewerId = evidence.requiredString("reviewerId", p),
                reviewedAt = evidence.requiredString("reviewedAt", p),
                articleRevision = evidence.requiredInt("articleRevision", p),
                verificationNoteSha256 = evidence.requiredString("verificationNoteSha256", p),
                regionScopeSha256 = evidence.optionalNullableString("regionScopeSha256", p).orEmpty(),
                claimsSha256 = evidence.optionalNullableString("claimsSha256", p).orEmpty()
            )
        }
    return EditorialScopeReview(
        noRegionalClaims = confirmation("noRegionalClaims"),
        noSeasonalClaims = confirmation("noSeasonalClaims"),
        noEndDateEvidence = noEndEvidence,
        competentSafetyReview = safetyReview,
        unknownCountryEvidence = unknownCountryEvidence
    )
}

private fun addDiagnostic(issues: MutableList<ValidationIssue>, issue: ValidationIssue) {
    if (issues.size < MAX_PARSE_DIAGNOSTICS) {
        issues += issue
    } else if (issues.none { it.code == "json.diagnostics_limit" }) {
        issues[MAX_PARSE_DIAGNOSTICS - 1] = ValidationIssue(
            "json.diagnostics_limit", "Достигнут лимит диагностики декодирования; каталог закрыт fail-closed.",
            "root", ValidationSeverity.FATAL_CATALOG
        )
    }
}

private fun utf8LengthAtMost(value: String, limit: Int): Long {
    var bytes = 0L
    var index = 0
    while (index < value.length && bytes <= limit) {
        val c = value[index]
        val count = when {
            c.code <= 0x7f -> 1
            c.code <= 0x7ff -> 2
            Character.isHighSurrogate(c) && index + 1 < value.length && Character.isLowSurrogate(value[index + 1]) -> { index++; 4 }
            Character.isSurrogate(c) -> 1
            else -> 3
        }
        bytes += count
        index++
    }
    return bytes
}

private fun utf8LengthRange(value: String, start: Int, end: Int, limit: Int): Int {
    var bytes = 0
    var index = start
    while (index < end && bytes <= limit) {
        val c = value[index]
        bytes += when {
            c.code <= 0x7f -> 1
            c.code <= 0x7ff -> 2
            Character.isHighSurrogate(c) && index + 1 < end && Character.isLowSurrogate(value[index + 1]) -> { index++; 4 }
            Character.isSurrogate(c) -> 1
            else -> 3
        }
        index++
    }
    return bytes
}

/**
 * Iterative, grammar-validating JSON scanner. It validates the original document before any
 * oversized Article can be substituted, and retains only bounded Article spans/IDs.
 */
private fun scanRawArticleSpans(json: String): RawArticleScan? = StrictJsonGrammarScanner(json).scan()

private class StrictJsonGrammarScanner(private val text: String) {
    private val frames = ArrayList<JsonScanFrame>(32)
    private val articleSpans = ArrayList<RawArticleSpan>(minOf(KnowledgeV2Limits.MAX_CATALOG_ARTICLES, 256))
    private var position = 0
    private var valueCount = 0
    private var rootArticlesArrayFound = false
    private var rootValueComplete = false

    fun scan(): RawArticleScan? {
        position = skipJsonWhitespace(text, position)
        if (position >= text.length) fail("Пустой или усечённый JSON document.")
        startValue(parent = null, depth = 0)

        while (frames.isNotEmpty()) {
            val frame = frames.last()
            when (frame.kind) {
                JsonScanKind.OBJECT -> scanObjectMember(frame)
                JsonScanKind.ARRAY -> scanArrayMember(frame)
            }
        }
        if (!rootValueComplete) fail("JSON document усечён до завершения корневого значения.")
        position = skipJsonWhitespace(text, position)
        if (position != text.length) fail("После корневого JSON значения найден лишний content.")
        return if (rootArticlesArrayFound) RawArticleScan(articleSpans) else null
    }

    private fun scanObjectMember(frame: JsonScanFrame) {
        when (frame.state) {
            JsonScanState.OBJECT_FIRST_KEY_OR_END, JsonScanState.OBJECT_KEY_AFTER_COMMA -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length) fail("Усечён JSON object.")
                if (text[position] == '}') {
                    if (frame.state == JsonScanState.OBJECT_KEY_AFTER_COMMA) fail("Лишняя запятая в JSON object.")
                    closeContainer(frame, '}')
                    return
                }
                if (text[position] != '"') fail("Имя JSON object key должно быть строкой.")
                val keyStart = position
                val keyEnd = scanJsonString(position)
                frame.keyIsArticles = jsonStringTokenEquals(text, keyStart, keyEnd, "articles")
                frame.keyIsId = jsonStringTokenEquals(text, keyStart, keyEnd, "id")
                position = keyEnd
                frame.state = JsonScanState.OBJECT_COLON
            }
            JsonScanState.OBJECT_COLON -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length || text[position] != ':') fail("После JSON object key отсутствует ':' .")
                position++
                frame.state = JsonScanState.OBJECT_VALUE
            }
            JsonScanState.OBJECT_VALUE -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length) fail("Усечено JSON object value.")
                frame.state = JsonScanState.OBJECT_AFTER_VALUE
                startValue(frame, frame.depth + 1)
            }
            JsonScanState.OBJECT_AFTER_VALUE -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length) fail("Усечён JSON object.")
                when (text[position]) {
                    ',' -> { position++; frame.state = JsonScanState.OBJECT_KEY_AFTER_COMMA }
                    '}' -> closeContainer(frame, '}')
                    else -> fail("После JSON object value ожидалась запятая или '}'.")
                }
            }
            else -> fail("Внутренняя ошибка состояния JSON object scanner.")
        }
    }

    private fun scanArrayMember(frame: JsonScanFrame) {
        when (frame.state) {
            JsonScanState.ARRAY_FIRST_VALUE_OR_END, JsonScanState.ARRAY_VALUE_AFTER_COMMA -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length) fail("Усечён JSON array.")
                if (text[position] == ']') {
                    if (frame.state == JsonScanState.ARRAY_VALUE_AFTER_COMMA) fail("Лишняя запятая в JSON array.")
                    closeContainer(frame, ']')
                    return
                }
                if (frame.isArticlesArray && articleSpans.size >= KnowledgeV2Limits.MAX_CATALOG_ARTICLES) {
                    fail("Root articles превышает лимит ${KnowledgeV2Limits.MAX_CATALOG_ARTICLES}.")
                }
                frame.state = JsonScanState.ARRAY_AFTER_VALUE
                startValue(frame, frame.depth + 1)
            }
            JsonScanState.ARRAY_AFTER_VALUE -> {
                position = skipJsonWhitespace(text, position)
                if (position >= text.length) fail("Усечён JSON array.")
                when (text[position]) {
                    ',' -> { position++; frame.state = JsonScanState.ARRAY_VALUE_AFTER_COMMA }
                    ']' -> closeContainer(frame, ']')
                    else -> fail("После JSON array value ожидалась запятая или ']'.")
                }
            }
            else -> fail("Внутренняя ошибка состояния JSON array scanner.")
        }
    }

    private fun startValue(parent: JsonScanFrame?, depth: Int) {
        if (depth > MAX_JSON_DEPTH) throw JsonScanDepthExceeded()
        valueCount++
        if (valueCount > MAX_JSON_VALUES) throw JsonScanValueLimitExceeded()
        val start = position
        if (position >= text.length) fail("Ожидалось JSON value, найден конец документа.")
        when (text[position]) {
            '{' -> {
                val isArticleObject = parent?.isArticlesArray == true
                frames += JsonScanFrame(
                    kind = JsonScanKind.OBJECT,
                    state = JsonScanState.OBJECT_FIRST_KEY_OR_END,
                    depth = depth,
                    valueStart = start,
                    isArticleObject = isArticleObject
                )
                position++
            }
            '[' -> {
                val isRootArticles = parent?.let {
                    it.kind == JsonScanKind.OBJECT && it.depth == 0 && it.keyIsArticles
                } == true
                if (isRootArticles) {
                    if (rootArticlesArrayFound) fail("Повтор root articles array.")
                    rootArticlesArrayFound = true
                }
                frames += JsonScanFrame(
                    kind = JsonScanKind.ARRAY,
                    state = JsonScanState.ARRAY_FIRST_VALUE_OR_END,
                    depth = depth,
                    valueStart = start,
                    isArticlesArray = isRootArticles
                )
                position++
            }
            '"' -> {
                val end = scanJsonString(position)
                if (parent?.isArticleObject == true && parent.keyIsId) {
                    parent.articleId = if (end - start <= 1_024) decodeJsonStringToken(text, start, end) else null
                }
                position = end
                completeValue(start, end, parent, null)
            }
            't' -> scanLiteral("true", parent, start)
            'f' -> scanLiteral("false", parent, start)
            'n' -> scanLiteral("null", parent, start)
            '-', in '0'..'9' -> {
                val end = scanJsonNumber(position)
                position = end
                completeValue(start, end, parent, null)
            }
            else -> fail("Недопустимый начальный символ JSON value.")
        }
    }

    private fun scanLiteral(literal: String, parent: JsonScanFrame?, start: Int) {
        if (position + literal.length > text.length || !text.regionMatches(position, literal, 0, literal.length)) {
            fail("Некорректный JSON literal.")
        }
        position += literal.length
        completeValue(start, position, parent, null)
    }

    private fun scanJsonNumber(start: Int): Int {
        var i = start
        if (text[i] == '-') {
            i++
            if (i >= text.length) fail("Усечённое JSON number.")
        }
        when {
            text[i] == '0' -> {
                i++
                if (i < text.length && text[i] in '0'..'9') fail("В JSON number запрещён ведущий ноль.")
            }
            text[i] in '1'..'9' -> {
                i++
                while (i < text.length && text[i] in '0'..'9') i++
            }
            else -> fail("Некорректная целая часть JSON number.")
        }
        if (i < text.length && text[i] == '.') {
            i++
            if (i >= text.length || text[i] !in '0'..'9') fail("После точки JSON number должна идти цифра.")
            while (i < text.length && text[i] in '0'..'9') i++
        }
        if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
            i++
            if (i < text.length && (text[i] == '+' || text[i] == '-')) i++
            if (i >= text.length || text[i] !in '0'..'9') fail("Exponent JSON number должен содержать цифры.")
            while (i < text.length && text[i] in '0'..'9') i++
        }
        return i
    }

    private fun scanJsonString(start: Int): Int {
        if (start >= text.length || text[start] != '"') fail("Ожидалась JSON string.")
        var i = start + 1
        while (i < text.length) {
            val c = text[i++]
            when {
                c == '"' -> return i
                c == '\\' -> {
                    if (i >= text.length) fail("Усечённая JSON escape sequence.")
                    when (val escaped = text[i++]) {
                        '"', '\\', '/' , 'b', 'f', 'n', 'r', 't' -> Unit
                        'u' -> {
                            if (i + 4 > text.length) fail("Усечённый Unicode escape.")
                            repeat(4) {
                                if (text[i++] !in "0123456789abcdefABCDEF") fail("Некорректный Unicode escape.")
                            }
                        }
                        else -> fail("Недопустимая JSON escape '$escaped'.")
                    }
                }
                c.code < 0x20 -> fail("Неэкранированный control character в JSON string.")
                Character.isHighSurrogate(c) -> {
                    if (i >= text.length || !Character.isLowSurrogate(text[i])) fail("Неэкранированный high surrogate без пары в JSON string.")
                    i++
                }
                Character.isLowSurrogate(c) -> fail("Неэкранированный low surrogate без пары в JSON string.")
            }
        }
        fail("Усечённая JSON string.")
    }

    private fun closeContainer(frame: JsonScanFrame, closing: Char) {
        if (position >= text.length || text[position] != closing) fail("Несоответствующий JSON closing delimiter.")
        position++
        if (frames.lastOrNull() !== frame) fail("Нарушен стек JSON контейнеров.")
        frames.removeAt(frames.lastIndex)
        completeValue(frame.valueStart, position, frames.lastOrNull(), frame.articleId)
    }

    private fun completeValue(start: Int, end: Int, parent: JsonScanFrame?, articleId: String?) {
        if (parent == null) {
            rootValueComplete = true
            return
        }
        if (parent.isArticlesArray) {
            val size = utf8LengthRange(text, start, end, KnowledgeV2Limits.MAX_ARTICLE_BYTES + 1)
            articleSpans += RawArticleSpan(start, end, size, articleId)
        }
    }

    private fun fail(message: String): Nothing = throw JsonScanFailure(message)
}

private fun skipJsonWhitespace(text: String, start: Int): Int {
    var i = start
    while (i < text.length && (text[i] == ' ' || text[i] == '\t' || text[i] == '\r' || text[i] == '\n')) i++
    return i
}

private fun jsonStringTokenEquals(text: String, start: Int, end: Int, expected: String): Boolean {
    if (end - start == expected.length + 2 && text[start] == '"' && text[end - 1] == '"') {
        var matches = true
        for (index in expected.indices) if (text[start + index + 1] != expected[index]) { matches = false; break }
        if (matches) return true
    }
    // Every escaped spelling of the short schema keys fits this small bound.
    if (end - start > 128) return false
    return decodeJsonStringToken(text, start, end) == expected
}

private fun decodeJsonStringToken(text: String, start: Int, end: Int): String? {
    if (end - start > 1_024 || start >= end || text[start] != '"' || text[end - 1] != '"') return null
    val out = StringBuilder(minOf(KnowledgeV2Limits.MAX_ID, end - start - 2))
    var index = start + 1
    while (index < end - 1) {
        var value = text[index++]
        if (value == '\\') {
            if (index >= end - 1) return null
            value = when (val escaped = text[index++]) {
                '"' -> '"'
                '\\' -> '\\'
                '/' -> '/'
                'b' -> '\b'
                'f' -> '\u000c'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    if (index + 4 > end - 1) return null
                    var code = 0
                    repeat(4) {
                        val digit = text[index++].digitToIntOrNull(16) ?: return null
                        code = (code shl 4) or digit
                    }
                    code.toChar()
                }
                else -> return null
            }
        }
        out.append(value)
        if (out.length > KnowledgeV2Limits.MAX_ID) return null
    }
    return out.toString()
}

/** Reader that substitutes oversized Article spans with `null` without copying the catalog. */
private class ArticleOmittingReader(
    private val text: String,
    private val spans: List<RawArticleSpan>
) : Reader() {
    private var position = 0
    private var spanIndex = 0
    private var replacementIndex = 0
    private val replacement = "null"

    override fun read(buffer: CharArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        var written = 0
        while (written < length) {
            val span = spans.getOrNull(spanIndex)
            if (span != null && position == span.start) {
                while (written < length && replacementIndex < replacement.length) {
                    buffer[offset + written++] = replacement[replacementIndex++]
                }
                if (replacementIndex == replacement.length) {
                    position = span.end
                    spanIndex++
                    replacementIndex = 0
                }
                continue
            }
            if (position >= text.length) break
            val nextStart = spans.getOrNull(spanIndex)?.start ?: text.length
            val count = minOf(length - written, nextStart - position, text.length - position)
            if (count <= 0) break
            for (i in 0 until count) {
                buffer[offset + written + i] = text[position + i]
            }
            position += count
            written += count
        }
        return if (written == 0) -1 else written
    }

    override fun close() = Unit
}

private fun arrayLimitForPath(path: String): Int = when {
    path == "root.taxonomy" -> KnowledgeV2Limits.MAX_TAXONOMY
    path == "root.tags" -> KnowledgeV2Limits.MAX_TAGS
    path == "root.entities" -> KnowledgeV2Limits.MAX_ENTITIES
    path == "root.synonyms" -> KnowledgeV2Limits.MAX_SYNONYMS
    path == "root.sources" -> KnowledgeV2Limits.MAX_SOURCES
    path == "root.articles" -> KnowledgeV2Limits.MAX_CATALOG_ARTICLES
    path.endsWith(".subcategories") -> 100
    path.endsWith(".contentBlocks") -> KnowledgeV2Limits.MAX_ARTICLE_BLOCKS
    path.endsWith(".media") -> KnowledgeV2Limits.MAX_ARTICLE_MEDIA
    path.endsWith(".items") || path.endsWith(".steps") -> 100
    path.endsWith(".columns") -> 20
    path.endsWith(".rows") -> 500
    path.endsWith(".tagIds") -> KnowledgeV2Limits.MAX_ARTICLE_TAGS
    path.endsWith(".regionScopes") || path.endsWith(".seasonality") -> KnowledgeV2Limits.MAX_ARTICLE_REGIONS
    path.endsWith(".relatedArticles") -> KnowledgeV2Limits.MAX_ARTICLE_LINKS
    path.endsWith(".sourceRefs") -> KnowledgeV2Limits.MAX_ARTICLE_SOURCE_LINKS
    path.endsWith(".supportsBlockIds") -> KnowledgeV2Limits.MAX_ARTICLE_BLOCKS
    path.endsWith(".supportsRegionScopeIds") -> KnowledgeV2Limits.MAX_ARTICLE_REGIONS
    path.endsWith(".supportsSeasonScopeIds") -> KnowledgeV2Limits.MAX_ARTICLE_SEASONS
    path.endsWith(".allowedArticleTypes") -> ArticleType.values().size
    path.matches(Regex(".*\\.rows\\[\\d+\\]$")) -> 20
    path.endsWith(".requiredAssetIds") -> KnowledgeV2Limits.MAX_ARTICLE_MEDIA
    path.endsWith(".noEndDateEvidence") || path.endsWith(".unknownCountryEvidence") -> KnowledgeV2Limits.MAX_ARTICLE_REGIONS
    path.endsWith(".reviewedBlockIds") -> KnowledgeV2Limits.MAX_ARTICLE_BLOCKS
    else -> MAX_GENERIC_ARRAY_ITEMS
}

private inline fun <reified T : Enum<T>> parseEnum(value: JsonValue, path: String): T {
    val text = value.asString(path)
    return enumValues<T>().firstOrNull { it.name == text }
        ?: throw DecodeException(path, "Неизвестное обязательное enum-значение '$text'.")
}

private fun parseSeason(value: JsonValue, path: String): SeasonId {
    val text = value.asString(path)
    return when (text) {
        "spring" -> SeasonId.SPRING
        "summer" -> SeasonId.SUMMER
        "autumn" -> SeasonId.AUTUMN
        "winter" -> SeasonId.WINTER
        else -> throw DecodeException(path, "Неизвестное seasonId '$text'.")
    }
}

private fun JsonValue.asString(path: String): String = (this as? JsonValue.StringValue)?.value
    ?: throw DecodeException(path, "Ожидалась string.")

