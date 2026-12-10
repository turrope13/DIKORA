package ru.dikora.app.data.ai

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

/** One decoder per generation. llama.cpp token pieces may end in the middle of a character. */
internal class Utf8TokenDecoder {
    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private var remaining = ByteArray(0)

    fun append(piece: ByteArray): String = decode(piece, endOfInput = false)

    fun finish(): String = decode(ByteArray(0), endOfInput = true)

    private fun decode(piece: ByteArray, endOfInput: Boolean): String {
        val input = ByteBuffer.wrap(if (remaining.isEmpty()) piece else remaining + piece)
        val output = CharBuffer.allocate(input.remaining())
        // UTF-8 produces at most one UTF-16 code unit per input byte, including replacement.
        check(decoder.decode(input, output, endOfInput).isUnderflow)
        remaining = ByteArray(input.remaining()).also { input.get(it) }
        if (endOfInput) check(decoder.flush(output).isUnderflow)
        output.flip()
        return output.toString()
    }
}
