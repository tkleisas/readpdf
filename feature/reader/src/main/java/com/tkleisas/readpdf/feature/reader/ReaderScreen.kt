package com.tkleisas.readpdf.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tkleisas.readpdf.core.data.model.PageBookmark
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.outline.OutlineEntry
import com.tkleisas.readpdf.feature.reader.viewer.ContinuousPdfViewer
import com.tkleisas.readpdf.feature.reader.viewer.PageThumbnailRail
import com.tkleisas.readpdf.feature.reader.viewer.PagedPdfViewer
import com.tkleisas.readpdf.feature.reader.viewer.ReaderColors
import com.tkleisas.readpdf.feature.reader.viewer.ReaderViewportState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun ReaderScreen(
    state: ReaderUiState,
    settings: ReaderSettings,
    bookmarks: List<PageBookmark>,
    outline: ReaderOutlineState,
    search: ReaderSearchState,
    session: PdfDocumentSession?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSubmitPassword: (String) -> Unit,
    onPageChanged: (Int) -> Unit,
    onToggleBookmarkAt: (Int) -> Unit,
    onSetReaderMode: (ReaderMode) -> Unit,
    onSetInvertPageColors: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetShowTabletThumbnailRail: (Boolean) -> Unit,
    onPrint: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNextSearchHit: () -> Unit,
    onPreviousSearchHit: () -> Unit,
    onSelectSearchHit: (Int) -> Unit,
    onClearSearch: () -> Unit,
) {
    when (val current = state) {
        ReaderUiState.Idle,
        ReaderUiState.Loading,
        -> ReaderLoadingScreen(onBack = onBack)

        is ReaderUiState.PasswordRequired -> ReaderPasswordScreen(
            passwordRejected = current.passwordRejected,
            onBack = onBack,
            onSubmit = onSubmitPassword,
        )

        is ReaderUiState.Error -> ReaderErrorScreen(
            failure = current.failure,
            onBack = onBack,
            onRetry = onRetry,
        )

        is ReaderUiState.Ready -> {
            if (session == null) {
                ReaderLoadingScreen(onBack = onBack)
            } else {
                ReadyReaderScreen(
                    state = current,
                    settings = settings,
                    bookmarks = bookmarks,
                    outline = outline,
                    search = search,
                    session = session,
                    onBack = onBack,
                    onPageChanged = onPageChanged,
                    onToggleBookmarkAt = onToggleBookmarkAt,
                    onSetReaderMode = onSetReaderMode,
                    onSetInvertPageColors = onSetInvertPageColors,
                    onSetKeepScreenOn = onSetKeepScreenOn,
                    onSetShowTabletThumbnailRail = onSetShowTabletThumbnailRail,
                    onPrint = onPrint,
                    onSearchQueryChange = onSearchQueryChange,
                    onNextSearchHit = onNextSearchHit,
                    onPreviousSearchHit = onPreviousSearchHit,
                    onSelectSearchHit = onSelectSearchHit,
                    onClearSearch = onClearSearch,
                )
            }
        }
    }
}

