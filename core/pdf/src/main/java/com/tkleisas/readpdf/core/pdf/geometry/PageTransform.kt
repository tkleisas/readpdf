package com.tkleisas.readpdf.core.pdf.geometry

/**
 * Affine mapping between PDF page coordinates and the content coordinate system
 * used by a reader viewport. The mapping is intentionally limited to a uniform
 * scale plus a translation, which is all PDF page display requires.
 */
data class PageTransform(
    val pageSize: PdfPageSize,
    val originXpx: Float,
    val originYpx: Float,
    val scale: Float,
) {
    fun pageToContent(point: PagePoint): ContentPoint {
        return ContentPoint(
            x = originXpx + point.x * scale,
            y = originYpx + point.y * scale,
        )
    }

    fun contentToPage(point: ContentPoint): PagePoint {
        if (scale == 0f) return PagePoint(0f, 0f)
        return PagePoint(
            x = (point.x - originXpx) / scale,
            y = (point.y - originYpx) / scale,
        )
    }

    fun pageRectToContent(rect: PageRect): ContentRect {
        return ContentRect(
            left = originXpx + rect.left * scale,
            top = originYpx + rect.top * scale,
            right = originXpx + rect.right * scale,
            bottom = originYpx + rect.bottom * scale,
        )
    }

    fun contentRectToPage(rect: ContentRect): PageRect {
        if (scale == 0f) {
            return PageRect(0f, 0f, 0f, 0f)
        }
        return PageRect(
            left = (rect.left - originXpx) / scale,
            top = (rect.top - originYpx) / scale,
            right = (rect.right - originXpx) / scale,
            bottom = (rect.bottom - originYpx) / scale,
        )
    }
}
