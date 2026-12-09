package com.tkleisas.readpdf.core.pdf.outline

internal sealed interface XrefEntry {
    data class InUse(val offset: Long) : XrefEntry
    data class Compressed(val objectStreamNumber: Int, val index: Int) : XrefEntry
    data object Free : XrefEntry
}

internal data class XrefData(
    val entries: Map<Int, XrefEntry>,
    val trailer: PdfDictionary,
)

internal class PdfXrefReader(
    private val input: PdfInput,
) {
    fun read(): XrefData? {
        val startOffset = findStartXref() ?: return null
        val entries = LinkedHashMap<Int, XrefEntry>()
        val trailer = LinkedHashMap<String, PdfObject>()
        val visitedOffsets = HashSet<Long>()
        var offset: Long? = startOffset

        var sections = 0
        while (offset != null && sections < MAX_SECTIONS) {
            if (!visitedOffsets.add(offset)) break
            val section = readSection(offset) ?: break
            section.entries.forEach { (number, entry) ->
                entries.putIfAbsent(number, entry)
            }
            section.trailer.entries.forEach { (key, value) ->
                trailer.putIfAbsent(key, value)
            }
            offset = section.previousOffset
            sections += 1
        }

        if (entries.isEmpty()) return null
        return XrefData(
            entries = entries,
            trailer = PdfDictionary(trailer),
        )
    }

    private fun readSection(offset: Long): XrefSection? {
        return try {
            if (isClassicXref(offset)) readClassicSection(offset) else readStreamSection(offset)
        } catch (_: PdfParseException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun isClassicXref(offset: Long): Boolean {
        val probe = input.read(offset, 64)
        if (probe.isEmpty()) return false
        var index = 0
        while (index < probe.size && probe[index].toInt().let { it == 0x20 || it == 0x09 || it == 0x0A || it == 0x0D }) {
            index += 1
        }
        val text = String(probe, index, probe.size - index, Charsets.ISO_8859_1)
        return text.startsWith("xref")
    }

    private fun readClassicSection(offset: Long): XrefSection {
        var chunkSize = 64 * 1024
        var chunk = input.read(offset, chunkSize)
        while (chunk.isNotEmpty() &&
            !containsAscii(chunk, "trailer") &&
            chunk.size == chunkSize &&
            chunkSize < MAX_XREF_CHUNK
        ) {
            chunkSize *= 2
            chunk = input.read(offset, chunkSize)
        }

        val lexer = PdfLexer(chunk)
        val keyword = lexer.readKeyword()
        if (keyword != "xref") throw PdfParseException("Expected xref")

        val entries = LinkedHashMap<Int, XrefEntry>()
        var trailer: PdfDictionary? = null

        while (trailer == null) {
            lexer.skipWhitespaceAndComments()
            val probeStart = lexer.position
            val next = lexer.readKeyword()
            if (next == "trailer") {
                val value = lexer.parseValue()
                trailer = value as? PdfDictionary
                    ?: throw PdfParseException("Invalid trailer dictionary")
            } else {
                lexer.resetTo(probeStart)
                val first = lexer.readNumericText().toLongOrNull()
                    ?: throw PdfParseException("Invalid xref subsection")
                val count = lexer.readInteger()
                if (first < 0 || count < 0 || count > MAX_ENTRIES) {
                    throw PdfParseException("Invalid xref subsection size")
                }
                repeat(count) { index ->
                    val entryOffset = lexer.readNumericText().toLongOrNull()
                        ?: throw PdfParseException("Invalid xref offset")
                    lexer.readInteger() // generation
                    val type = lexer.readKeyword()
                    val number = (first + index).toInt()
                    entries[number] = when (type) {
                        "n" -> XrefEntry.InUse(entryOffset)
                        else -> XrefEntry.Free
                    }
                }
            }
        }

        val xrefStm = (trailer["XRefStm"] as? PdfNumber)?.value?.toLong()
        if (xrefStm != null) {
            val streamSection = readStreamSection(xrefStm)
            streamSection?.entries?.forEach { (number, entry) ->
                entries.putIfAbsent(number, entry)
            }
        }

        val previous = (trailer["Prev"] as? PdfNumber)?.value?.toLong()
        return XrefSection(entries, trailer, previous)
    }

    private fun readStreamSection(offset: Long): XrefSection? {
        val reader = PdfObjectReader(input)
        val parsed = reader.readIndirectObject(offset)
        val stream = parsed.value as? PdfStream ?: return null
        val dictionary = stream.dictionary
        val type = (dictionary["Type"] as? PdfName)?.value
        if (type != "XRef") return null

        val data = PdfFilters.decode(stream)
        val widths = (dictionary["W"] as? PdfArray)?.values
            ?.mapNotNull { (it as? PdfNumber)?.value?.toInt() }
            ?: return null
        if (widths.size < 3) return null

        val size = (dictionary["Size"] as? PdfNumber)?.value?.toInt()
            ?: return null
        val indexPairs = (dictionary["Index"] as? PdfArray)?.values
            ?.mapNotNull { (it as? PdfNumber)?.value?.toInt() }
            ?: listOf(0, size)

        val entries = LinkedHashMap<Int, XrefEntry>()
        var cursor = 0
        var pairIndex = 0
        while (pairIndex + 1 < indexPairs.size) {
            val first = indexPairs[pairIndex]
            val count = indexPairs[pairIndex + 1]
            pairIndex += 2
            if (first < 0 || count < 0 || count > MAX_ENTRIES) {
                throw PdfParseException("Invalid xref stream index")
            }
            repeat(count) { index ->
                val typeValue = readField(data, cursor, widths[0]).also {
                    cursor += widths[0]
                }
                val field2 = readField(data, cursor, widths[1]).also {
                    cursor += widths[1]
                }
                val field3 = readField(data, cursor, widths[2]).also {
                    cursor += widths[2]
                }
                val entryType = if (widths[0] == 0) 1 else typeValue.toInt()
                val number = first + index
                entries[number] = when (entryType) {
                    0 -> XrefEntry.Free
                    1 -> XrefEntry.InUse(field2)
                    2 -> XrefEntry.Compressed(
                        objectStreamNumber = field2.toInt(),
                        index = field3.toInt(),
                    )

                    else -> XrefEntry.Free
                }
            }
        }

        val previous = (dictionary["Prev"] as? PdfNumber)?.value?.toLong()
        return XrefSection(entries, dictionary, previous)
    }

    private fun readField(data: ByteArray, offset: Int, width: Int): Long {
        if (width <= 0) return 0L
        if (offset < 0 || offset + width > data.size) {
            throw PdfParseException("Truncated xref stream entry")
        }
        var value = 0L
        for (index in 0 until width) {
            value = (value shl 8) or (data[offset + index].toLong() and 0xFFL)
        }
        return value
    }

    private fun findStartXref(): Long? {
        val tailSize = input.length.coerceAtMost(MAX_TAIL)
        if (tailSize <= 0) return null
        val tail = input.read(input.length - tailSize, tailSize.toInt())
        val marker = "startxref".toByteArray(Charsets.ISO_8859_1)
        val index = lastIndexOf(tail, marker)
        if (index < 0) return null

        var cursor = index + marker.size
        while (cursor < tail.size && tail[cursor].toInt().let {
                it == 0x20 || it == 0x09 || it == 0x0A || it == 0x0D
            }
        ) {
            cursor += 1
        }
        val start = cursor
        while (cursor < tail.size && tail[cursor].toInt() in '0'.code..'9'.code) {
            cursor += 1
        }
        if (cursor == start) return null
        return String(tail, start, cursor - start, Charsets.ISO_8859_1).toLongOrNull()
    }

    private fun containsAscii(bytes: ByteArray, text: String): Boolean {
        return indexOf(bytes, text.toByteArray(Charsets.ISO_8859_1)) >= 0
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

    private fun lastIndexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        for (index in haystack.size - needle.size downTo 0) {
            var matches = true
            for (offset in needle.indices) {
                if (haystack[index + offset] != needle[offset]) {
                    matches = false
                    break
                }
            }
            if (matches) return index
        }
        return -1
    }

    private data class XrefSection(
        val entries: Map<Int, XrefEntry>,
        val trailer: PdfDictionary,
        val previousOffset: Long?,
    )

    private companion object {
        const val MAX_SECTIONS = 64
        const val MAX_ENTRIES = 2_000_000
        const val MAX_TAIL = 256L * 1024L
        const val MAX_XREF_CHUNK = 32 * 1024 * 1024
    }
}