@Composable
private fun ReadyReaderScreen(
    state: ReaderUiState.Ready,
    settings: ReaderSettings,
    bookmarks: List<PageBookmark>,
    outline: ReaderOutlineState,
    search: ReaderSearchState,
    session: PdfDocumentSession,
    onBack: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onToggleBookmarkAt: (Int) -> Unit,
    onSetReaderMode: (ReaderMode) -> Unit,
    onSetInvertPageColors: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetShowTabletThumbnailRail: (Boolean) -> Unit,
    onPrint: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNextSearchHit: () -> Unit,
    onPreviousSearchHit: () -> Unit,
    onSelectSearchHit: (Int) -> Unit,
    onClearSearch: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val windowWidthDp = configuration.screenWidthDp
    val isTablet = ReaderLayoutPolicy.isTablet(windowWidthDp)
    val showRail = ReaderLayoutPolicy.shouldShowThumbnailRail(
        windowWidthDp = windowWidthDp,
        preferenceEnabled = settings.showTabletThumbnailRail,
    )

    val currentPageChanged = rememberUpdatedState(onPageChanged)
    val viewportState = remember(state.uri, state.info.pageCount) {
        ReaderViewportState(
            pageCount = state.info.pageCount,
            initialPage = state.currentPageIndex,
            onPageChanged = { page -> currentPageChanged.value(page) },
        )
    }
    val scope = rememberCoroutineScope()

    var continuousZoom by remember(state.uri) { mutableStateOf(1f) }
    var menuOpen by remember { mutableStateOf(false) }
    var jumpDialogOpen by remember { mutableStateOf(false) }
    var outlineSheetOpen by remember { mutableStateOf(false) }
    var bookmarksSheetOpen by remember { mutableStateOf(false) }
    var searchSheetOpen by remember { mutableStateOf(false) }
    var selection by remember(session) { mutableStateOf<ReaderSelectionState?>(null) }

    val context = LocalContext.current
    val clipboardManager = remember(context) {
        context.getSystemService(ClipboardManager::class.java)
    }
    val currentSearchHit = search.currentHit
    LaunchedEffect(currentSearchHit?.id) {
        currentSearchHit?.let { hit ->
            viewportState.jumpToPage(hit.pageIndex, animate = true)
        }
    }

    LaunchedEffect(viewportState.currentPage) {
        if (selection?.pageIndex != viewportState.currentPage) {
            selection = null
        }
    }

    LaunchedEffect(selection?.pageIndex, selection?.start, selection?.end) {
        val current = selection ?: return@LaunchedEffect
        delay(90)
        val result = runCatching {
            session.selectText(current.pageIndex, current.start, current.end)
        }.getOrNull()
        val latest = selection
        if (latest != null &&
            latest.pageIndex == current.pageIndex &&
            latest.start == current.start &&
            latest.end == current.end
        ) {
            selection = current.copy(
                text = result?.text.orEmpty(),
                bounds = result?.bounds.orEmpty(),
            )
        }
    }

    val onLinkTarget: (PdfLinkTarget) -> Unit = { target ->
        when (target) {
            is PdfLinkTarget.Internal -> {
                scope.launch { viewportState.jumpToPage(target.pageIndex) }
            }

            is PdfLinkTarget.External -> {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.uri)))
                }
            }
        }
    }
    val isBookmarked = bookmarks.any { it.pageIndex == viewportState.currentPage }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ReaderTopBar(
            title = state.displayName,
            pageIndicator = stringResource(
                R.string.reader_page_indicator,
                viewportState.currentPage + 1,
                state.info.pageCount,
            ),
            isBookmarked = isBookmarked,
            onBack = onBack,
            onToggleBookmark = { onToggleBookmarkAt(viewportState.currentPage) },
            onSearchClick = if (state.capabilities.textSearch) {
                { searchSheetOpen = true }
            } else {
                null
            },
            onMenuClick = { menuOpen = true },
            menuContent = {
                ReaderOverflowMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    isTablet = isTablet,
                    settings = settings,
                    onJumpToPage = {
                        menuOpen = false
                        jumpDialogOpen = true
                    },
                    onShowOutline = {
                        menuOpen = false
                        outlineSheetOpen = true
                    },
                    onShowBookmarks = {
                        menuOpen = false
                        bookmarksSheetOpen = true
                    },
                    onPrint = {
                        menuOpen = false
                        onPrint()
                    },
                    onSetReaderMode = { mode ->
                        menuOpen = false
                        onSetReaderMode(mode)
                    },
                    onSetInvertPages = {
                        menuOpen = false
                        onSetInvertPageColors(!settings.invertPageColors)
                    },
                    onSetKeepScreenOn = {
                        menuOpen = false
                        onSetKeepScreenOn(!settings.keepScreenOn)
                    },
                    onToggleThumbnailRail = {
                        menuOpen = false
                        onSetShowTabletThumbnailRail(!settings.showTabletThumbnailRail)
                    },
                )
            },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .background(ReaderColors.PageArea),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                if (showRail) {
                    PageThumbnailRail(
                        session = session,
                        info = state.info,
                        currentPage = viewportState.currentPage,
                        invertPageColors = settings.invertPageColors,
                        onPageClick = { pageIndex ->
                            scope.launch { viewportState.jumpToPage(pageIndex) }
                        },
                        modifier = Modifier.width(172.dp),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (settings.readerMode) {
                        ReaderMode.CONTINUOUS -> ContinuousPdfViewer(
                            session = session,
                            info = state.info,
                            viewportState = viewportState,
                            zoom = continuousZoom,
                            onZoomChange = { continuousZoom = it },
                            invertPageColors = settings.invertPageColors,
                            searchHits = search.hits,
                            currentSearchHitId = search.currentHit?.id,
                            selection = selection,
                            textSelectionEnabled = state.capabilities.textSelection,
                            linksEnabled = state.capabilities.links,
                            onStartSelection = { pageIndex, point ->
                                val pageSize = state.info.pageSize(pageIndex)
                                val startX = if (pageSize != null) {
                                    (point.x - 40f).coerceAtLeast(0f)
                                } else {
                                    point.x
                                }
                                val endX = if (pageSize != null) {
                                    (point.x + 40f).coerceAtMost(pageSize.widthPoints)
                                } else {
                                    point.x
                                }
                                selection = ReaderSelectionState(
                                    pageIndex = pageIndex,
                                    start = PagePoint(startX, point.y),
                                    end = PagePoint(endX, point.y),
                                )
                            },
                            onMoveSelectionHandle = { handle, point ->
                                selection = selection?.let { current ->
                                    if (handle == SelectionHandle.START) {
                                        current.copy(start = point)
                                    } else {
                                        current.copy(end = point)
                                    }
                                }
                            },
                            onClearSelection = { selection = null },
                            onLinkTarget = onLinkTarget,
                        )

                        ReaderMode.PAGED -> PagedPdfViewer(
                            session = session,
                            info = state.info,
                            viewportState = viewportState,
                            invertPageColors = settings.invertPageColors,
                            searchHits = search.hits,
                            currentSearchHitId = search.currentHit?.id,
                            selection = selection,
                            textSelectionEnabled = state.capabilities.textSelection,
                            linksEnabled = state.capabilities.links,
                            onStartSelection = { pageIndex, point ->
                                val pageSize = state.info.pageSize(pageIndex)
                                val startX = if (pageSize != null) {
                                    (point.x - 40f).coerceAtLeast(0f)
                                } else {
                                    point.x
                                }
                                val endX = if (pageSize != null) {
                                    (point.x + 40f).coerceAtMost(pageSize.widthPoints)
                                } else {
                                    point.x
                                }
                                selection = ReaderSelectionState(
                                    pageIndex = pageIndex,
                                    start = PagePoint(startX, point.y),
                                    end = PagePoint(endX, point.y),
                                )
                            },
                            onMoveSelectionHandle = { handle, point ->
                                selection = selection?.let { current ->
                                    if (handle == SelectionHandle.START) {
                                        current.copy(start = point)
                                    } else {
                                        current.copy(end = point)
                                    }
                                }
                            },
                            onClearSelection = { selection = null },
                            onLinkTarget = onLinkTarget,
                        )
                    }

                    PagePill(
                        page = viewportState.currentPage + 1,
                        total = state.info.pageCount,
                        onClick = { jumpDialogOpen = true },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp),
                    )

                    selection?.let { currentSelection ->
                        SelectionToolbar(
                            hasText = currentSelection.text.isNotBlank(),
                            onCopy = {
                                val text = currentSelection.text
                                if (text.isNotBlank()) {
                                    clipboardManager?.setPrimaryClip(
                                        ClipData.newPlainText("ReadPDF", text),
                                    )
                                    Toast.makeText(
                                        context,
                                        R.string.reader_copied,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    selection = null
                                }
                            },
                            onSelectAll = {
                                val pageSize = state.info.pageSize(currentSelection.pageIndex)
                                if (pageSize != null) {
                                    selection = currentSelection.copy(
                                        start = PagePoint(0f, 0f),
                                        end = PagePoint(
                                            pageSize.widthPoints,
                                            pageSize.heightPoints,
                                        ),
                                    )
                                }
                            },
                            onDone = { selection = null },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }

    if (jumpDialogOpen) {
        PageJumpDialog(
            currentPage = viewportState.currentPage,
            pageCount = state.info.pageCount,
            onDismiss = { jumpDialogOpen = false },
            onGo = { pageIndex ->
                jumpDialogOpen = false
                scope.launch { viewportState.jumpToPage(pageIndex) }
            },
        )
    }

    if (outlineSheetOpen) {
        ContentsSheet(
            outline = outline,
            onDismiss = { outlineSheetOpen = false },
            onJumpToPage = { pageIndex ->
                outlineSheetOpen = false
                scope.launch { viewportState.jumpToPage(pageIndex) }
            },
        )
    }

    if (bookmarksSheetOpen) {
        BookmarksSheet(
            bookmarks = bookmarks,
            onDismiss = { bookmarksSheetOpen = false },
            onJumpToPage = { pageIndex ->
                bookmarksSheetOpen = false
                scope.launch { viewportState.jumpToPage(pageIndex) }
            },
            onRemoveBookmark = { pageIndex -> onToggleBookmarkAt(pageIndex) },
        )
    }

    if (searchSheetOpen) {
        ReaderSearchSheet(
            search = search,
            onQueryChange = onSearchQueryChange,
            onNext = onNextSearchHit,
            onPrevious = onPreviousSearchHit,
            onSelectHit = onSelectSearchHit,
            onDismiss = {
                searchSheetOpen = false
                onClearSearch()
            },
        )
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    pageIndicator: String,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSearchClick: (() -> Unit)?,
    onMenuClick: () -> Unit,
    menuContent: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.reader_back),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pageIndicator,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onSearchClick != null) {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = stringResource(R.string.reader_search),
                    )
                }
            }
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    painter = painterResource(
                        if (isBookmarked) {
                            R.drawable.ic_bookmark_filled
                        } else {
                            R.drawable.ic_bookmark_outline
                        },
                    ),
                    contentDescription = stringResource(
                        if (isBookmarked) {
                            R.string.reader_bookmark_remove
                        } else {
                            R.string.reader_bookmark_add
                        },
                    ),
                )
            }
            Box {
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.reader_menu),
                    )
                }
                menuContent()
            }
        }
    }
}

