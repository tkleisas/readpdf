package com.tkleisas.readpdf.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tkleisas.readpdf.core.pdf.printing.PdfPrinter

@Composable
fun ReaderRoute(
    uri: String,
    dependencies: ReaderDependencies,
    printer: PdfPrinter,
    onBack: () -> Unit,
    onShowAbout: () -> Unit,
) {
    val viewModel: ReaderViewModel = viewModel(
        factory = ReaderViewModel.factory(dependencies),
    )
    LaunchedEffect(uri) {
        viewModel.open(uri)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val outline by viewModel.outline.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()

    val closeReader = {
        viewModel.closeDocument()
        onBack()
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val onPrint = {
        val request = viewModel.printRequest()
        if (request != null && activity != null) {
            printer.print(activity, request)
        }
    }

    BackHandler(onBack = closeReader)

    ReaderScreen(
        state = state,
        settings = settings,
        bookmarks = bookmarks,
        outline = outline,
        search = search,
        session = viewModel.currentSession,
        onBack = closeReader,
        onRetry = viewModel::retry,
        onSubmitPassword = viewModel::submitPassword,
        onPageChanged = viewModel::onPageChanged,
        onToggleBookmarkAt = viewModel::toggleBookmarkAt,
        onSetReaderMode = viewModel::setReaderMode,
        onSetInvertPageColors = viewModel::setInvertPageColors,
        onSetKeepScreenOn = viewModel::setKeepScreenOn,
        onSetShowTabletThumbnailRail = viewModel::setShowTabletThumbnailRail,
        onPrint = onPrint,
        onSearchQueryChange = viewModel::setSearchQuery,
        onNextSearchHit = viewModel::nextSearchHit,
        onPreviousSearchHit = viewModel::previousSearchHit,
        onSelectSearchHit = viewModel::selectSearchHit,
        onClearSearch = viewModel::clearSearch,
        onShowAbout = onShowAbout,
    )
}
