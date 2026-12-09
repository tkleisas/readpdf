package com.tkleisas.readpdf.core.pdf.outline

import java.io.ByteArrayOutputStream
import java.util.zip.DataFormatException
import java.util.zip.Inflater

internal object PdfFilters {
    private const val MAX_DECODED_BYTES = 64 * 1024 * 1024

    fun decode(stream: PdfStream): ByteArray {
        val filterObject = stream.dictionary["Filter"]
        if (filterObject == null) return stream.data

        val filters = when (filterObject) {
            is PdfName -> listOf(filterObject.value)
            is PdfArray -> filterObject.values.mapNotNull { (it as? PdfName)?.value }
            else -> throw PdfParseException("Unsupported filter value")
        }
        val params = decodeParams(stream.dictionary["DecodeParms"], filters.size)

        var data = stream.data
        filters.forEachIndexed { index, filter ->
            data = when (filter) {
                "FlateDecode", "Fl" -> inflate(data)
                "ASCIIHexDecode", "AHx" -> asciiHexDecode(data)
                "ASCII85Decode", "A85" -> ascii85Decode(data)
                else -> throw PdfParseException("Unsupported PDF filter $filter")
            }
            val parameter = params.getOrNull(index)
            if (parameter != null) {
                data = applyPredictor(data, parameter)
            }
        }
        return data
    }

    private fun decodeParams(value: PdfObject?, filterCount: Int): List<PdfDictionary?> {
        return when (value) {
            null -> List(filterCount) { null }
            is PdfDictionary -> listOf(value) + List((filterCount - 1).coerceAtLeast(0)) { null }
            is PdfArray -> List(filterCount) { index -> value.values.getOrNull(index) as? PdfDictionary }
            else -> List(filterCount) { null }
        }
    }

    private fun inflate(data: ByteArray): ByteArray {
        try {
            return inflate(data, nowrap = false)
        } catch (_: PdfParseException) {
            return inflate(data, nowrap = true)
        }
    }