@Composable
private fun ReaderOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isTablet: Boolean,
    settings: ReaderSettings,
    onJumpToPage: () -> Unit,
    onShowOutline: () -> Unit,
    onShowBookmarks: () -> Unit,
    onPrint: () -> Unit,
    onSetReaderMode: (ReaderMode) -> Unit,
    onSetInvertPages: () -> Unit,
    onSetKeepScreenOn: () -> Unit,
    onToggleThumbnailRail: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_jump_to_page)) },
            onClick = onJumpToPage,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_contents)) },
            onClick = onShowOutline,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_bookmarks)) },
            onClick = onShowBookmarks,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_print)) },
            onClick = onPrint,
        )
        if (isTablet) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reader_thumbnails)) },
                trailingIcon = {
                    if (settings.showTabletThumbnailRail) {
                        CheckMark()
                    }
                },
                onClick = onToggleThumbnailRail,
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_mode_continuous)) },
            trailingIcon = {
                if (settings.readerMode == ReaderMode.CONTINUOUS) CheckMark()
            },
            onClick = { onSetReaderMode(ReaderMode.CONTINUOUS) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_mode_paged)) },
            trailingIcon = {
                if (settings.readerMode == ReaderMode.PAGED) CheckMark()
            },
            onClick = { onSetReaderMode(ReaderMode.PAGED) },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_invert_pages)) },
            trailingIcon = { if (settings.invertPageColors) CheckMark() },
            onClick = onSetInvertPages,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.reader_keep_awake)) },
            trailingIcon = { if (settings.keepScreenOn) CheckMark() },
            onClick = onSetKeepScreenOn,
        )
    }
}

