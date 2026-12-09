package com.tkleisas.readpdf.core.pdf.outline

import java.io.ByteArrayOutputStream

/**
 * A deliberately small PDF tokenizer/object parser. It understands the object
 * grammar needed for document structure and outline extraction, not content
 * streams or rendering.
 */
internal class PdfLexer(
    private val bytes: ByteArray,
    start: Int = 0,
) {
    var position: Int = start
        private set

    private val end: Int = bytes.size

    fun parseValue(): PdfObject {
        skipWhitespaceAndComments()
        if (position >= end) throw PdfEofException()

        return when (val current = byteAt(position).toInt() and 0xFF) {
            SLASH -> parseName()
            OPEN_PAREN -> parseLiteralString()
            LESS_THAN -> {
                if (position + 1 < end && byteAt(position + 1) == LESS_THAN_BYTE) {
                    parseDictionary()
                } else {
                    parseHexString()
                }
            }

            OPEN_BRACKET -> parseArray()
            else -> {
                if (current.isAsciiDigit() || current == PLUS || current == MINUS || current == DOT) {
                    parseNumberOrRef()
                } else {
                    val keyword = readKeyword()
                    when (keyword) {
                        "true" -> PdfBoolean(true)
                        "false" -> PdfBoolean(false)
                        "null" -> PdfNull
                        else -> PdfKeyword(keyword)
                    }
                }
            }
        }
    }

    fun readKeyword(): String {
        skipWhitespaceAndComments()
        if (position >= end) throw PdfEofException()
        val start = position
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            if (isWhitespace(current) || isDelimiter(current)) break
            position += 1
        }
        if (position == start) throw PdfParseException("Expected a keyword at $start")
        return String(bytes, start, position - start, Charsets.ISO_8859_1)
    }

    fun readInteger(): Int {
        val text = readNumericText()
        return text.toIntOrNull() ?: throw PdfParseException("Expected an integer, got $text")
    }

    fun readNumericText(): String {
        skipWhitespaceAndComments()
        if (position >= end) throw PdfEofException()
        val start = position
        if (peekChar() == PLUS || peekChar() == MINUS) position += 1
        var sawDigit = false
        var sawDot = false
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            when {
                current.isAsciiDigit() -> {
                    sawDigit = true
                    position += 1
                }

                current == DOT && !sawDot -> {
                    sawDot = true
                    position += 1
                }

                else -> break
            }
        }
        if (!sawDigit) throw PdfParseException("Expected a number at $start")
        return String(bytes, start, position - start, Charsets.ISO_8859_1)
    }

    fun skipWhitespaceAndComments() {
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            when {
                isWhitespace(current) -> position += 1
                current == PERCENT -> {
                    while (position < end) {
                        val c = byteAt(position).toInt() and 0xFF
                        position += 1
                        if (c == LF || c == CR) break
                    }
                }

                else -> return
            }
        }
    }

    fun peekByte(): Int {
        if (position >= end) return -1
        return byteAt(position).toInt() and 0xFF
    }

    fun advance(count: Int) {
        position = (position + count).coerceIn(0, end)
    }

    fun resetTo(index: Int) {
        position = index.coerceIn(0, end)
    }

    fun hasMore(): Boolean = position < end

    private fun parseDictionary(): PdfDictionary {
        position += 2 // <<
        val entries = LinkedHashMap<String, PdfObject>()
        while (true) {
            skipWhitespaceAndComments()
            if (position + 1 < end &&
                byteAt(position) == GREATER_THAN_BYTE &&
                byteAt(position + 1) == GREATER_THAN_BYTE
            ) {
                position += 2
                return PdfDictionary(entries)
            }
            if (position >= end) throw PdfEofException()

            val key = when (val parsed = parseValue()) {
                is PdfName -> parsed.value
                else -> throw PdfParseException("Dictionary key is not a name")
            }
            val value = parseValue()
            entries[key] = value
        }
    }

    private fun parseArray(): PdfArray {
        position += 1 // [
        val values = ArrayList<PdfObject>()
        while (true) {
            skipWhitespaceAndComments()
            if (position >= end) throw PdfEofException()
            if (peekByte() == CLOSE_BRACKET) {
                position += 1
                return PdfArray(values)
            }
            values += parseValue()
        }
    }

    private fun parseName(): PdfName {
        position += 1 // /
        val out = ByteArrayOutputStream()
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            if (isWhitespace(current) || isDelimiter(current)) break
            if (current == HASH && position + 2 < end) {
                val high = hexValue(byteAt(position + 1).toInt() and 0xFF)
                val low = hexValue(byteAt(position + 2).toInt() and 0xFF)
                if (high >= 0 && low >= 0) {
                    out.write((high shl 4) or low)
                    position += 3
                    continue
                }
            }
            out.write(current)
            position += 1
        }
        return PdfName(out.toByteArray().toString(Charsets.ISO_8859_1))
    }

    private fun parseHexString(): PdfString {
        position += 1 // <
        val out = ByteArrayOutputStream()
        var highNibble = -1
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            position += 1
            when {
                current == GREATER_THAN -> {
                    if (highNibble >= 0) out.write(highNibble shl 4)
                    return PdfString(out.toByteArray())
                }

                isWhitespace(current) -> Unit
                else -> {
                    val value = hexValue(current)
                    if (value < 0) throw PdfParseException("Invalid hex digit in string")
                    if (highNibble < 0) {
                        highNibble = value
                    } else {
                        out.write((highNibble shl 4) or value)
                        highNibble = -1
                    }
                }
            }
        }
        throw PdfEofException()
    }

    private fun parseLiteralString(): PdfString {
        position += 1 // (
        val out = ByteArrayOutputStream()
        var depth = 0
        while (position < end) {
            val current = byteAt(position).toInt() and 0xFF
            position += 1
            when (current) {
                OPEN_PAREN -> {
                    depth += 1
                    out.write(current)
                }

                CLOSE_PAREN -> {
                    if (depth == 0) {
                        return PdfString(out.toByteArray())
                    }
                    depth -= 1
                    out.write(current)
                }

                BACKSLASH -> {
                    if (position >= end) throw PdfEofException()
                    val escaped = byteAt(position).toInt() and 0xFF
                    position += 1
                    when (escaped) {
                        'n'.code -> out.write(LF)
                        'r'.code -> out.write(CR)
                        't'.code -> out.write(TAB)
                        'b'.code -> out.write(BACKSPACE)
                        'f'.code -> out.write(FORM_FEED)
                        OPEN_PAREN, CLOSE_PAREN, BACKSLASH -> out.write(escaped)
                        CR -> {
                            if (position < end && byteAt(position) == LF_BYTE) position += 1
                        }

                        LF -> Unit
                        else -> {
                            if (escaped in '0'.code..'7'.code) {
                                var value = escaped - '0'.code
                                var digits = 1
                                while (digits < 3 && position < end) {
                                    val next = byteAt(position).toInt() and 0xFF
                                    if (next !in '0'.code..'7'.code) break
                                    value = (value shl 3) + (next - '0'.code)
                                    position += 1
                                    digits += 1
                                }
                                out.write(value and 0xFF)
                            } else {
                                out.write(escaped)
                            }
                        }
                    }
                }

                CR -> {
                    if (position < end && byteAt(position) == LF_BYTE) position += 1
                    out.write(LF)
                }

                else -> out.write(current)
            }
        }
        throw PdfEofException()
    }

    private fun parseNumberOrRef(): PdfObject {
        val firstStart = position
        val firstText = readNumericText()
        val firstValue = firstText.toDoubleOrNull()
            ?: throw PdfParseException("Invalid number $firstText")
        val firstInteger = firstText.toIntOrNull()
        if (firstInteger == null) {
            return PdfNumber(firstValue)
        }

        val afterFirst = position
        skipWhitespaceAndComments()
        if (position < end && peekByte().isAsciiDigit()) {
            val secondStart = position
            val secondText = readNumericText()
            val secondInteger = secondText.toIntOrNull()
            if (secondInteger != null) {
                skipWhitespaceAndComments()
                if (peekByte() == 'R'.code && isDelimiterOrEnd(position + 1)) {
                    position += 1
                    return PdfRef(firstInteger, secondInteger)
                }
            }
            position = secondStart
        }

        position = afterFirst
        if (position == firstStart) throw PdfParseException("Empty number")
        return PdfNumber(firstValue)
    }

    private fun isDelimiterOrEnd(index: Int): Boolean {
        if (index >= end) return true
        val current = byteAt(index).toInt() and 0xFF
        return isWhitespace(current) || isDelimiter(current)
    }

    private fun byteAt(index: Int): Byte {
        if (index < 0 || index >= end) throw PdfEofException()
        return bytes[index]
    }

    private fun peekChar(): Int {
        if (position >= end) return -1
        return byteAt(position).toInt() and 0xFF
    }

    private fun Int.isAsciiDigit(): Boolean = this in '0'.code..'9'.code

    private fun hexValue(value: Int): Int = when (value) {
        in '0'.code..'9'.code -> value - '0'.code
        in 'a'.code..'f'.code -> value - 'a'.code + 10
        in 'A'.code..'F'.code -> value - 'A'.code + 10
        else -> -1
    }

    private companion object {
        const val PERCENT = 0x25
        const val OPEN_PAREN = 0x28
        const val CLOSE_PAREN = 0x29
        const val PLUS = 0x2B
        const val MINUS = 0x2D
        const val DOT = 0x2E
        const val SLASH = 0x2F
        const val HASH = 0x23
        const val BACKSLASH = 0x5C
        const val OPEN_BRACKET = 0x5B
        const val CLOSE_BRACKET = 0x5D
        const val LESS_THAN = 0x3C
        const val GREATER_THAN = 0x3E
        const val TAB = 0x09
        const val LF = 0x0A
        const val CR = 0x0D
        const val FORM_FEED = 0x0C
        const val BACKSPACE = 0x08
        const val LF_BYTE: Byte = 0x0A
        const val LESS_THAN_BYTE: Byte = 0x3C
        const val GREATER_THAN_BYTE: Byte = 0x3E

        fun isWhitespace(value: Int): Boolean {
            return value == 0x00 || value == 0x09 || value == 0x0A ||
                value == 0x0C || value == 0x0D || value == 0x20
        }

        fun isDelimiter(value: Int): Boolean {
            return value == OPEN_PAREN || value == CLOSE_PAREN ||
                value == LESS_THAN || value == GREATER_THAN ||
                value == OPEN_BRACKET || value == CLOSE_BRACKET ||
                value == 0x7B || value == 0x7D ||
                value == SLASH || value == PERCENT
        }
    }
}
