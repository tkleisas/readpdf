package com.tkleisas.readpdf.core.pdf.outline

internal object PdfTextDecoder {

    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""

        val decoded = when {
            bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)

            bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)

            else -> decodePdfDocEncoding(bytes)
        }

        return decoded
            .replace('\u0000', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun decodePdfDocEncoding(bytes: ByteArray): String {
        val builder = StringBuilder(bytes.size)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            val mapped = PDF_DOC_SPECIALS[value]
            if (mapped != null) {
                builder.append(mapped)
            } else {
                builder.append(value.toChar())
            }
        }
        return builder.toString()
    }

    private val PDF_DOC_SPECIALS: Map<Int, Char> = mapOf(
        0x80 to '\u2022',
        0x81 to '\u2020',
        0x82 to '\u2021',
        0x83 to '\u2026',
        0x84 to '\u2014',
        0x85 to '\u2013',
        0x86 to '\u0192',
        0x87 to '\u2044',
        0x88 to '\u2039',
        0x89 to '\u203A',
        0x8A to '\u2212',
        0x8B to '\u2030',
        0x8C to '\u201E',
        0x8D to '\u201C',
        0x8E to '\u201D',
        0x8F to '\u2018',
        0x90 to '\u2019',
        0x91 to '\u201A',
        0x92 to '\u2122',
        0x93 to '\uFB01',
        0x94 to '\uFB02',
        0x95 to '\u0141',
        0x96 to '\u0152',
        0x97 to '\u0160',
        0x98 to '\u0178',
        0x99 to '\u017D',
        0x9A to '\u0131',
        0x9B to '\u0142',
        0x9C to '\u0153',
        0x9D to '\u0161',
        0x9E to '\u017E',
    )
}
