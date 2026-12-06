package ru.dikora.app.data.export

import android.graphics.Bitmap
import android.os.Build
import android.test.AndroidTestCase
import java.io.ByteArrayOutputStream
import java.io.File

/** Real-device codec checks; platform codec availability differs from Robolectric and across vendors. */
class ExportImageDeviceCodecTest : AndroidTestCase() {
    fun testJpegAndPngAreActuallyDecodedWithoutReencoding() {
        if (Build.VERSION.SDK_INT < 28) return // The verifier deliberately refuses image exports below API 28.
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        try {
            val jpeg = encode(bitmap, Bitmap.CompressFormat.JPEG)
            val png = encode(bitmap, Bitmap.CompressFormat.PNG)
            assertDecoded(jpeg, "image/jpeg", "photos/0001.jpg", ExportImageFormat.JPEG)
            assertDecoded(png, "image/png", "photos/0001.png", ExportImageFormat.PNG)
        } finally {
            bitmap.recycle()
        }
    }

    fun testTruncatedJpegIsRejectedByThePlatformDecoder() {
        if (Build.VERSION.SDK_INT < 28) return
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            val bytes = encode(bitmap, Bitmap.CompressFormat.JPEG)
            val truncated = bytes.copyOf((bytes.size - 12).coerceAtLeast(3))
            val file = writeFixture(truncated)
            try {
                val source = DikoraExportAttachment(file, "photos/0001.jpg", "image/jpeg").source
                assertFalse(runCatching {
                    ExportImageVerifier.validate(source, "image/jpeg", "photos/0001.jpg")
                }.isSuccess)
            } finally {
                file.delete()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertDecoded(bytes: ByteArray, mime: String, path: String, expected: ExportImageFormat) {
        val file = writeFixture(bytes)
        try {
            val source = DikoraExportAttachment(file, path, mime).source
            assertEquals(expected, ExportImageVerifier.validate(source, mime, path).format)
        } finally {
            file.delete()
        }
    }

    private fun encode(bitmap: Bitmap, format: Bitmap.CompressFormat): ByteArray =
        ByteArrayOutputStream().also { output -> check(bitmap.compress(format, 95, output)) }.toByteArray()

    private fun writeFixture(bytes: ByteArray): File =
        File.createTempFile("dikora-export-codec-", ".image", context.cacheDir).apply { writeBytes(bytes) }
}
