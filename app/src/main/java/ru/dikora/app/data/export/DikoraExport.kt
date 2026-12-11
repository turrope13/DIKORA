package ru.dikora.app.data.export

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

/** One explicitly selected local record and only its attachments. */
data class DikoraExportRecord(
    val module: String,
    val recordType: String,
    val recordId: String,
    val json: String,
    val attachments: List<DikoraExportAttachment> = emptyList()
)

interface DikoraExportSource {
    fun isAvailable(): Boolean
    fun lengthBytes(): Long? = null
    @Throws(IOException::class) fun open(): java.io.InputStream
}

private data class FileExportSource(val file: File) : DikoraExportSource {
    override fun isAvailable(): Boolean = file.isFile && file.canRead()
    override fun lengthBytes(): Long? = file.length()
    override fun open(): java.io.InputStream = file.inputStream()
}

data class DikoraExportAttachment(val source: DikoraExportSource, val archivePath: String, val mimeType: String) {
    constructor(source: File, archivePath: String, mimeType: String) : this(FileExportSource(source), archivePath, mimeType)
}

enum class SafExportOutcome { CANCELLED, DESTINATION_SELECTED }

@ConsistentCopyVisibility
data class PreparedDikoraExport internal constructor(
    val record: DikoraExportRecord,
    internal val imageValidations: Map<String, ValidatedExportImage>
)

object DikoraExportFormat {
    const val FORMAT_NAME = "DIKORA Export"
    const val FORMAT_VERSION = 1
    const val MIME_TYPE = "application/zip"
    const val JSON_MIME_TYPE = "application/json"

    fun safOutcome(destinationAvailable: Boolean): SafExportOutcome =
        if (destinationAvailable) SafExportOutcome.DESTINATION_SELECTED else SafExportOutcome.CANCELLED

    /** Validates every photo signature and all record-to-archive references before opening SAF output. */
    fun preflight(record: DikoraExportRecord): DikoraExportRecord {
        prepare(record)
        return record
    }

    /** Fully validate metadata, references, decodability, and source hashes before opening SAF output. */
    fun prepare(record: DikoraExportRecord): PreparedDikoraExport =
        PreparedDikoraExport(record, preflightImagesAndReferences(record))

    private fun preflightImagesAndReferences(record: DikoraExportRecord): Map<String, ValidatedExportImage> {
        validateRecord(record)
        val attachments = record.attachments.associateBy { it.archivePath }
        val references = payloadPhotoReferences(record)
        require(references.keys == attachments.keys) { "Manifest и JSON не описывают один и тот же набор фотографий." }
        require(references.all { (path, mime) -> attachments[path]?.mimeType == mime }) {
            "MIME-тип фотографии в record.json не совпадает с manifest."
        }
        return record.attachments.associate { attachment ->
            attachment.archivePath to ExportImageVerifier.validate(attachment.source, attachment.mimeType, attachment.archivePath)
        }
    }

    /** Writes directly to the SAF destination. No temporary copy of personal data is created. */
    @Throws(IOException::class)
    fun write(
        output: OutputStream,
        record: DikoraExportRecord,
        exportedAt: Instant = Instant.now(),
        checkCancellation: () -> Unit = {}
    ) {
        val prepared = try {
            prepare(record)
        } catch (failure: Exception) {
            try { output.close() } catch (closeFailure: Exception) { failure.addSuppressed(closeFailure) }
            throw failure
        }
        writePrepared(output, prepared, exportedAt, checkCancellation)
    }