@Composable
private fun CheckMark() {
    Icon(Icons.Default.Check, contentDescription = null)
}

@Composable
private fun PagePill(
    page: Int,
    total: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.reader_jump_to_page)
    Surface(
        modifier = modifier
            .testTag("reader_page_indicator")
            .clip(CircleShape)
            .clickable(onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        tonalElevation = 6.dp,
    ) {
        Text(
            text = stringResource(R.string.reader_page_indicator, page, total),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PageJumpDialog(
    currentPage: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onGo: (Int) -> Unit,
) {
    var pageText by remember { mutableStateOf((currentPage + 1).toString()) }
    val pageNumber = pageText.toIntOrNull()
    val valid = pageNumber != null && pageNumber in 1..pageCount
    val submit = {
        if (valid) {
            onGo(pageNumber!! - 1)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_jump_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.reader_jump_range, pageCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pageText,
                    onValueChange = { value ->
                        if (value.length <= 6 && value.all(Char::isDigit)) {
                            pageText = value
                        }
                    },
                    singleLine = true,
                    isError = pageText.isNotEmpty() && !valid,
                    supportingText = {
                        if (pageText.isNotEmpty() && !valid) {
                            Text(stringResource(R.string.reader_jump_invalid))
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_jump_field"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                enabled = valid,
                modifier = Modifier.testTag("reader_jump_go"),
            ) {
                Text(stringResource(R.string.reader_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reader_cancel))
            }
        },
    )
}

@Composable
private fun ReaderLoadingScreen(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ReaderBackButton(
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.reader_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReaderPasswordScreen(
    passwordRejected: Boolean,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (password.isNotEmpty()) onSubmit(password)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ReaderBackButton(
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 440.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(76.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pdf_document),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.reader_password_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.reader_password_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                label = { Text(stringResource(R.string.reader_password_hint)) },
                isError = passwordRejected,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_password_field"),
            )
            if (passwordRejected) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.reader_password_incorrect),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.reader_cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = submit,
                    enabled = password.isNotEmpty(),
                    modifier = Modifier.testTag("reader_password_open"),
                ) {
                    Text(stringResource(R.string.reader_password_unlock))
                }
            }
        }
    }
}

@Composable
private fun ReaderErrorScreen(
    failure: ReaderFailure,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val message = when (failure) {
        ReaderFailure.NOT_FOUND -> stringResource(R.string.reader_error_not_found)
        ReaderFailure.PERMISSION_DENIED -> stringResource(R.string.reader_error_permission)
        ReaderFailure.CORRUPT -> stringResource(R.string.reader_error_corrupt)
        ReaderFailure.UNSUPPORTED -> stringResource(R.string.reader_error_unsupported)
        ReaderFailure.PASSWORD_NOT_SUPPORTED ->
            stringResource(R.string.reader_error_password_not_supported)
        ReaderFailure.UNKNOWN -> stringResource(R.string.reader_error_unknown)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ReaderBackButton(
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 440.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_pdf_document),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.reader_error_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("reader_retry"),
            ) {
                Text(stringResource(R.string.reader_retry))
            }
        }
    }
}

