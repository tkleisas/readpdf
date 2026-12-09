package com.tkleisas.readpdf.core.pdf.outline

internal class PdfObjectResolver(
    private val input: PdfInput,
    private val xref: XrefData,
) {
    private val objectReader = PdfObjectReader(input) { lengthObject ->
        resolveLength(lengthObject)
    }
    private val cache = HashMap<Int, PdfObject?>()
    private val resolving = HashSet<Int>()
    private val objectStreamCache = HashMap<Int, Map<Int, PdfObject>>()

    fun resolve(value: PdfObject?): PdfObject? {
        return when (value) {
            null -> null
            is PdfRef -> resolveRef(value)
            else -> value
        }
    }

    fun resolveRef(ref: PdfRef): PdfObject? {
        if (cache.containsKey(ref.number)) return cache[ref.number]
        if (!resolving.add(ref.number)) return null

        try {
            val result = when (val entry = xref.entries[ref.number]) {
                is XrefEntry.InUse -> {
                    try {
                        objectReader.readIndirectObject(entry.offset).value
                    } catch (_: PdfParseException) {
                        null
                    } catch (_: RuntimeException) {
                        null
                    }
                }

                is XrefEntry.Compressed -> {
                    loadObjectStream(entry.objectStreamNumber)[ref.number]
                }

                XrefEntry.Free, null -> null
            }
            cache[ref.number] = result
            return result
        } finally {
            resolving.remove(ref.number)
        }
    }

    fun dictionary(value: PdfObject?): PdfDictionary? {
        return resolve(value) as? PdfDictionary
    }

    fun array(value: PdfObject?): PdfArray? {
        return resolve(value) as? PdfArray
    }

    fun number(value: PdfObject?): Double? {
        return (resolve(value) as? PdfNumber)?.value
    }

    fun name(value: PdfObject?): String? {
        return (resolve(value) as? PdfName)?.value
    }

    fun stream(value: PdfObject?): PdfStream? {
        return resolve(value) as? PdfStream
    }

    private fun resolveLength(value: PdfObject): Long? {
        return when (value) {
            is PdfNumber -> value.value.toLong()
            is PdfRef -> (resolveRef(value) as? PdfNumber)?.value?.toLong()
            else -> null
        }
    }

    private fun loadObjectStream(streamNumber: Int): Map<Int, PdfObject> {
        objectStreamCache[streamNumber]?.let { return it }

        val entry = xref.entries[streamNumber] as? XrefEntry.InUse ?: return emptyMap()
        val stream = try {
            objectReader.readIndirectObject(entry.offset).value as? PdfStream
        } catch (_: PdfParseException) {
            null
        } catch (_: RuntimeException) {
            null
        } ?: return emptyMap()

        val decoded = try {
            PdfFilters.decode(stream)
        } catch (_: PdfParseException) {
            return emptyMap()
        }

        val count = (stream.dictionary["N"] as? PdfNumber)?.value?.toInt() ?: return emptyMap()
        val first = (stream.dictionary["First"] as? PdfNumber)?.value?.toInt() ?: return emptyMap()
        if (count <= 0 || count > MAX_OBJECTS_PER_STREAM || first < 0 || first >= decoded.size) {
            return emptyMap()
        }

        val headerLexer = PdfLexer(decoded)
        val pairs = ArrayList<Pair<Int, Int>>(count)
        repeat(count) {
            val objectNumber = headerLexer.readInteger()
            val offset = headerLexer.readInteger()
            pairs += objectNumber to offset
        }

        val parsed = LinkedHashMap<Int, PdfObject>(pairs.size)
        pairs.forEach { (objectNumber, offset) ->
            val absolute = first + offset
            if (absolute in decoded.indices) {
                try {
                    parsed[objectNumber] = objectReader.parseValueAt(decoded, absolute)
                } catch (_: PdfParseException) {
                    // Skip an individual damaged object, keep the rest.
                } catch (_: RuntimeException) {
                    // Same policy as above.
                }
            }
        }

        objectStreamCache[streamNumber] = parsed
        return parsed
    }

    private companion object {
        const val MAX_OBJECTS_PER_STREAM = 100_000
    }
}
