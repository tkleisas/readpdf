package com.tkleisas.readpdf.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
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
import androidx.activity.compose.BackHandler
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
import androidx.core.net.toUri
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
    onShowAbout: () -> Unit = {},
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
                    onShowAbout = onShowAbout,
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
    onShowAbout: () -> Unit,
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
    BackHandler(enabled = searchSheetOpen) {
        searchSheetOpen = false
        onClearSearch()
    }

    val currentSearchHit = search.currentHit
    LaunchedEffect(currentSearchHit?.id) {
        currentSearchHit?.let { hit ->
            val pageSize = state.info.pageSize(hit.pageIndex)
            val fraction = if (pageSize != null && pageSize.heightPoints > 0f) {
                val top = hit.bounds.firstOrNull()?.top ?: 0f
                (top / pageSize.heightPoints - 0.08f).coerceIn(0f, 1f)
            } else {
                0f
            }
            viewportState.jumpToPage(
                pageIndex = hit.pageIndex,
                verticalFraction = fraction,
                animate = true,
            )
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
                    context.startActivity(Intent(Intent.ACTION_VIEW, target.uri.toUri()))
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
                {
                    selection = null
                    searchSheetOpen = true
                }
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
                    onShowAbout = {
                        menuOpen = false
                        onShowAbout()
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

                    if (searchSheetOpen) {
                        ReaderSearchPanel(
                            search = search,
                            onQueryChange = onSearchQueryChange,
                            onNext = onNextSearchHit,
                            onPrevious = onPreviousSearchHit,
                            onSelectHit = onSelectSearchHit,
                            onDismiss = {
                                searchSheetOpen = false
                                onClearSearch()
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .widthIn(max = 760.dp),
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

}

