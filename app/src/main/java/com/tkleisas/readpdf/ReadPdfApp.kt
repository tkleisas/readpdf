package com.tkleisas.readpdf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tkleisas.readpdf.feature.library.LibraryScreen
import com.tkleisas.readpdf.feature.library.LibraryViewModel
import com.tkleisas.readpdf.feature.reader.ReaderRoute

@Composable
fun ReadPdfApp(
    graph: AppGraph,
    mainViewModel: MainViewModel,
) {
    val documentUri by mainViewModel.documentUri.collectAsStateWithLifecycle()
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = LibraryViewModel.factory(graph.libraryDependencies),
    )
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            graph.permissions.takePersistableReadPermission(uri.toString())
            mainViewModel.openDocument(uri.toString())
        }
    }

    var showAbout by rememberSaveable { mutableStateOf(false) }

    val currentUri = documentUri
    if (currentUri == null) {
        LibraryScreen(
            state = libraryState,
            onOpenPdf = { openDocumentLauncher.launch(arrayOf("application/pdf")) },
            onOpenDocument = { document -> mainViewModel.openDocument(document.uri) },
            onRemoveDocument = libraryViewModel::remove,
            onShowAbout = { showAbout = true },
        )
    } else {
        ReaderRoute(
            uri = currentUri,
            dependencies = graph.readerDependencies,
            printer = graph.pdfPrinter,
            onBack = mainViewModel::closeDocument,
            onShowAbout = { showAbout = true },
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}