    private fun inflate(data: ByteArray, nowrap: Boolean): ByteArray {
        val inflater = Inflater(nowrap)
        try {
            inflater.setInput(data)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var stalled = 0
            while (!inflater.finished()) {
                val count = try {
                    inflater.inflate(buffer)
                } catch (error: DataFormatException) {
                    throw PdfParseException("Invalid Flate stream", error)
                }
                if (count > 0) {
                    output.write(buffer, 0, count)
                    stalled = 0
                    if (output.size() > MAX_DECODED_BYTES) {
                        throw PdfParseException("Decoded stream exceeds the safety limit")
                    }
                } else {
                    stalled += 1
                    if (inflater.needsInput() || inflater.needsDictionary() || stalled > 4) {
                        throw PdfParseException("Truncated Flate stream")
                    }
                }
            }
            return output.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun asciiHexDecode(data: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        var high = -1
        for (byte in data) {
            val value = byte.toInt() and 0xFF
            when {
                value == '>'.code -> {
                    if (high >= 0) output.write(high shl 4)
                    return output.toByteArray()
                }

                value.isWhitespace() -> Unit
                else -> {
                    val digit = hexDigit(value)
                    if (digit < 0) throw PdfParseException("Invalid ASCIIHex stream")
                    if (high < 0) {
                        high = digit
                    } else {
                        output.write((high shl 4) or digit)
                        high = -1
                    }
                }
            }
        }
        if (high >= 0) output.write(high shl 4)
        return output.toByteArray()
    }

    private fun ascii85Decode(data: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        val group = IntArray(5)
        var groupSize = 0
        var index = 0
        if (data.size >= 2 && data[0].toInt() == '<'.code && data[1].toInt() == '~'.code) {
            index = 2
        }
        while (index < data.size) {
            val value = data[index].toInt() and 0xFF
            index += 1
            when {
                value.isWhitespace() -> Unit
                value == '~'.code -> break
                value == 'z'.code && groupSize == 0 -> {
                    repeat(4) { output.write(0) }
                }

                value in '!'.code..'u'.code -> {
                    group[groupSize] = value - '!'.code
                    groupSize += 1
                    if (groupSize == 5) {
                        writeAscii85Group(output, group, 4)
                        groupSize = 0
                    }
                }

                else -> throw PdfParseException("Invalid ASCII85 stream")
            }
        }
        if (groupSize > 1) {
            for (slot in groupSize until 5) group[slot] = 84
            writeAscii85Group(output, group, groupSize - 1)
        }
        return output.toByteArray()
    }

    private fun writeAscii85Group(output: ByteArrayOutputStream, group: IntArray, byteCount: Int) {
        var value = 0L
        for (digit in group) {
            value = value * 85L + digit.toLong()
        }
        val bytes = byteArrayOf(
            (value shr 24).toByte(),
            (value shr 16).toByte(),
            (value shr 8).toByte(),
            value.toByte(),
        )
        output.write(bytes, 0, byteCount)
    }

    private fun applyPredictor(data: ByteArray, params: PdfDictionary): ByteArray {
        val predictor = (params["Predictor"] as? PdfNumber)?.value?.toInt() ?: 1
        if (predictor <= 1) return data

        val colors = (params["Colors"] as? PdfNumber)?.value?.toInt()?.coerceAtLeast(1) ?: 1
        val bits = (params["BitsPerComponent"] as? PdfNumber)?.value?.toInt()?.coerceAtLeast(1) ?: 8
        val columns = (params["Columns"] as? PdfNumber)?.value?.toInt()?.coerceAtLeast(1) ?: 1
        if (bits != 8) {
            throw PdfParseException("Unsupported predictor bit depth $bits")
        }
        val rowLength = colors * columns
        if (rowLength <= 0) return data

        return if (predictor == 2) {
            tiffPredictor(data, rowLength)
        } else if (predictor in 10..15) {
            pngPredictor(data, rowLength)
        } else {
            throw PdfParseException("Unsupported predictor $predictor")
        }
    }

    private fun tiffPredictor(data: ByteArray, rowLength: Int): ByteArray {
        val output = data.copyOf()
        var rowStart = 0
        while (rowStart < output.size) {
            val rowEnd = (rowStart + rowLength).coerceAtMost(output.size)
            for (index in rowStart + 1 until rowEnd) {
                output[index] = (output[index] + output[index - 1]).toByte()
            }
            rowStart += rowLength
        }
        return output
    }

    private fun pngPredictor(data: ByteArray, rowLength: Int): ByteArray {
        val hasFilterBytes = data.size % (rowLength + 1) == 0
        if (!hasFilterBytes && data.size % rowLength != 0) {
            throw PdfParseException("PNG predictor row size does not match")
        }
        val stride = if (hasFilterBytes) rowLength + 1 else rowLength
        val rows = data.size / stride
        val output = ByteArray(rows * rowLength)
        val previous = ByteArray(rowLength)
        var source = 0
        var target = 0

        while (source < data.size) {
            val filter = if (hasFilterBytes) data[source].toInt() and 0xFF else 2
            if (hasFilterBytes) source += 1
            val row = ByteArray(rowLength)
            for (index in 0 until rowLength) {
                if (source >= data.size) throw PdfParseException("Truncated PNG predictor row")
                row[index] = data[source]
                source += 1
            }
            val decoded = when (filter) {
                0 -> row
                1 -> {
                    for (index in 0 until rowLength) {
                        val left = if (index > 0) row[index - 1].toInt() and 0xFF else 0
                        row[index] = ((row[index].toInt() and 0xFF) + left).toByte()
                    }
                    row
                }

                2 -> {
                    for (index in 0 until rowLength) {
                        row[index] = ((row[index].toInt() and 0xFF) +
                            (previous[index].toInt() and 0xFF)).toByte()
                    }
                    row
                }

                3 -> {
                    for (index in 0 until rowLength) {
                        val left = if (index > 0) row[index - 1].toInt() and 0xFF else 0
                        val above = previous[index].toInt() and 0xFF
                        row[index] = ((row[index].toInt() and 0xFF) + ((left + above) / 2)).toByte()
                    }
                    row
                }

                4 -> {
                    for (index in 0 until rowLength) {
                        val left = if (index > 0) row[index - 1].toInt() and 0xFF else 0
                        val above = previous[index].toInt() and 0xFF
                        val upperLeft = if (index > 0) previous[index - 1].toInt() and 0xFF else 0
                        row[index] = ((row[index].toInt() and 0xFF) +
                            paeth(left, above, upperLeft)).toByte()
                    }
                    row
                }

                else -> throw PdfParseException("Unsupported PNG predictor filter $filter")
            }
            decoded.copyInto(output, target)
            decoded.copyInto(previous)
            target += rowLength
        }
        return output
    }

    private fun paeth(left: Int, above: Int, upperLeft: Int): Int {
        val estimate = left + above - upperLeft
        val leftDistance = kotlin.math.abs(estimate - left)
        val aboveDistance = kotlin.math.abs(estimate - above)
        val upperLeftDistance = kotlin.math.abs(estimate - upperLeft)
        return when {
            leftDistance <= aboveDistance && leftDistance <= upperLeftDistance -> left
            aboveDistance <= upperLeftDistance -> above
            else -> upperLeft
        }
    }

    private fun hexDigit(value: Int): Int = when (value) {
        in '0'.code..'9'.code -> value - '0'.code
        in 'a'.code..'f'.code -> value - 'a'.code + 10
        in 'A'.code..'F'.code -> value - 'A'.code + 10
        else -> -1
    }

    private fun Int.isWhitespace(): Boolean {
        return this == 0x00 || this == 0x09 || this == 0x0A || this == 0x0C || this == 0x0D || this == 0x20
    }
}
