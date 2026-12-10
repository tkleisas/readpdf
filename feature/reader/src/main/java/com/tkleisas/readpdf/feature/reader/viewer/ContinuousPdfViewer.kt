package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.geometry.PageViewportGeometry
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import com.tkleisas.readpdf.feature.reader.R
import com.tkleisas.readpdf.feature.reader.ReaderSelectionState
import com.tkleisas.readpdf.feature.reader.SearchHit
import com.tkleisas.readpdf.feature.reader.SelectionHandle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.roundToInt

private val PageGap = 12.dp
private val PageVerticalPadding = 12.dp
private val PageCorner = RoundedCornerShape(2.dp)

@Composable
fun ContinuousPdfViewer(
    session: PdfDocumentSession,
    info: PdfDocumentInfo,
    viewportState: ReaderViewportState,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    invertPageColors: Boolean,
    searchHits: List<SearchHit> = emptyList(),
    currentSearchHitId: Long? = null,
    selection: ReaderSelectionState? = null,
    textSelectionEnabled: Boolean = false,
    linksEnabled: Boolean = false,
    onStartSelection: (Int, PagePoint) -> Unit = { _, _ -> },
    onMoveSelectionHandle: (SelectionHandle, PagePoint) -> Unit = { _, _ -> },
    onClearSelection: () -> Unit = {},
    onLinkTarget: (PdfLinkTarget) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportWidthPx = constraints.maxWidth.toFloat()
        val contentWidthPx = viewportWidthPx * zoom
        val contentWidthDp = with(density) { contentWidthPx.toDp() }

        val horizontalScroll = rememberScrollState()
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = viewportState.currentPage,
        )
        val budget = rememberRenderBudget()
        val colorFilter = rememberPageColorFilter(invertPageColors)
        val searchHitsByPage = remember(searchHits) {
            searchHits.groupBy { it.pageIndex }
        }
        val latestZoom by rememberUpdatedState(zoom)
        var zoomAnchor by remember { mutableStateOf<HorizontalZoomAnchor?>(null) }

        LaunchedEffect(zoom, horizontalScroll.maxValue) {
            val anchor = zoomAnchor ?: return@LaunchedEffect
            val target = (
                anchor.contentFraction * contentWidthPx - anchor.viewportX
                ).coerceIn(
                0f,
                (contentWidthPx - viewportWidthPx).coerceAtLeast(0f),
            )
            horizontalScroll.scrollTo(target.roundToInt())
            if (abs(horizontalScroll.value - target) < 1f) {
                zoomAnchor = null
            }
        }

        DisposableEffect(viewportState, listState) {
            val unregister = viewportState.registerJumpHandler { page, fraction, animate ->
                val pageHeightPx = info.pageSize(page)?.let { size ->
                    contentWidthPx / size.aspectRatio
                } ?: 0f
                val pixelOffset = (pageHeightPx * fraction).toInt().coerceAtLeast(0)
                if (animate) {
                    listState.animateScrollToItem(page, pixelOffset)
                } else {
                    listState.scrollToItem(page, pixelOffset)
                }
            }
            onDispose(unregister)
        }

        LaunchedEffect(listState) {
            snapshotFlow {
                val layout = listState.layoutInfo
                mostVisiblePage(
                    items = layout.visibleItemsInfo.map { item ->
                        VisiblePageItem(
                            index = item.index,
                            offset = item.offset,
                            size = item.size,
                        )
                    },
                    viewportStart = layout.viewportStartOffset,
                    viewportEnd = layout.viewportEndOffset,
                    fallback = listState.firstVisibleItemIndex,
                )
            }
                .distinctUntilChanged()
                .collect { pageIndex ->
                    viewportState.onViewportPageChanged(pageIndex)
                }
        }

        val pinchModifier = Modifier.pointerInput(viewportWidthPx) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var gestureZoom = latestZoom

                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        val zoomChange = event.calculateZoom()
                        val nextZoom = PageViewportGeometry.clampZoom(
                            gestureZoom * zoomChange,
                        )
                        val oldContentWidth = viewportWidthPx * gestureZoom
                        val centroid = event.calculateCentroid(useCurrent = true)
                        val fingerPan = event.calculatePan()
                        if (gestureZoom > 1.001f && fingerPan.x != 0f) {
                            horizontalScroll.dispatchRawDelta(-fingerPan.x)
                        }
                        if (oldContentWidth > 0f && centroid != Offset.Unspecified && nextZoom != gestureZoom) {
                            val contentFraction = (
                                (horizontalScroll.value + centroid.x) / oldContentWidth
                                ).coerceIn(0f, 1f)
                            zoomAnchor = HorizontalZoomAnchor(
                                contentFraction = contentFraction,
                                viewportX = centroid.x,
                            )
                        }
                        gestureZoom = nextZoom
                        onZoomChange(gestureZoom)
                        event.changes.forEach { change ->
                            if (change.pressed) change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(ReaderColors.PageArea)
                .then(pinchModifier),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScroll)
                    .testTag("reader_continuous_horizontal_scroll"),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .testTag("reader_continuous_list"),
                    contentPadding = PaddingValues(vertical = PageVerticalPadding),
                    verticalArrangement = Arrangement.spacedBy(PageGap),
                ) {
                    items(
                        count = info.pageCount,
                        key = { pageIndex -> pageIndex },
                    ) { pageIndex ->
                        ContinuousPage(
                            session = session,
                            pageIndex = pageIndex,
                            pageSize = info.pageSizes[pageIndex],
                            pageCount = info.pageCount,
                            displayWidthPx = contentWidthPx.roundToInt(),
                            budget = budget,
                            colorFilter = colorFilter,
                            searchHits = searchHitsByPage[pageIndex].orEmpty(),
                            currentSearchHitId = currentSearchHitId,
                            selection = selection?.takeIf { it.pageIndex == pageIndex },
                            textSelectionEnabled = textSelectionEnabled,
                            linksEnabled = linksEnabled,
                            onDoubleTap = { tapOffset ->
                                val currentZoom = latestZoom
                                val nextZoom = PageViewportGeometry.doubleTapZoom(currentZoom)
                                val contentWidthPx = viewportWidthPx * currentZoom
                                if (contentWidthPx > 0f) {
                                    val contentFraction = (
                                        tapOffset.x / contentWidthPx
                                        ).coerceIn(0f, 1f)
                                    val viewportX = (
                                        tapOffset.x - horizontalScroll.value
                                        ).coerceAtLeast(0f)
                                    zoomAnchor = HorizontalZoomAnchor(
                                        contentFraction = contentFraction,
                                        viewportX = viewportX,
                                    )
                                }
                                onZoomChange(nextZoom)
                            },
                            onStartSelection = { point -> onStartSelection(pageIndex, point) },
                            onMoveSelectionHandle = onMoveSelectionHandle,
                            onClearSelection = onClearSelection,
                            onLinkTarget = onLinkTarget,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinuousPage(
    session: PdfDocumentSession,
    pageIndex: Int,
    pageSize: PdfPageSize,
    pageCount: Int,
    displayWidthPx: Int,
    budget: RenderBudget,
    colorFilter: ColorFilter?,
    searchHits: List<SearchHit>,
    currentSearchHitId: Long?,
    selection: ReaderSelectionState?,
    textSelectionEnabled: Boolean,
    linksEnabled: Boolean,
    onDoubleTap: (Offset) -> Unit,
    onStartSelection: (PagePoint) -> Unit,
    onMoveSelectionHandle: (SelectionHandle, PagePoint) -> Unit,
    onClearSelection: () -> Unit,
    onLinkTarget: (PdfLinkTarget) -> Unit,
) {
    val image = rememberPdfPageImage(
        session = session,
        pageIndex = pageIndex,
        pageSize = pageSize,
        displayWidthPx = displayWidthPx,
        budget = budget,
    )
    val description = stringResource(R.string.reader_page_description, pageIndex + 1, pageCount)
    val scale = displayWidthPx.toFloat() / pageSize.widthPoints
    val displayHeightPx = displayWidthPx / pageSize.aspectRatio
    val coordinates = PageInteractionCoordinates(
        pageToLocal = { point -> Offset(point.x * scale, point.y * scale) },
        localToPage = { offset -> PagePoint(offset.x / scale, offset.y / scale) },
        containsLocal = { offset ->
            offset.x in 0f..displayWidthPx.toFloat() &&
                offset.y in 0f..displayHeightPx
        },
    )
    var links by remember(session, pageIndex, linksEnabled) {
        mutableStateOf(emptyList<PdfLink>())
    }
    LaunchedEffect(session, pageIndex, linksEnabled) {
        links = if (linksEnabled) {
            try {
                session.pageLinks(pageIndex)
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(pageSize.aspectRatio)
            .shadow(elevation = 3.dp, shape = PageCorner)
            .clip(PageCorner)
            .background(if (colorFilter != null) Color.Black else ReaderColors.PagePaper)
            .semantics { contentDescription = description }
            .testTag("reader_page_$pageIndex"),
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            PagePlaceholder(
                pageIndex = pageIndex,
                inverted = colorFilter != null,
            )
        }

        if (searchHits.isNotEmpty()) {
            SearchHighlightOverlay(
                pageSize = pageSize,
                searchHits = searchHits,
                currentSearchHitId = currentSearchHitId,
            )
        }

        PageInteractionLayer(
            pageSize = pageSize,
            coordinates = coordinates,
            gestureKey = displayWidthPx,
            selection = selection,
            selectionEnabled = textSelectionEnabled,
            linksEnabled = linksEnabled,
            links = links,
            onDoubleTap = onDoubleTap,
            onStartSelection = onStartSelection,
            onMoveSelectionHandle = onMoveSelectionHandle,
            onClearSelection = onClearSelection,
            onLinkTarget = onLinkTarget,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun SearchHighlightOverlay(
    pageSize: PdfPageSize,
    searchHits: List<SearchHit>,
    currentSearchHitId: Long?,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scale = size.width / pageSize.widthPoints

        fun drawHit(hit: SearchHit, color: androidx.compose.ui.graphics.Color) {
            hit.bounds.forEach { rect ->
                drawRect(
                    color = color,
                    topLeft = Offset(rect.left * scale, rect.top * scale),
                    size = Size(rect.width * scale, rect.height * scale),
                )
            }
        }

        searchHits.forEach { hit ->
            if (hit.id != currentSearchHitId) {
                drawHit(hit, ReaderColors.SearchHighlight)
            }
        }
        searchHits.firstOrNull { it.id == currentSearchHitId }?.let { hit ->
            drawHit(hit, ReaderColors.CurrentSearchHighlight)
        }
    }
}

@Composable
private fun PagePlaceholder(
    pageIndex: Int,
    inverted: Boolean,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = if (inverted) {
                    Color.White.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.width(28.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.reader_page_loading, pageIndex + 1),
                color = if (inverted) Color.White else Color(0xFF66706B),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private data class HorizontalZoomAnchor(
    val contentFraction: Float,
    val viewportX: Float,
)
