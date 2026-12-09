package com.tkleisas.readpdf.core.pdf.outline

internal sealed interface PdfObject

internal data class PdfNumber(val value: Double) : PdfObject {
    fun toIntOrNull(): Int? {
        if (!value.isFinite()) return null
        val integer = value.toLong()
        if (integer < Int.MIN_VALUE || integer > Int.MAX_VALUE) return null
        if (integer.toDouble() != value) return null
        return integer.toInt()
    }
}

internal data class PdfBoolean(val value: Boolean) : PdfObject

internal data object PdfNull : PdfObject

internal data class PdfName(val value: String) : PdfObject

internal data class PdfString(val bytes: ByteArray) : PdfObject

internal data class PdfArray(val values: List<PdfObject>) : PdfObject

internal data class PdfDictionary(val entries: Map<String, PdfObject>) : PdfObject {
    operator fun get(key: String): PdfObject? = entries[key]
}

internal data class PdfRef(val number: Int, val generation: Int) : PdfObject

internal data class PdfStream(
    val dictionary: PdfDictionary,
    val data: ByteArray,
) : PdfObject

internal data class PdfKeyword(val value: String) : PdfObject

internal open class PdfParseException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

internal class PdfEofException : PdfParseException("Unexpected end of PDF data")
