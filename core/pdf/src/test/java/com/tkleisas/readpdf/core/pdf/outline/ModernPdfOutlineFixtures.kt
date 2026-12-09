package com.tkleisas.readpdf.core.pdf.outline

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

internal fun xrefStreamOutlinePdf(
    compress: Boolean,
    predictor: Boolean,
): ByteArray {
    val objects = listOf(
        "<< /Type /Catalog /Pages 2 0 R /Outlines 5 0 R >>",
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        "<< /Type /Outlines /First 6 0 R /Last 6 0 R >>",
        "<< /Title (Modern Chapter) /Parent 5 0 R /Dest [3 0 R /Fit] >>",
    )
    return xrefStreamPdf(objects = objects, compress = compress, predictor = predictor)
}

internal fun objectStreamOutlinePdf(): ByteArray {
    val item5 = "<< /Type /Outlines /First 6 0 R /Last 6 0 R >>"
    val item6 = "<< /Title (Compressed Chapter) /Parent 5 0 R /Dest [3 0 R /Fit] >>"
    val offset6 = item5.toByteArray(Charsets.ISO_8859_1).size + 1
    val header = "5 0 6 %010d ".format(offset6)
    val objectStreamPlain = (header + item5 + "\n" + item6).toByteArray(Charsets.ISO_8859_1)
    val objectStreamData = deflate(objectStreamPlain)

    val output = ArrayList<Byte>(4096)
    fun append(text: String) {
        output.addAll(text.toByteArray(Charsets.ISO_8859_1).toList())
    }

    append("%PDF-1.7\n%\u00E2\u00E3\u00CF\u00D3\n")
    val offsets = HashMap<Int, Int>()
    fun writeObject(number: Int, body: String) {
        offsets[number] = output.size
        append("$number 0 obj\n$body\nendobj\n")
    }

    writeObject(1, "<< /Type /Catalog /Pages 2 0 R /Outlines 5 0 R >>")
    writeObject(2, "<< /Type /Pages /Kids [3 0 R] /Count 1 >>")
    writeObject(3, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>")
    writeObject(
        4,
        "<< /Type /ObjStm /N 2 /First ${header.toByteArray(Charsets.ISO_8859_1).size} " +
            "/Length ${objectStreamData.size} /Filter /FlateDecode >>\nstream\n" +
            objectStreamData.toString(Charsets.ISO_8859_1) + "\nendstream",
    )

    val xrefNumber = 7
    val xrefOffset = output.size
    val xrefData = buildXrefData(
        size = xrefNumber + 1,
        offsets = offsets,
        compressed = mapOf(
            5 to XrefCompressedEntry(objectStreamNumber = 4, index = 0),
            6 to XrefCompressedEntry(objectStreamNumber = 4, index = 1),
        ),
        xrefNumber = xrefNumber,
        xrefOffset = xrefOffset,
    )
    append(
        "$xrefNumber 0 obj\n<< /Type /XRef /Size ${xrefNumber + 1} /W [1 4 2] " +
            "/Root 1 0 R /Length ${xrefData.size} >>\nstream\n",
    )
    output.addAll(xrefData.toList())
    append("\nendstream\nendobj\nstartxref\n$xrefOffset\n%%EOF\n")
    return output.toByteArray()
}

private fun xrefStreamPdf(
    objects: List<String>,
    compress: Boolean,
    predictor: Boolean,
): ByteArray {
    val output = ArrayList<Byte>(4096)
    fun append(text: String) {
        output.addAll(text.toByteArray(Charsets.ISO_8859_1).toList())
    }

    append("%PDF-1.7\n%\u00E2\u00E3\u00CF\u00D3\n")
    val offsets = LinkedHashMap<Int, Int>()
    objects.forEachIndexed { index, body ->
        val number = index + 1
        offsets[number] = output.size
        append("$number 0 obj\n$body\nendobj\n")
    }

    val xrefNumber = objects.size + 1
    val xrefOffset = output.size
    var xrefData = buildXrefData(
        size = xrefNumber + 1,
        offsets = offsets,
        compressed = emptyMap(),
        xrefNumber = xrefNumber,
        xrefOffset = xrefOffset,
    )
    if (predictor) {
        xrefData = deflate(pngUpEncode(xrefData, rowLength = 7))
    } else if (compress) {
        xrefData = deflate(xrefData)
    }

    val filter = when {
        predictor -> "/Filter /FlateDecode /DecodeParms << /Predictor 12 /Columns 7 >>"
        compress -> "/Filter /FlateDecode"
        else -> ""
    }
    append(
        "$xrefNumber 0 obj\n<< /Type /XRef /Size ${xrefNumber + 1} /W [1 4 2] " +
            "/Root 1 0 R /Length ${xrefData.size} $filter >>\nstream\n",
    )
    output.addAll(xrefData.toList())
    append("\nendstream\nendobj\nstartxref\n$xrefOffset\n%%EOF\n")
    return output.toByteArray()
}

private fun buildXrefData(
    size: Int,
    offsets: Map<Int, Int>,
    compressed: Map<Int, XrefCompressedEntry>,
    xrefNumber: Int,
    xrefOffset: Int,
): ByteArray {
    val output = ByteArrayOutputStream()
    for (number in 0 until size) {
        val compressedEntry = compressed[number]
        when {
            number == 0 -> {
                output.write(0)
                output.write(0)
                output.write(0)
                output.write(0)
                output.write(0)
                output.write(0xFF)
                output.write(0xFF)
            }

            compressedEntry != null -> {
                output.write(2)
                output.writeInt(compressedEntry.objectStreamNumber)
                output.writeShort(compressedEntry.index)
            }

            else -> {
                val offset = when (number) {
                    xrefNumber -> xrefOffset
                    else -> offsets[number] ?: 0
                }
                output.write(1)
                output.writeInt(offset)
                output.writeShort(0)
            }
        }
    }
    return output.toByteArray()
}

private fun ByteArrayOutputStream.writeInt(value: Int) {
    write((value ushr 24) and 0xFF)
    write((value ushr 16) and 0xFF)
    write((value ushr 8) and 0xFF)
    write(value and 0xFF)
}

private fun ByteArrayOutputStream.writeShort(value: Int) {
    write((value ushr 8) and 0xFF)
    write(value and 0xFF)
}

private fun pngUpEncode(data: ByteArray, rowLength: Int): ByteArray {
    require(data.size % rowLength == 0)
    val output = ByteArrayOutputStream()
    val previous = ByteArray(rowLength)
    var offset = 0
    while (offset < data.size) {
        output.write(2) // Up
        for (index in 0 until rowLength) {
            val current = data[offset + index].toInt() and 0xFF
            val above = previous[index].toInt() and 0xFF
            output.write((current - above) and 0xFF)
            previous[index] = data[offset + index]
        }
        offset += rowLength
    }
    return output.toByteArray()
}

private fun deflate(data: ByteArray): ByteArray {
    val deflater = Deflater()
    try {
        deflater.setInput(data)
        deflater.finish()
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    } finally {
        deflater.end()
    }
}

private data class XrefCompressedEntry(
    val objectStreamNumber: Int,
    val index: Int,
)
