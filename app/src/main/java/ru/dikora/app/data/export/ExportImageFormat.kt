package ru.dikora.app.data.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** Formats admitted by DIKORA only after structural probing and a successful platform decode. */
enum class ExportImageFormat(
    val mimeType: String,
    val extension: String,
    private val aliases: Set<String> = setOf(mimeType),
    private val extensions: Set<String> = setOf(extension)
) {
    JPEG("image/jpeg", "jpg", setOf("image/jpeg", "image/jpg"), setOf("jpg", "jpeg")),
    PNG("image/png", "png"),
    GIF("image/gif", "gif"),
    WEBP("image/webp", "webp"),
    BMP("image/bmp", "bmp", setOf("image/bmp", "image/x-ms-bmp", "image/x-bmp")),
    TIFF("image/tiff", "tif", setOf("image/tiff", "image/tif"), setOf("tif", "tiff")),
    HEIC("image/heic", "heic", setOf("image/heic", "image/heif"), setOf("heic")),
    HEIF("image/heif", "heif", setOf("image/heif", "image/heic"), setOf("heif")),
    AVIF("image/avif", "avif");

    fun acceptsMime(value: String): Boolean = value.trim().lowercase() in aliases
    fun acceptsExtension(value: String): Boolean = value.trim().removePrefix(".").lowercase() in extensions
    fun isHeifFamilyWith(other: ExportImageFormat): Boolean =
        this in setOf(HEIC, HEIF) && other in setOf(HEIC, HEIF)

    companion object {
        fun forMetadata(mime: String, extension: String): ExportImageFormat? =
            values().singleOrNull { it.acceptsMime(mime) && it.acceptsExtension(extension) }
    }
}

data class ValidatedExportImage(val format: ExportImageFormat, val sha256: ByteArray, val byteCount: Long)

/** Bounded format probing plus an Android ImageDecoder pass; it never re-encodes source pixels. */
object ExportImageVerifier {
    internal const val MAX_ENCODED_IMAGE_BYTES = 16L * 1024 * 1024
    private const val MAX_FTYP_BOX_BYTES = 4096
    private const val MAX_BMP_HEADER_BYTES = 4096
    private const val MAX_DECODED_EDGE = 1024
    private const val MAX_SOURCE_EDGE = 100_000
    private const val MAX_SOURCE_PIXELS = 100_000_000L

    @Throws(IOException::class)
    fun validate(source: DikoraExportSource, declaredMime: String, archivePath: String): ValidatedExportImage {
        if (!source.isAvailable()) throw MissingExportFileException("Фотография отсутствует или недоступна для чтения.")
        val extension = archivePath.substringAfterLast('.', "")
        val metadataFormat = ExportImageFormat.forMetadata(declaredMime, extension)
            ?: throw UnsupportedExportImageException("MIME-тип и расширение фотографии не совпадают или не поддерживаются.")
        requireImageDecoderApi()
        val fileLength = source.lengthBytes()
        checkEncodedLength(fileLength)
        if (fileLength == 0L) throw EmptyExportPhotoException("Фотография пуста.")
        val detected = probe(source)
        if (detected != metadataFormat && !detected.isHeifFamilyWith(metadataFormat)) {
            throw UnsupportedExportImageException("Фактический формат фотографии не совпадает с MIME и расширением.")
        }
        ensureDecoderCanValidate(detected)

        val hash = MessageDigest.getInstance("SHA-256")
        val input = try {
            BoundedExportImageInput(source.open(), MAX_ENCODED_IMAGE_BYTES).buffered(16 * 1024)
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось открыть фотографию для декодирования.", error)
        }
        input.use { stream ->
            val digesting = DigestingInputStream(stream, hash)
            val bitmap = decodeWithAndroid(digesting)
            bitmap.recycle()
            drain(digesting)
            val count = digesting.byteCount
            if (fileLength != null && count != fileLength) {
                throw UnsupportedExportImageException("Фотография усечена или изменилась во время проверки.")
            }
            return ValidatedExportImage(detected, hash.digest(), count)
        }
    }

    /** Signature/container probe exposed for focused format tests; it is not sufficient by itself to export. */
    @Throws(IOException::class)
    fun probe(source: DikoraExportSource): ExportImageFormat {
        if (!source.isAvailable()) throw MissingExportFileException("Фотография отсутствует или недоступна для чтения.")
        val length = source.lengthBytes()
        checkEncodedLength(length)
        if (length == 0L) throw EmptyExportPhotoException("Фотография пуста.")
        return try {
            BoundedExportImageInput(source.open(), MAX_ENCODED_IMAGE_BYTES).buffered(MAX_FTYP_BOX_BYTES).use { detectFormat(it, length) }
        } catch (error: UnsupportedExportImageException) {
            throw error
        } catch (error: EmptyExportPhotoException) {
            throw error
        } catch (error: MissingExportFileException) {
            throw error
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось прочитать структуру фотографии.", error)
        }
    }

