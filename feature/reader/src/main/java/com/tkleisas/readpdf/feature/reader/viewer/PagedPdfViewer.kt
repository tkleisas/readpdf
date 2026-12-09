package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.geometry.FitMode
import com.tkleisas.readpdf.core.pdf.geometry.PageViewportGeometry
import com.tkleisas.readpdf.core.pdf.geometry.PagedPageLayout
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

@Composable
fun PagedPdfViewer(
    session: PdfDocumentSession,
    info: PdfDocumentInfo,
    viewportState: ReaderViewportState,
    invertPageColors: Boolean,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(
        initialPage = viewportState.currentPage,
        pageCount = { info.pageCount },
    )
    var currentPageZoomed by remember { mutableStateOf(false) }
    val colorFilter = rememberPageColorFilter(invertPageColors)

    DisposableEffect(viewportState, pagerState) {
        val unregister = viewportState.registerJumpHandler { page, animate ->
            if (animate) {
                pagerState.animateScrollToPage(page)
            } else {
                pagerState.scrollToPage(page)
            }
        }
        onDispose(unregister)
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { pageIndex ->
                currentPageZoomed = false
                viewportState.onViewportPageChanged(pageIndex)
            }
    }

    HorizontalPager(
        state = pagerState,
        userScrollEnabled = !currentPageZoomed,
        modifier = modifier
            .fillMaxSize()
            .background(ReaderColors.PageArea)
            .testTag("reader_paged_pager"),
    ) { pageIndex ->
        PagedPage(
            session = session,
            pageIndex = pageIndex,
            pageSize = info.pageSizes[pageIndex],
            pageCount = info.pageCount,
            colorFilter = colorFilter,
            onZoomChanged = { zoomed ->
                if (pageIndex == pagerState.currentPage) {
                    currentPageZoomed = zoomed
                }
            },
        )
    }
}

@Composable
private fun PagedPage(
    session: PdfDocumentSession,
    pageIndex: Int,
    pageSize: PdfPageSize,
    pageCount: Int,
    colorFilter: ColorFilter?,
    onZoomChanged: (Boolean) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reader_paged_page_$pageIndex"),
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = constraints.maxWidth.toFloat()
        val viewportHeightPx = constraints.maxHeight.toFloat()
        val paddingPx = with(density) { 16.dp.toPx() }
        val budget = rememberRenderBudget()

        var zoom by remember { mutableFloatStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }

        val layout = remember(pageSize, viewportWidthPx, viewportHeightPx, zoom, pan) {
            PagedPageLayout.calculate(
                pageSize = pageSize,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                zoom = zoom,
                horizontalPaddingPx = paddingPx,
                verticalPaddingPx = paddingPx,
                fitMode = FitMode.PAGE,
                panX = pan.x,
                panY = pan.y,
            )
        }

        val image = rememberPdfPageImage(
            session = session,
            pageIndex = pageIndex,
            pageSize = pageSize,
            displayWidthPx = layout.widthPx.roundToInt().coerceAtLeast(1),
            budget = budget,
        )

        LaunchedEffect(zoom) {
            onZoomChanged(zoom > 1.001f)
        }

        val latestZoom by rememberUpdatedState(zoom)
        val latestPan by rememberUpdatedState(pan)

        val gestureModifier = Modifier.pointerInput(
            pageSize,
            viewportWidthPx,
            viewportHeightPx,
            paddingPx,
        ) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

                var gestureZoom = latestZoom
                var gesturePan = latestPan

                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }

                    if (pressed.size >= 2) {
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = centroidOf(pressed) ?: Offset.Zero

                        val oldLayout = PagedPageLayout.calculate(
                            pageSize = pageSize,
                            viewportWidthPx = viewportWidthPx,
                            viewportHeightPx = viewportHeightPx,
                            zoom = gestureZoom,
                            horizontalPaddingPx = paddingPx,
                            verticalPaddingPx = paddingPx,
                            fitMode = FitMode.PAGE,
                            panX = gesturePan.x,
                            panY = gesturePan.y,
                        )

                        val pageFractionX = if (oldLayout.widthPx > 0f) {
                            ((centroid.x - oldLayout.leftPx) / oldLayout.widthPx)
                                .coerceIn(0f, 1f)
                        } else {
                            0.5f
                        }
                        val pageFractionY = if (oldLayout.heightPx > 0f) {
                            ((centroid.y - oldLayout.topPx) / oldLayout.heightPx)
                                .coerceIn(0f, 1f)
                        } else {
                            0.5f
                        }

                        gestureZoom = PageViewportGeometry.clampZoom(gestureZoom * zoomChange)
                        gesturePan += panChange

                        val noPanLayout = PagedPageLayout.calculate(
                            pageSize = pageSize,
                            viewportWidthPx = viewportWidthPx,
                            viewportHeightPx = viewportHeightPx,
                            zoom = gestureZoom,
                            horizontalPaddingPx = paddingPx,
                            verticalPaddingPx = paddingPx,
                            fitMode = FitMode.PAGE,
                            panX = 0f,
                            panY = 0f,
                        )
                        gesturePan = Offset(
                            x = centroid.x - pageFractionX * noPanLayout.widthPx -
                                noPanLayout.leftPx,
                            y = centroid.y - pageFractionY * noPanLayout.heightPx -
                                noPanLayout.topPx,
                        )

                        zoom = gestureZoom
                        pan = gesturePan
                        event.changes.forEach { change ->
                            if (change.pressed) change.consume()
                        }
                    } else if (pressed.size == 1 && gestureZoom > 1.001f) {
                        val delta = pressed.first().positionChange()
                        gesturePan += delta
                        pan = gesturePan
                        event.changes.forEach { change ->
                            if (change.pressed) change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }

        val doubleTapModifier = Modifier.pointerInput(pageIndex) {
            detectTapGestures(
                onDoubleTap = {
                    if (latestZoom > 1.001f) {
                        zoom = 1f
                        pan = Offset.Zero
                    } else {
                        zoom = PageViewportGeometry.DOUBLE_TAP_ZOOM
                        pan = Offset.Zero
                    }
                },
            )
        }

        val description = "Page ${pageIndex + 1} of $pageCount"
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(doubleTapModifier)
                .then(gestureModifier)
                .semantics { contentDescription = description },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val left = layout.leftPx
                val top = layout.topPx
                val width = layout.widthPx
                val height = layout.heightPx
                if (width > 0f && height > 0f) {
                    drawRect(
                        color = ReaderColors.PageShadow,
                        topLeft = Offset(left + 3f, top + 4f),
                        size = androidx.compose.ui.geometry.Size(width, height),
                    )
                    drawRect(
                        color = if (colorFilter != null) {
                            androidx.compose.ui.graphics.Color.Black
                        } else {
                            ReaderColors.PagePaper
                        },
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(width, height),
                    )
                    image?.let { bitmap ->
                        drawImage(
                            image = bitmap,
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(
                                width.roundToInt().coerceAtLeast(1),
                                height.roundToInt().coerceAtLeast(1),
                            ),
                            filterQuality = FilterQuality.Medium,
                            colorFilter = colorFilter,
                        )
                    }
                }
            }

            if (image == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

private fun centroidOf(pressed: List<PointerInputChange>): Offset? {
    if (pressed.isEmpty()) return null
    var x = 0f
    var y = 0f
    pressed.forEach {
        x += it.position.x
        y += it.position.y
    }
    return Offset(x / pressed.size, y / pressed.size)
}
