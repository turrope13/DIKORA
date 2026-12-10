package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class Utf8TokenDecoderTest {
    @Test
    fun decodesCyrillicEmojiAndNullAcrossEveryPossibleSplit() {
        val expected = "Съёмка 🏕\u0000"
        val bytes = expected.encodeToByteArray()
        for (split in 0..bytes.size) {
            val decoder = Utf8TokenDecoder()
            assertEquals(
                expected,
                decoder.append(bytes.copyOfRange(0, split)) +
                    decoder.append(bytes.copyOfRange(split, bytes.size)) + decoder.finish()
            )
        }
    }

    @Test
    fun replacesIncompleteSequenceAtEndAndKeepsFollowingTextAfterInvalidBytes() {
        val decoder = Utf8TokenDecoder()
        assertEquals("\uFFFDа", decoder.append(byteArrayOf(0xFF.toByte()) + "а".encodeToByteArray()))
        assertEquals("", decoder.append(byteArrayOf(0xD0.toByte())))
        assertEquals("\uFFFD", decoder.finish())
    }
}
