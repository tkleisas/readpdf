package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import com.tkleisas.readpdf.feature.reader.ReaderSelectionState
import com.tkleisas.readpdf.feature.reader.SelectionHandle
import kotlin.math.sqrt

internal class PageInteractionCoordinates(
    val pageToLocal: (PagePoint) -> Offset,
    val localToPage: (Offset) -> PagePoint,
    val containsLocal: (Offset) -> Boolean,
)

internal fun PageRect.contains(point: PagePoint): Boolean {
    return point.x in left..right && point.y in top..bottom
}

@Composable
internal fun PageInteractionLayer(
    pageSize: PdfPageSize,
    coordinates: PageInteractionCoordinates,
    gestureKey: Any,
    selection: ReaderSelectionState?,
    selectionEnabled: Boolean,
    linksEnabled: Boolean,
    links: List<PdfLink>,
    onDoubleTap: (Offset) -> Unit,
    onStartSelection: (PagePoint) -> Unit,
    onMoveSelectionHandle: (SelectionHandle, PagePoint) -> Unit,
    onClearSelection: () -> Unit,
    onLinkTarget: (PdfLinkTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val handleRadiusPx = with(density) { 7.dp.toPx() }
    val handleStrokePx = with(density) { 2.dp.toPx() }
    val handleHitRadiusPx = with(density) { 32.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary

    val baseGestures = Modifier.pointerInput(
        gestureKey,
        selectionEnabled,
        linksEnabled,
        links,
    ) {
        detectTapGestures(
            onTap = { offset ->
                if (linksEnabled && coordinates.containsLocal(offset)) {
                    val pagePoint = coordinates.localToPage(offset)
                    links.firstOrNull { link ->
                        link.bounds.any { it.contains(pagePoint) }
                    }?.let { link -> onLinkTarget(link.target) }
                }
            },
            onDoubleTap = { offset ->
                if (coordinates.containsLocal(offset)) {
                    onDoubleTap(offset)
                }
            },
            onLongPress = { offset ->
                if (selectionEnabled && coordinates.containsLocal(offset)) {
                    onStartSelection(clampedPagePoint(coordinates.localToPage(offset), pageSize))
                }
            },
        )
    }

    val currentSelection by rememberUpdatedState(selection)

    val handleGestures = Modifier.pointerInput(
        gestureKey,
        selection?.pageIndex,
    ) {
        if (currentSelection == null) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown()
            val activeSelection = currentSelection ?: return@awaitEachGesture
            val startLocal = coordinates.pageToLocal(activeSelection.start)
            val endLocal = coordinates.pageToLocal(activeSelection.end)
            val startDistance = distance(down.position, startLocal)
            val endDistance = distance(down.position, endLocal)
            val nearestDistance = minOf(startDistance, endDistance)
            if (nearestDistance > handleHitRadiusPx) {
                onClearSelection()
                return@awaitEachGesture
            }
            val activeHandle = if (startDistance < endDistance) {
                SelectionHandle.START
            } else {
                SelectionHandle.END
            }
            var moved = false

            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.pressed) {
                    if (change.positionChange().getDistance() > 0.5f) {
                        moved = true
                    }
                    val pagePoint = clampedPagePoint(
                        coordinates.localToPage(change.position),
                        pageSize,
                    )
                    onMoveSelectionHandle(activeHandle, pagePoint)
                    change.consume()
                }
            } while (event.changes.any { it.pressed })

            if (!moved) onClearSelection()
        }
    }

    val gestureModifier = if (selection == null) baseGestures else handleGestures

    Canvas(modifier = modifier.then(gestureModifier)) {
        val current = selection ?: return@Canvas

        current.bounds.forEach { rect ->
            val topLeft = coordinates.pageToLocal(PagePoint(rect.left, rect.top))
            val bottomRight = coordinates.pageToLocal(PagePoint(rect.right, rect.bottom))
            drawRect(
                color = ReaderColors.SelectionHighlight,
                topLeft = topLeft,
                size = Size(
                    (bottomRight.x - topLeft.x).coerceAtLeast(0f),
                    (bottomRight.y - topLeft.y).coerceAtLeast(0f),
                ),
            )
        }

        val start = coordinates.pageToLocal(current.start)
        val end = coordinates.pageToLocal(current.end)
        drawHandle(start, handleRadiusPx, handleStrokePx, primary)
        drawHandle(end, handleRadiusPx, handleStrokePx, primary)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHandle(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    color: Color,
) {
    drawCircle(color = Color.White, radius = radius, center = center)
    drawCircle(
        color = color,
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth),
    )
}

private fun distance(first: Offset, second: Offset): Float {
    val dx = first.x - second.x
    val dy = first.y - second.y
    return sqrt(dx * dx + dy * dy)
}

private fun clampedPagePoint(
    point: PagePoint,
    pageSize: PdfPageSize,
): PagePoint {
    return PagePoint(
        x = point.x.coerceIn(0f, pageSize.widthPoints),
        y = point.y.coerceIn(0f, pageSize.heightPoints),
    )
}
