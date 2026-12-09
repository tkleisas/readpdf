package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.geometry.PageViewportGeometry
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.flow.distinctUntilChanged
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
        val latestZoom by rememberUpdatedState(zoom)

        DisposableEffect(viewportState, listState) {
            val unregister = viewportState.registerJumpHandler { page, animate ->
                if (animate) {
                    listState.animateScrollToItem(page)
                } else {
                    listState.scrollToItem(page)
                }
            }
            onDispose(unregister)
        }

        LaunchedEffect(listState) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { pageIndex ->
                    viewportState.onViewportPageChanged(pageIndex)
                }
        }

        val pinchModifier = Modifier.pointerInput(viewportWidthPx) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startZoom = latestZoom
                var accumulated = 1f

                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                        accumulated *= event.calculateZoom()
                        onZoomChange(
                            PageViewportGeometry.clampZoom(startZoom * accumulated),
                        )
                        event.changes.forEach { change ->
                            if (change.pressed) change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }

        val doubleTapModifier = Modifier.pointerInput(viewportWidthPx) {
            detectTapGestures(
                onDoubleTap = {
                    onZoomChange(PageViewportGeometry.doubleTapZoom(latestZoom))
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(ReaderColors.PageArea)
                .then(doubleTapModifier)
                .then(pinchModifier),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScroll),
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
) {
    val image = rememberPdfPageImage(
        session = session,
        pageIndex = pageIndex,
        pageSize = pageSize,
        displayWidthPx = displayWidthPx,
        budget = budget,
    )
    val description = "Page ${pageIndex + 1} of $pageCount"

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
                text = "Page ${pageIndex + 1}",
                color = if (inverted) Color.White else Color(0xFF66706B),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