@Composable
private fun ReaderBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onBack,
        modifier = modifier
            .statusBarsPadding()
            .padding(4.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.reader_back),
        )
    }
}


private data class FlatOutlineEntry(
    val entry: OutlineEntry,
    val depth: Int,
)

private fun flattenOutline(entries: List<OutlineEntry>): List<FlatOutlineEntry> {
    val flattened = ArrayList<FlatOutlineEntry>()
    fun visit(nodes: List<OutlineEntry>, depth: Int) {
        for (entry in nodes) {
            if (flattened.size >= 2000) return
            flattened += FlatOutlineEntry(entry, depth)
            visit(entry.children, depth + 1)
        }
    }
    visit(entries, 0)
    return flattened
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContentsSheet(
    outline: ReaderOutlineState,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.reader_contents),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            when (outline) {
                ReaderOutlineState.Idle,
                ReaderOutlineState.Loading,
                -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                ReaderOutlineState.Unavailable -> SheetMessage(
                    text = stringResource(R.string.reader_outline_unavailable),
                )

                is ReaderOutlineState.Available -> {
                    if (outline.entries.isEmpty()) {
                        SheetMessage(text = stringResource(R.string.reader_outline_empty))
                    } else {
                        val rows = remember(outline.entries) { flattenOutline(outline.entries) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp)
                                .testTag("reader_outline_list"),
                        ) {
                            items(rows.size) { index ->
                                val row = rows[index]
                                OutlineRow(
                                    row = row,
                                    onClick = {
                                        row.entry.pageIndex?.let(onJumpToPage)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OutlineRow(
    row: FlatOutlineEntry,
    onClick: () -> Unit,
) {
    val enabled = row.entry.pageIndex != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClickLabel = row.entry.title, onClick = onClick)
            .padding(
                start = 24.dp + (row.depth * 16).dp,
                end = 24.dp,
                top = 12.dp,
                bottom = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = row.entry.title.ifBlank { stringResource(R.string.reader_untitled) },
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        row.entry.pageIndex?.let { pageIndex ->
            Spacer(Modifier.width(12.dp))
            Text(
                text = (pageIndex + 1).toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarksSheet(
    bookmarks: List<PageBookmark>,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onRemoveBookmark: (Int) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.reader_bookmarks),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            if (bookmarks.isEmpty()) {
                SheetMessage(text = stringResource(R.string.reader_bookmarks_empty))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .testTag("reader_bookmarks_list"),
                ) {
                    items(bookmarks, key = { it.pageIndex }) { bookmark ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpToPage(bookmark.pageIndex) }
                                .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.reader_bookmark_page,
                                    bookmark.pageIndex + 1,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveBookmark(bookmark.pageIndex) },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(
                                        R.string.reader_remove_bookmark,
                                        bookmark.pageIndex + 1,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SheetMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSearchSheet(
    search: ReaderSearchState,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectHit: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.reader_search),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = search.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.reader_search_hint)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (search.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.reader_clear_search),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { keyboard?.hide() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("reader_search_field"),
            )
            Spacer(Modifier.height(10.dp))

            if (search.query.isBlank()) {
                SheetMessage(text = stringResource(R.string.reader_search_prompt))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        when {
                            search.isSearching -> Text(
                                text = stringResource(
                                    R.string.reader_search_progress,
                                    search.searchedPageCount,
                                    search.totalPageCount,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            search.hits.isNotEmpty() -> Text(
                                text = pluralStringResource(
                                    R.plurals.reader_search_matches,
                                    search.hits.size,
                                    search.hits.size,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            else -> Text(
                                text = stringResource(R.string.reader_search_no_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (search.hits.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.reader_search_position,
                                    search.currentHitIndex + 1,
                                    search.hits.size,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = onPrevious,
                        enabled = search.hits.isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.reader_previous))
                    }
                    TextButton(
                        onClick = onNext,
                        enabled = search.hits.isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.reader_next))
                    }
                }

                if (search.isSearching) {
                    LinearProgressIndicator(
                        progress = {
                            if (search.totalPageCount == 0) {
                                0f
                            } else {
                                search.searchedPageCount.toFloat() / search.totalPageCount
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    )
                }

                if (search.hits.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .testTag("reader_search_results"),
                    ) {
                        items(search.hits.size) { index ->
                            val hit = search.hits[index]
                            val selected = index == search.currentHitIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            androidx.compose.ui.graphics.Color.Transparent
                                        },
                                    )
                                    .clickable { onSelectHit(index) }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.reader_search_result_page,
                                        hit.pageIndex + 1,
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = (hit.occurrenceOnPage + 1).toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}


@Composable
private fun SelectionToolbar(
    hasText: Boolean,
    onCopy: () -> Unit,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("reader_selection_toolbar"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onCopy,
                enabled = hasText,
                modifier = Modifier.testTag("reader_selection_copy"),
            ) {
                Text(stringResource(R.string.reader_copy))
            }
            TextButton(
                onClick = onSelectAll,
                modifier = Modifier.testTag("reader_selection_all"),
            ) {
                Text(stringResource(R.string.reader_select_all))
            }
            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("reader_selection_done"),
            ) {
                Text(stringResource(R.string.reader_done))
            }
        }
    }
}
