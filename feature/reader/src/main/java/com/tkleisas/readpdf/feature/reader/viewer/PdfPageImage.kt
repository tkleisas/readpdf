package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import com.tkleisas.readpdf.core.pdf.geometry.PageRenderSizing
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Renders one page at the best resolution allowed by the device budget. The
 * previous image is kept visible while a zoomed re-render is in flight, and a
 * short debounce avoids re-rendering on every pinch frame.
 */
@Composable
fun rememberPdfPageImage(
    session: PdfDocumentSession,
    pageIndex: Int,
    pageSize: PdfPageSize,
    displayWidthPx: Int,
    budget: RenderBudget,
    renderMode: RenderMode = RenderMode.DISPLAY,
): ImageBitmap? {
    val target = remember(pageSize, displayWidthPx, budget, renderMode) {
        val displayScale = displayWidthPx.toFloat() / pageSize.widthPoints
        PageRenderSizing.calculate(
            page = pageSize,
            displayScale = displayScale,
            maxPixels = budget.maxPixels,
            maxDimension = budget.maxDimension,
        )
    }

    var image by remember(session, pageIndex) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(
        session,
        pageIndex,
        target.widthPx,
        target.heightPx,
        renderMode,
    ) {
        val existing = image
        if (existing != null) {
            delay(ZOOM_RENDER_DEBOUNCE_MILLIS)
        }

        val bitmap = try {
            session.renderPage(
                PageRenderRequest(
                    pageIndex = pageIndex,
                    targetWidthPx = target.widthPx,
                    targetHeightPx = target.heightPx,
                    renderMode = renderMode,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return@LaunchedEffect
        }

        image = bitmap.asImageBitmap()
    }

    return image
}

@Composable
fun rememberPageColorFilter(invertPageColors: Boolean): ColorFilter? {
    return remember(invertPageColors) {
        if (!invertPageColors) {
            null
        } else {
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }
}

fun PdfPageSize.displayWidthPx(zoom: Float, viewportWidthPx: Int): Int {
    return (viewportWidthPx * zoom).roundToInt()
}

private const val ZOOM_RENDER_DEBOUNCE_MILLIS = 90L