    /** Copies bytes only after the identical source bytes have been validated by preflight. */
    @Throws(IOException::class)
    fun copyIfUnchanged(source: DikoraExportSource, validation: ValidatedExportImage, output: java.io.OutputStream,
        checkCancellation: () -> Unit = {}) {
        checkCancellation()
        checkEncodedLength(validation.byteCount)
        if (!source.isAvailable()) throw MissingExportFileException("Фотография исчезла до записи в ZIP.")
        val currentLength = source.lengthBytes()
        if (currentLength != null && currentLength != validation.byteCount)
            throw ExportSourceReadException("Размер фотографии изменился после проверки.", IOException("Размер источника изменился."))
        val hash = MessageDigest.getInstance("SHA-256")
        val input = try {
            BoundedExportImageInput(source.open(), validation.byteCount).buffered(16 * 1024)
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось открыть фотографию для записи.", error)
        }
        input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            var countTotal = 0L
            while (true) {
                checkCancellation()
                val count = try { stream.read(buffer) } catch (error: IOException) {
                    throw ExportSourceReadException("Не удалось прочитать фотографию при записи.", error)
                }
                if (count < 0) break
                if (count == 0) throw IOException("Чтение фотографии остановилось.")
                if (count.toLong() > validation.byteCount - countTotal) throw IOException("Фотография увеличилась после проверки.")
                countTotal += count
                hash.update(buffer, 0, count)
                output.write(buffer, 0, count)
            }
            if (countTotal != validation.byteCount || !MessageDigest.isEqual(hash.digest(), validation.sha256)) {
                throw ExportSourceReadException("Фотография изменилась после проверки; архив отклонён.", IOException("SHA-256 или размер источника изменился."))
            }
        }
    }

    private fun checkEncodedLength(length: Long?) {
        if (length != null && length !in 0L..MAX_ENCODED_IMAGE_BYTES)
            throw UnsupportedExportImageException("Размер файла фотографии превышает лимит 16 МиБ или некорректен.")
    }

    private fun requireImageDecoderApi() {
        if (Build.VERSION.SDK_INT < 28) {
            throw UnsupportedExportImageException("Экспорт фотографий недоступен на Android 8.0/8.1 (API 26-27): для безопасной проверки требуется Android 9 (API 28) или новее. Фото не включено в архив.")
        }
    }

    private fun ensureDecoderCanValidate(format: ExportImageFormat) {
        requireImageDecoderApi()
        when (format) {
            ExportImageFormat.GIF -> throw UnsupportedExportImageException("GIF-анимация не поддерживается: проверка только первого кадра недостаточна.")
            ExportImageFormat.TIFF -> throw UnsupportedExportImageException("TIFF не поддерживается системным валидатором DALVETER.")
            ExportImageFormat.AVIF -> if (Build.VERSION.SDK_INT < 31) {
                throw UnsupportedExportImageException("AVIF требует Android 12 (API 31) или новее и доступного системного декодера.")
            }
            else -> Unit
        }
    }

    private fun decodeWithAndroid(input: InputStream): Bitmap {
        try {
            val bytes = input.readBytes()
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val buffer = java.nio.ByteBuffer.wrap(bytes)
                try {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(buffer)) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        if (width <= 0 || height <= 0 || width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE ||
                            width.toLong() * height.toLong() > MAX_SOURCE_PIXELS) {
                            throw UnsupportedExportImageException("Размер или геометрия фотографии превышают лимит проверки.")
                        }
                        val sampleX = (width + MAX_DECODED_EDGE - 1) / MAX_DECODED_EDGE
                        val sampleY = (height + MAX_DECODED_EDGE - 1) / MAX_DECODED_EDGE
                        decoder.setTargetSampleSize(maxOf(1, maxOf(sampleX, sampleY)))
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
                        decoder.setOnPartialImageListener { false }
                    }
                } catch (decoderError: Exception) {
                    if (decoderError is UnsupportedExportImageException) throw decoderError
                    decodeWithBitmapFactory(bytes, decoderError)
                }
            } else {
                decodeWithBitmapFactory(bytes, null)
            }
            if (bitmap.width <= 0 || bitmap.height <= 0 || bitmap.width > MAX_DECODED_EDGE || bitmap.height > MAX_DECODED_EDGE) {
                bitmap.recycle()
                throw UnsupportedExportImageException("Системный декодер вернул некорректный результат.")
            }
            return bitmap
        } catch (error: UnsupportedExportImageException) {
            throw error
        } catch (error: Exception) {
            throw UnsupportedExportImageException("Системный декодер отклонил повреждённое или неподдерживаемое изображение.", error)
        }
    }

    private fun decodeWithBitmapFactory(bytes: ByteArray, decoderError: Throwable?): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0 || width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE ||
            width.toLong() * height.toLong() > MAX_SOURCE_PIXELS)
            throw UnsupportedExportImageException("Размер или геометрия фотографии превышают лимит проверки.", decoderError)
        var sample = 1
        while ((maxOf(width, height) + sample - 1) / sample > MAX_DECODED_EDGE) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw UnsupportedExportImageException("Системный декодер отклонил повреждённое или неподдерживаемое изображение.", decoderError)
        if (bmp.width <= 0 || bmp.height <= 0 || bmp.width > MAX_SOURCE_EDGE || bmp.height > MAX_SOURCE_EDGE ||
            bmp.width.toLong() * bmp.height.toLong() > MAX_SOURCE_PIXELS) {
            bmp.recycle()
            throw UnsupportedExportImageException("Размер или геометрия фотографии превышают лимит проверки.")
        }
        return bmp
    }

    private fun detectFormat(input: BufferedInputStream, fileLength: Long?): ExportImageFormat {
        input.mark(MAX_FTYP_BOX_BYTES + 32)
        val header = readAtMost(input, 64)
        input.reset()
        if (header.isEmpty()) throw EmptyExportPhotoException("Фотография пуста.")
        if (header.size >= 3 && u8(header[0]) == 0xff && u8(header[1]) == 0xd8 && u8(header[2]) == 0xff) {
            if (header.size < 4 || u8(header[3]) == 0x00 || u8(header[3]) == 0xff) throw UnsupportedExportImageException("Заголовок JPEG усечён или некорректен.")
            return ExportImageFormat.JPEG
        }
        if (header.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { header[it] == PNG_SIGNATURE[it] }) {
            verifyPngChunks(input, fileLength)
            return ExportImageFormat.PNG
        }
        if (header.size >= 6 && (ascii(header, 0, 6) == "GIF87a" || ascii(header, 0, 6) == "GIF89a")) return ExportImageFormat.GIF
        if (header.size >= 4 && ascii(header, 0, 4) == "RIFF" && header.size >= 12 && ascii(header, 8, 4) == "WEBP") {
            verifyWebpChunks(input, header, fileLength)
            return ExportImageFormat.WEBP
        }
        if (header.size >= 2 && ascii(header, 0, 2) == "BM") {
            verifyBmpHeader(input, fileLength)
            return ExportImageFormat.BMP
        }
        if (header.size >= 4 && isTiffSignature(header)) return ExportImageFormat.TIFF
        if (header.size >= 8 && ascii(header, 4, 4) == "ftyp") return detectIsoBmff(input, fileLength)
        throw UnsupportedExportImageException("Формат фотографии не распознан или не поддерживается.")
    }

    private fun verifyPngChunks(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < 8L + 25L) throw UnsupportedExportImageException("PNG файл слишком короткий.")
        readExactly(input, PNG_SIGNATURE.size)
        var offset = PNG_SIGNATURE.size.toLong()
        var firstChunk = true
        var sawIdat = false
        var sawIend = false
        while (offset < fileLength) {
            if (fileLength - offset < 12L) throw UnsupportedExportImageException("PNG chunk заголовок или CRC усечён.")
            val chunkHeader = readExactly(input, 8)
            val chunkLength = u32be(chunkHeader, 0)
            val type = ascii(chunkHeader, 4, 4)
            if (chunkLength > fileLength - offset - 12L) throw UnsupportedExportImageException("PNG chunk выходит за границы файла.")
            if (firstChunk && (type != "IHDR" || chunkLength != 13L)) throw UnsupportedExportImageException("PNG должен начинаться с полного IHDR chunk.")
            if (type == "acTL") throw UnsupportedExportImageException("Анимированный PNG не поддерживается.")
            if (type == "IHDR" && !firstChunk) throw UnsupportedExportImageException("PNG содержит повторный IHDR chunk.")
            if (type == "IDAT") sawIdat = true
            if (type == "IEND") {
                if (chunkLength != 0L) throw UnsupportedExportImageException("PNG IEND chunk имеет неверную длину.")
                if (!sawIdat) throw UnsupportedExportImageException("PNG IEND расположен до IDAT.")
                readExactly(input, 4)
                offset += 12L
                sawIend = true
                if (offset != fileLength) throw UnsupportedExportImageException("PNG содержит данные за пределами IEND.")
                break
            }
            skipExactly(input, chunkLength + 4L)
            offset += 12L + chunkLength
            firstChunk = false
        }
        if (!sawIdat || !sawIend) throw UnsupportedExportImageException("PNG не содержит полный IDAT/IEND блок.")
    }

    private fun verifyWebpChunks(input: BufferedInputStream, header: ByteArray, fileLength: Long?) {
        if (fileLength == null) throw UnsupportedExportImageException("Невозможно проверить длину контейнера WebP.")
        val riffLength = u32le(header, 4) + 8L
        if (riffLength != fileLength || riffLength < 20L) throw UnsupportedExportImageException("Длина RIFF/WebP контейнера некорректна.")
        readExactly(input, 12)
        var offset = 12L
        var imageChunks = 0
        var hasExtendedHeader = false
        while (offset < riffLength) {
            if (riffLength - offset < 8L) throw UnsupportedExportImageException("Усечён заголовок WebP chunk.")
            val chunkHeader = readExactly(input, 8)
            val type = ascii(chunkHeader, 0, 4)
            val chunkLength = u32le(chunkHeader, 4)
            val paddedLength = chunkLength + (chunkLength and 1L)
            if (paddedLength > riffLength - offset - 8L) throw UnsupportedExportImageException("Длина WebP chunk выходит за границы RIFF.")
            if (type == "VP8X") {
                if (chunkLength != 10L) throw UnsupportedExportImageException("Заголовок VP8X имеет неверную длину.")
                val extended = readExactly(input, 10)
                if (u8(extended[0]) and 0x02 != 0) throw UnsupportedExportImageException("Анимированный WebP не поддерживается.")
                hasExtendedHeader = true
                offset += 18L
            } else {
                if (type == "VP8 " || type == "VP8L") imageChunks++
                if (type == "ANIM" || type == "ANMF") throw UnsupportedExportImageException("Анимированный WebP не поддерживается.")
                skipExactly(input, paddedLength)
                offset += 8L + paddedLength
            }
            if (type == "VP8X") {
                if (chunkLength and 1L != 0L) {
                    readExactly(input, 1)
                    offset++
                }
            }
        }
        if (offset != riffLength || imageChunks != 1 || (hasExtendedHeader && imageChunks != 1)) {
            throw UnsupportedExportImageException("WebP контейнер не содержит ровно одно полное статическое изображение.")
        }
    }

    private fun verifyBmpHeader(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < 26L) throw UnsupportedExportImageException("BMP файл слишком короткий для заголовка.")
        input.mark(MAX_BMP_HEADER_BYTES)
        val first = readExactly(input, 18)
        val declaredSize = u32le(first, 2)
        val pixelOffset = u32le(first, 10)
        val dibSize = u32le(first, 14)
        if (declaredSize != fileLength || dibSize < 12L || dibSize > MAX_BMP_HEADER_BYTES ||
            14L + dibSize > fileLength || pixelOffset < 14L + dibSize || pixelOffset >= fileLength) {
            throw UnsupportedExportImageException("BMP заголовок или заявленная длина файла некорректны.")
        }
        input.reset()
    }

    private fun detectIsoBmff(input: BufferedInputStream, fileLength: Long?): ExportImageFormat {
        if (fileLength == null) throw UnsupportedExportImageException("Невозможно подтвердить длину ISO BMFF файла.")
        input.mark(MAX_FTYP_BOX_BYTES + 32)
        val first = readExactly(input, 8)
        val size32 = u32be(first, 0)
        val type = ascii(first, 4, 4)
        if (type != "ftyp") throw UnsupportedExportImageException("Отсутствует ISO BMFF ftyp box.")
        val boxSize: Long
        val headerSize: Int
        if (size32 == 1L) {
            val extended = readExactly(input, 8)
            boxSize = u64be(extended, 0)
            headerSize = 16
        } else {
            if (size32 == 0L) throw UnsupportedExportImageException("ISO BMFF ftyp box с неопределённой длиной не поддерживается.")
            boxSize = size32
            headerSize = 8
        }
        if (boxSize < headerSize + 8L || boxSize > MAX_FTYP_BOX_BYTES || boxSize > fileLength || (boxSize - headerSize - 8L) % 4L != 0L) {
            throw UnsupportedExportImageException("ISO BMFF ftyp box имеет некорректную длину или выходит за границы файла.")
        }
        input.reset()
        val box = readExactly(input, boxSize.toInt())
        input.reset()
        val major = ascii(box, headerSize, 4)
        val brands = mutableListOf(major)
        var offset = headerSize + 8
        while (offset + 4 <= box.size) {
            brands += ascii(box, offset, 4)
            offset += 4
        }
        val hasAvif = brands.any { it in AVIF_BRANDS }
        val hasHeic = brands.any { it in HEIC_BRANDS }
        val majorGenericHeif = major in GENERIC_HEIF_BRANDS
        if (hasAvif && hasHeic || majorGenericHeif && hasAvif) {
            throw UnsupportedExportImageException("ISO BMFF brands неоднозначны между HEIF и AVIF.")
        }
        if (brands.any { it == "avis" || it == "msf1" }) {
            throw UnsupportedExportImageException("Последовательности AVIF/HEIF не поддерживаются.")
        }
        return when {
            hasAvif -> ExportImageFormat.AVIF
            hasHeic -> ExportImageFormat.HEIC
            brands.any { it in GENERIC_HEIF_BRANDS } -> ExportImageFormat.HEIF
            else -> throw UnsupportedExportImageException("ISO BMFF brand не определяет поддерживаемый HEIC/HEIF/AVIF формат.")
        }
    }

    private fun isTiffSignature(header: ByteArray): Boolean =
        header.size >= 4 && ((ascii(header, 0, 2) == "II" && u8(header[2]) == 42 && u8(header[3]) == 0) ||
            (ascii(header, 0, 2) == "MM" && u8(header[2]) == 0 && u8(header[3]) == 42))

    private fun drain(input: InputStream) {
        val buffer = ByteArray(16 * 1024)
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return
                if (count == 0) throw IOException("Чтение фотографии остановилось.")
            }
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось дочитать фотографию после системной проверки.", error)
        }
    }

    private fun readAtMost(input: InputStream, max: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream(max)
        val buffer = ByteArray(minOf(max, 1024))
        while (output.size() < max) {
            val count = input.read(buffer, 0, minOf(buffer.size, max - output.size()))
            if (count < 0) break
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readExactly(input: InputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count < 0) throw UnsupportedExportImageException("Контейнер изображения усечён.")
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            offset += count
        }
        return bytes
    }

    private fun skipExactly(input: InputStream, size: Long) {
        var remaining = size
        val buffer = ByteArray(8192)
        while (remaining > 0L) {
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (count < 0) throw UnsupportedExportImageException("WebP chunk усечён.")
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            remaining -= count
        }
    }

    private fun u8(value: Byte): Int = value.toInt() and 0xff
    private fun u32le(bytes: ByteArray, offset: Int): Long =
        u8(bytes[offset]).toLong() or (u8(bytes[offset + 1]).toLong() shl 8) or
            (u8(bytes[offset + 2]).toLong() shl 16) or (u8(bytes[offset + 3]).toLong() shl 24)
    private fun u32be(bytes: ByteArray, offset: Int): Long =
        (u8(bytes[offset]).toLong() shl 24) or (u8(bytes[offset + 1]).toLong() shl 16) or
            (u8(bytes[offset + 2]).toLong() shl 8) or u8(bytes[offset + 3]).toLong()
    private fun u64be(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        repeat(8) { index ->
            val next = u8(bytes[offset + index]).toLong()
            if (value > (Long.MAX_VALUE - next) / 256L) throw UnsupportedExportImageException("ISO BMFF box length overflows.")
            value = value * 256L + next
        }
        return value
    }
    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    private class DigestingInputStream(input: InputStream, private val digest: MessageDigest) : FilterInputStream(input) {
        var byteCount: Long = 0L
            private set
        override fun read(): Int {
            val value = super.read()
            if (value >= 0) {
                digest.update(value.toByte())
                byteCount++
            }
            return value
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = super.read(buffer, offset, length)
            if (count > 0) {
                digest.update(buffer, offset, count)
                byteCount += count
            }
            return count
        }
        override fun close() { /* the buffered source is closed by its owner */ }
    }

    private class NonClosingInputStream(input: InputStream) : FilterInputStream(input) {
        override fun close() { /* ImageDecoder does not own the repository stream */ }
    }

    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
    private val AVIF_BRANDS = setOf("avif", "avis")
    private val HEIC_BRANDS = setOf("heic", "heix", "hevc", "hevx", "heis", "hevm")
    private val GENERIC_HEIF_BRANDS = setOf("mif1", "msf1")
}

class EmptyExportPhotoException(message: String) : IOException(message)
class UnsupportedExportImageException(message: String, cause: Throwable? = null) : IOException(message, cause)
