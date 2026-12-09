package com.tkleisas.readpdf.core.pdf.platform

import android.annotation.SuppressLint
import android.graphics.RectF
import android.graphics.pdf.content.PdfPageGotoLinkContent
import android.graphics.pdf.content.PdfPageLinkContent
import android.graphics.pdf.models.PageMatchBounds
import android.graphics.pdf.models.selection.PageSelection
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import kotlin.math.max
import kotlin.math.min

internal fun RectF.toPageRect(): PageRect {
    return PageRect(
        left = min(left, right),
        top = min(top, bottom),
        right = max(left, right),
        bottom = max(top, bottom),
    )
}

@SuppressLint("NewApi")
internal fun PageMatchBounds.toTextMatch(): TextMatch? {
    val mapped = bounds
        .map { it.toPageRect() }
        .filter { it.width > 0f && it.height > 0f }
    if (mapped.isEmpty()) return null
    return TextMatch(bounds = mapped, textStartIndex = textStartIndex)
}

@SuppressLint("NewApi")
internal fun PageSelection.toTextSelection(): TextSelection? {
    val contents = selectedTextContents
    if (contents.isEmpty()) return null

    val text = contents.joinToString(separator = "\n") { it.text }
    val bounds = contents
        .flatMap { it.bounds }
        .map { it.toPageRect() }
        .filter { it.width > 0f && it.height > 0f }

    return TextSelection(text = text, bounds = bounds)
}

@SuppressLint("NewApi")
internal fun PdfPageLinkContent.toPdfLink(): PdfLink? {
    val mapped = bounds.toPageRects()
    if (mapped.isEmpty()) return null
    val target = uri.toString()
    if (target.isBlank()) return null
    return PdfLink(bounds = mapped, target = PdfLinkTarget.External(target))
}

@SuppressLint("NewApi")
internal fun PdfPageGotoLinkContent.toPdfLink(): PdfLink? {
    val mapped = bounds.toPageRects()
    if (mapped.isEmpty()) return null
    val destination = destination
    return PdfLink(
        bounds = mapped,
        target = PdfLinkTarget.Internal(
            pageIndex = destination.pageNumber,
            x = destination.xCoordinate,
            y = destination.yCoordinate,
            zoom = destination.zoom,
        ),
    )
}

private fun List<RectF>.toPageRects(): List<PageRect> {
    return map { it.toPageRect() }.filter { it.width > 0f && it.height > 0f }
}

internal fun RenderMode.toPlatformRenderMode(): Int {
    return when (this) {
        RenderMode.DISPLAY -> android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
        RenderMode.PRINT -> android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT
    }
}
