package com.tkleisas.readpdf.core.pdf.outline

/**
 * Extracts a document outline without a third-party PDF parser. Only document
 * structure is parsed: cross-reference data, the page tree, outline objects,
 * and named destinations. Rendering remains with PlatformPdfSessionFactory.
 */
internal class PdfOutlineParser(
    private val input: PdfInput,
) {
    fun parse(): OutlineResult {
        return try {
            parseOrThrow()
        } catch (_: PdfParseException) {
            unavailableOrDamaged()
        } catch (_: RuntimeException) {
            unavailableOrDamaged()
        }
    }

    private fun parseOrThrow(): OutlineResult {
        val xref = PdfXrefReader(input).read()
            ?: return unavailableOrDamaged()

        if (xref.trailer["Encrypt"] != null) {
            return OutlineResult.Unavailable(OutlineUnavailableReason.ENCRYPTED)
        }

        val resolver = PdfObjectResolver(input, xref)
        val root = resolver.dictionary(xref.trailer["Root"])
            ?: return OutlineResult.Unavailable(OutlineUnavailableReason.DAMAGED)

        val outlines = resolver.dictionary(root["Outlines"])
            ?: return OutlineResult.Available(emptyList())

        val pageIndexes = buildPageIndex(resolver, root)
        val destinations = NamedDestinationIndex(resolver, root, pageIndexes)

        val entries = readOutline(
            root = outlines,
            resolver = resolver,
            pageIndexes = pageIndexes,
            destinations = destinations,
        )
        return OutlineResult.Available(entries)
    }

    private fun unavailableOrDamaged(): OutlineResult.Unavailable {
        val tailSize = input.length.coerceAtMost(ENCRYPT_SCAN_BYTES)
        if (tailSize > 0) {
            val tail = input.read(input.length - tailSize, tailSize.toInt())
            if (containsAscii(tail, "/Encrypt")) {
                return OutlineResult.Unavailable(OutlineUnavailableReason.ENCRYPTED)
            }
        }
        return OutlineResult.Unavailable(OutlineUnavailableReason.DAMAGED)
    }

    private fun buildPageIndex(
        resolver: PdfObjectResolver,
        root: PdfDictionary,
    ): Map<Int, Int> {
        val result = LinkedHashMap<Int, Int>()
        val visited = HashSet<Int>()
        var nextIndex = 0

        fun walk(node: PdfObject?, nodeRef: PdfRef?) {
            if (visited.size > MAX_PAGES) return
            if (nodeRef != null && !visited.add(nodeRef.number)) return
            val dictionary = resolver.dictionary(node) ?: return
            val type = resolver.name(dictionary["Type"])
            val kids = resolver.array(dictionary["Kids"])

            if (type == "Page" || kids == null) {
                if (nodeRef != null) {
                    result[nodeRef.number] = nextIndex
                }
                nextIndex += 1
                return
            }

            kids.values.forEach { kid ->
                walk(kid, kid as? PdfRef)
            }
        }

        val pagesObject = root["Pages"]
        walk(pagesObject, pagesObject as? PdfRef)
        return result
    }

    private fun readOutline(
        root: PdfDictionary,
        resolver: PdfObjectResolver,
        pageIndexes: Map<Int, Int>,
        destinations: NamedDestinationIndex,
    ): List<OutlineEntry> {
        val visited = HashSet<Int>()
        var total = 0

        fun readSiblings(start: PdfObject?, depth: Int): List<OutlineEntry> {
            if (depth > MAX_OUTLINE_DEPTH || total >= MAX_OUTLINE_ENTRIES) return emptyList()
            val result = ArrayList<OutlineEntry>()
            var current: PdfObject? = start

            while (current != null && total < MAX_OUTLINE_ENTRIES) {
                val currentRef = current as? PdfRef
                if (currentRef != null && !visited.add(currentRef.number)) break
                val dictionary = resolver.dictionary(current) ?: break

                val title = decodeTitle(resolver, dictionary["Title"])
                val destination = dictionary["Dest"]
                    ?: actionDestination(resolver, dictionary["A"])
                val pageIndex = destinations.pageIndex(destination)

                val children = dictionary["First"]?.let { first ->
                    readSiblings(first, depth + 1)
                } ?: emptyList()

                result += OutlineEntry(
                    title = title,
                    pageIndex = pageIndex,
                    children = children,
                )
                total += 1

                current = dictionary["Next"]
                if (current == null) break
            }
            return result
        }

        val first = root["First"] ?: return emptyList()
        return readSiblings(first, depth = 0)
    }

    private fun actionDestination(
        resolver: PdfObjectResolver,
        action: PdfObject?,
    ): PdfObject? {
        val dictionary = resolver.dictionary(action) ?: return null
        if (resolver.name(dictionary["S"]) != "GoTo") return null
        return dictionary["D"]
    }

    private fun decodeTitle(
        resolver: PdfObjectResolver,
        titleObject: PdfObject?,
    ): String {
        val value = resolver.resolve(titleObject)
        val bytes = when (value) {
            is PdfString -> value.bytes
            else -> return "Untitled"
        }
        return PdfTextDecoder.decode(bytes).ifBlank { "Untitled" }
    }

    private fun containsAscii(bytes: ByteArray, text: String): Boolean {
        val needle = text.toByteArray(Charsets.ISO_8859_1)
        if (needle.isEmpty() || bytes.size < needle.size) return false
        outer@ for (index in 0..bytes.size - needle.size) {
            for (offset in needle.indices) {
                if (bytes[index + offset] != needle[offset]) continue@outer
            }
            return true
        }
        return false
    }

    private inner class NamedDestinationIndex(
        private val resolver: PdfObjectResolver,
        root: PdfDictionary,
        private val pageIndexes: Map<Int, Int>,
    ) {
        private val named = LinkedHashMap<String, PdfObject>()
        private val visitedTrees = HashSet<Int>()

        init {
            resolver.dictionary(root["Dests"])?.entries?.forEach { (key, value) ->
                named.putIfAbsent(key, value)
            }
            val names = resolver.dictionary(root["Names"])
            val dests = resolver.dictionary(names?.get("Dests"))
            if (dests != null) {
                collectNameTree(dests)
            }
        }

        fun pageIndex(destination: PdfObject?): Int? {
            return when (val resolved = destination) {
                null -> null
                is PdfName -> lookupNamed(resolved.value)
                is PdfString -> lookupNamed(PdfTextDecoder.decode(resolved.bytes))
                is PdfArray -> pageIndexFromArray(resolved)
                is PdfDictionary -> pageIndex(resolved["D"])
                is PdfRef -> {
                    val ref = resolved
                    pageIndexes[ref.number] ?: pageIndex(resolver.resolve(ref))
                }

                else -> null
            }
        }

        private fun lookupNamed(key: String): Int? {
            val value = named[key] ?: return null
            return pageIndex(value)
        }

        private fun pageIndexFromArray(array: PdfArray): Int? {
            val first = array.values.firstOrNull() ?: return null
            return when (first) {
                is PdfRef -> pageIndexes[first.number]
                is PdfNumber -> first.toIntOrNull()?.takeIf { it >= 0 }
                else -> null
            }
        }

        private fun collectNameTree(node: PdfDictionary) {
            val names = resolver.array(node["Names"])
            if (names != null) {
                var index = 0
                while (index + 1 < names.values.size && named.size < MAX_NAMED_DESTINATIONS) {
                    val key = names.values[index] as? PdfString
                    val value = names.values[index + 1]
                    if (key != null) {
                        val decoded = PdfTextDecoder.decode(key.bytes)
                        named.putIfAbsent(decoded, value)
                    }
                    index += 2
                }
            }

            val kids = resolver.array(node["Kids"])
            kids?.values?.forEach { kid ->
                val ref = kid as? PdfRef
                if (ref != null && !visitedTrees.add(ref.number)) return@forEach
                val dictionary = resolver.dictionary(kid) ?: return@forEach
                collectNameTree(dictionary)
            }
        }
    }

    private companion object {
        const val MAX_PAGES = 200_000
        const val MAX_OUTLINE_ENTRIES = 10_000
        const val MAX_OUTLINE_DEPTH = 24
        const val MAX_NAMED_DESTINATIONS = 20_000
        const val ENCRYPT_SCAN_BYTES = 512L * 1024L
    }
}
