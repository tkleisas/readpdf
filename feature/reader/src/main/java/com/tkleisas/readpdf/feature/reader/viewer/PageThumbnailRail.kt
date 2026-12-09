package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import com.tkleisas.readpdf.feature.reader.R

@Composable
fun PageThumbnailRail(
    session: PdfDocumentSession,
    info: PdfDocumentInfo,
    currentPage: Int,
    invertPageColors: Boolean,
    onPageClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val railState = rememberLazyListState()
    val budget = rememberRenderBudget()
    val colorFilter = rememberPageColorFilter(invertPageColors)

    LaunchedEffect(currentPage) {
        if (info.pageCount > 0) {
            railState.animateScrollToItem(currentPage.coerceIn(0, info.pageCount - 1))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            text = stringResource(R.string.reader_pages_header),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )

        LazyColumn(
            state = railState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                count = info.pageCount,
                key = { pageIndex -> pageIndex },
            ) { pageIndex ->
                ThumbnailItem(
                    session = session,
                    pageIndex = pageIndex,
                    pageSize = info.pageSizes[pageIndex],
                    selected = pageIndex == currentPage,
                    budget = budget,
                    colorFilter = colorFilter,
                    onClick = { onPageClick(pageIndex) },
                )
            }
        }
    }
}

@Composable
private fun ThumbnailItem(
    session: PdfDocumentSession,
    pageIndex: Int,
    pageSize: PdfPageSize,
    selected: Boolean,
    budget: RenderBudget,
    colorFilter: androidx.compose.ui.graphics.ColorFilter?,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val widthPx = with(density) { 104.dp.roundToPx() }
    val image = rememberPdfPageImage(
        session = session,
        pageIndex = pageIndex,
        pageSize = pageSize,
        displayWidthPx = widthPx,
        budget = budget,
    )
    val description = stringResource(R.string.reader_thumbnail_description, pageIndex + 1)
    val corner = RoundedCornerShape(6.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("reader_thumbnail_$pageIndex"),
    ) {
        Surface(
            shape = corner,
            color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            modifier = Modifier
                .width(124.dp)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = corner,
                ),
        ) {
            Box(
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth()
                    .aspectRatio(pageSize.aspectRatio)
                    .background(if (colorFilter != null) Color.Black else ReaderColors.PagePaper)
                    .clip(RoundedCornerShape(2.dp)),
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
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            painter = painterResource(R.drawable.ic_pdf_document),
                            contentDescription = null,
                            tint = Color(0xFF8A938E),
                            modifier = Modifier.width(24.dp).height(24.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = (pageIndex + 1).toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