    /** Writes a previously preflighted export; image bytes are re-hashed during copy to detect source changes. */
    @Throws(IOException::class)
    fun writePrepared(
        output: OutputStream,
        prepared: PreparedDikoraExport,
        exportedAt: Instant = Instant.now(),
        checkCancellation: () -> Unit = {}
    ) {
        try {
            ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
                val imageValidations = prepared.imageValidations
                val verified = prepared.record
                val manifest = buildManifest(verified, exportedAt)
                val writtenEntries = mutableListOf<String>()
                checkCancellation()
                zip.putNextEntry(ZipEntry("manifest.json"))
                writtenEntries += "manifest.json"
                zip.write(manifest.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
                checkCancellation()
                zip.putNextEntry(ZipEntry("record.json"))
                writtenEntries += "record.json"
                zip.write(verified.json.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
                verified.attachments.forEach { attachment ->
                    checkCancellation()
                    val validation = imageValidations[attachment.archivePath]
                        ?: error("Для вложения не получен результат проверки.")
                    zip.putNextEntry(ZipEntry(attachment.archivePath))
                    writtenEntries += attachment.archivePath
                    ExportImageVerifier.copyIfUnchanged(attachment.source, validation, zip, checkCancellation)
                    zip.closeEntry()
                }
                val expectedEntries = listOf("manifest.json", "record.json") + verified.attachments.map { it.archivePath }
                require(writtenEntries == expectedEntries) { "Набор фактически записанных ZIP entries не совпал с manifest." }
            }
        } finally {
            try { output.close() } catch (_: Exception) {}
        }
    }

    private fun buildManifest(record: DikoraExportRecord, exportedAt: Instant): String = buildString {
        append("{\n")
        append("  \"format\": \"$FORMAT_NAME\",\n")
        append("  \"formatVersion\": $FORMAT_VERSION,\n")
        append("  \"module\": \"${escape(record.module)}\",\n")
        append("  \"recordType\": \"${escape(record.recordType)}\",\n")
        append("  \"recordId\": \"${escape(record.recordId)}\",\n")
        append("  \"exportedAt\": \"$exportedAt\",\n")
        append("  \"entries\": [\n")
        append("    {\"path\": \"record.json\", \"mimeType\": \"application/json\"}")
        record.attachments.forEach { attachment ->
            append(",\n    {\"path\": \"${escape(attachment.archivePath)}\", \"mimeType\": \"${escape(attachment.mimeType)}\"}")
        }
        append("\n  ]\n}\n")
    }

    private fun payloadPhotoReferences(record: DikoraExportRecord): Map<String, String> {
        val references = linkedMapOf<String, String>()
        fun add(value: JSONObject) {
            val path = value.optString("path").takeIf(String::isNotBlank)
                ?: throw IllegalArgumentException("В record.json отсутствует путь фотографии.")
            val mime = value.optString("mimeType").takeIf(String::isNotBlank)
                ?: throw IllegalArgumentException("В record.json отсутствует MIME фотографии.")
            require(!references.containsKey(path)) { "Путь фотографии повторяется в record.json." }
            references[path] = mime
        }
        val root = try { JSONObject(record.json) } catch (error: Exception) {
            throw IllegalArgumentException("record.json имеет неверный формат.", error)
        }
        when (record.module) {
            "MAP" -> readPhotoArray(root.optJSONArray("photos"), ::add)
            "GEAR" -> {
                val items = root.optJSONArray("items") ?: throw IllegalArgumentException("В GEAR payload отсутствуют предметы.")
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: throw IllegalArgumentException("Предмет GEAR имеет неверный формат.")
                    val photo = item.opt("photo")
                    if (photo != null && photo != JSONObject.NULL) add(photo as? JSONObject ?: throw IllegalArgumentException("Фото предмета GEAR имеет неверный формат."))
                }
            }
            "JOURNAL" -> {
                val events = root.optJSONArray("events") ?: throw IllegalArgumentException("В JOURNAL payload отсутствуют события.")
                for (index in 0 until events.length()) {
                    val event = events.optJSONObject(index) ?: throw IllegalArgumentException("Событие JOURNAL имеет неверный формат.")
                    readPhotoArray(event.optJSONArray("photos"), ::add)
                }
                readPhotoArray(root.optJSONArray("unassignedPhotos"), ::add)
            }
            else -> require(record.attachments.isEmpty()) { "Этот тип записи не поддерживает фото-вложения." }
        }
        return references
    }

    private fun readPhotoArray(array: JSONArray?, add: (JSONObject) -> Unit) {
        if (array == null) return
        for (index in 0 until array.length()) {
            add(array.optJSONObject(index) ?: throw IllegalArgumentException("Описание фотографии имеет неверный формат."))
        }
    }

    fun safeFileName(value: String): String {
        val cleaned = value.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.', '_')
            .take(96)
        return cleaned.ifBlank { "photo" }
    }

    fun isSafeArchivePath(path: String): Boolean {
        if (path.isBlank() || path.startsWith('/') || path.startsWith('\\') || '\\' in path) return false
        val segments = path.split('/')
        return segments.all { it.isNotBlank() && it != "." && it != ".." && it.matches(Regex("[A-Za-z0-9._-]+")) }
    }

    private fun validateRecord(record: DikoraExportRecord) {
        require(record.module.matches(Regex("[A-Z][A-Z0-9_]{0,31}"))) { "Неизвестный модуль экспорта." }
        require(record.recordType.matches(Regex("[A-Z][A-Z0-9_]{0,31}"))) { "Неизвестный тип записи экспорта." }
        require(record.recordId.isNotBlank() && record.recordId.length <= 256 && '/' !in record.recordId && '\\' !in record.recordId) { "ID записи недопустим." }
        require(record.attachments.map { it.archivePath }.distinct().size == record.attachments.size) { "Повторяется путь вложения в архиве." }
        record.attachments.forEach {
            require(isSafeArchivePath(it.archivePath) && it.archivePath.startsWith("photos/")) { "Небезопасный путь вложения в архиве." }
            require(it.mimeType.matches(Regex("[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+")) && it.mimeType.startsWith("image/")) { "Некорректный MIME-тип фотографии." }
        }
    }

    private fun escape(value: String): String = buildString {
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) append(String.format(Locale.ROOT, "\\u%04x", char.code)) else append(char)
            }
        }
    }
}

class MissingExportFileException(message: String) : IOException(message)
class ExportSourceReadException(message: String, cause: IOException) : IOException(message, cause)
