package com.tkleisas.readpdf.core.pdf.outline

import java.io.ByteArrayOutputStream

internal data class ParsedIndirectObject(
    val number: Int,
    val generation: Int,
    val value: PdfObject,
)

internal class PdfObjectReader(
    private val input: PdfInput,
    private val lengthResolver: ((PdfObject) -> Long?)? = null,
) {
    fun readIndirectObject(offset: Long): ParsedIndirectObject {
        var chunkSize = INITIAL_CHUNK
        while (true) {
            val chunk = input.read(offset, chunkSize)
            if (chunk.isEmpty()) throw PdfParseException("Object offset $offset is outside the file")
            try {
                return parseChunk(offset, chunk)
            } catch (eof: PdfEofException) {
                if (chunk.size < chunkSize || chunkSize >= MAX_CHUNK) throw eof
                chunkSize = (chunkSize * 2).coerceAtMost(MAX_CHUNK)
            }
        }
    }

    fun parseValueAt(decodedBytes: ByteArray, offset: Int): PdfObject {
        return PdfLexer(decodedBytes, offset).parseValue()
    }

    private fun parseChunk(offset: Long, chunk: ByteArray): ParsedIndirectObject {
        val lexer = PdfLexer(chunk)
        val number = lexer.readInteger()
        val generation = lexer.readInteger()
        val objectKeyword = lexer.readKeyword()
        if (objectKeyword != "obj") {
            throw PdfParseException("Expected obj at $offset, got $objectKeyword")
        }

        val value = lexer.parseValue()
        lexer.skipWhitespaceAndComments()

        val keywordStart = lexer.position
        val nextKeyword = try {
            lexer.readKeyword()
        } catch (_: PdfEofException) {
            null
        } catch (_: PdfParseException) {
            null
        }
        if (nextKeyword != "stream") {
            lexer.advance(keywordStart - lexer.position)
            return ParsedIndirectObject(number, generation, value)
        }

        val dictionary = value as? PdfDictionary
            ?: throw PdfParseException("Stream object $number has no dictionary")
        skipStreamEndOfLine(lexer)
        val dataStart = offset + lexer.position
        val declaredLength = resolveStreamLength(dictionary["Length"])
        val streamData = if (declaredLength != null && declaredLength >= 0L) {
            readStreamData(dataStart, declaredLength)
        } else {
            scanForEndstream(dataStart)
        }

        return ParsedIndirectObject(
            number = number,
            generation = generation,
            value = PdfStream(dictionary, streamData),
        )
    }

    private fun resolveStreamLength(lengthObject: PdfObject?): Long? {
        return when (lengthObject) {
            is PdfNumber -> lengthObject.value.toLong()
            is PdfRef -> lengthResolver?.invoke(lengthObject)
            else -> null
        }
    }

    private fun readStreamData(dataStart: Long, declaredLength: Long): ByteArray {
        if (declaredLength > MAX_STREAM_BYTES) {
            throw PdfParseException("Stream length $declaredLength is too large")
        }
        return input.read(dataStart, declaredLength.toInt())
    }

    private fun scanForEndstream(dataStart: Long): ByteArray {
        val marker = "endstream".toByteArray(Charsets.ISO_8859_1)
        val output = ByteArrayOutputStream()
        var cursor = dataStart
        val chunkSize = 64 * 1024

        while (cursor < input.length && output.size() <= MAX_STREAM_BYTES) {
            val chunk = input.read(cursor, chunkSize)
            if (chunk.isEmpty()) break
            output.write(chunk)
            val index = indexOf(output.toByteArray(), marker)
            if (index >= 0) {
                var result = output.toByteArray().copyOf(index)
                while (result.isNotEmpty() && (result.last() == 0x0A.toByte() || result.last() == 0x0D.toByte())) {
                    result = result.copyOf(result.size - 1)
                }
                return result
            }
            cursor += chunk.size
        }
        throw PdfParseException("Could not find endstream")
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (index in 0..haystack.size - needle.size) {
            for (offset in needle.indices) {
                if (haystack[index + offset] != needle[offset]) continue@outer
            }
            return index
        }
        return -1
    }

    private fun skipStreamEndOfLine(lexer: PdfLexer) {
        // The stream keyword is followed by CRLF or LF. Tolerate a single
        // whitespace to accommodate imperfect producers.
        when (lexer.peekByte()) {
            CR -> {
                lexer.advance(1)
                if (lexer.peekByte() == LF) lexer.advance(1)
            }

            LF -> lexer.advance(1)
            0x20 -> lexer.advance(1)
            else -> Unit
        }
    }

    private companion object {
        const val INITIAL_CHUNK = 64 * 1024
        const val MAX_CHUNK = 4 * 1024 * 1024
        const val MAX_STREAM_BYTES = 64L * 1024L * 1024L
        const val CR = 0x0D
        const val LF = 0x0A
    }
}
