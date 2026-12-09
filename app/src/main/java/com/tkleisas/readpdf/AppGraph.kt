package com.tkleisas.readpdf

import android.content.Context
import com.tkleisas.readpdf.core.data.bookmarks.PersistentBookmarksRepository
import com.tkleisas.readpdf.core.data.document.ContentResolverDocumentMetadataReader
import com.tkleisas.readpdf.core.data.document.ContentResolverDocumentPermissionManager
import com.tkleisas.readpdf.core.data.recents.PersistentRecentDocumentsRepository
import com.tkleisas.readpdf.core.data.settings.DataStoreReaderSettingsRepository
import com.tkleisas.readpdf.core.data.storage.createReadPdfStorages
import com.tkleisas.readpdf.core.pdf.outline.ContentResolverPdfOutlineReader
import com.tkleisas.readpdf.core.pdf.platform.PlatformPdfSessionFactory
import com.tkleisas.readpdf.core.pdf.printing.PdfPrinter
import com.tkleisas.readpdf.feature.library.LibraryDependencies
import com.tkleisas.readpdf.feature.reader.ReaderDependencies

class AppGraph(context: Context) {

    private val appContext = context.applicationContext
    private val storages = createReadPdfStorages(appContext)

    val recentDocuments = PersistentRecentDocumentsRepository(
        storage = storages.recentDocuments,
    )
    val bookmarks = PersistentBookmarksRepository(
        storage = storages.bookmarks,
    )
    val settings = DataStoreReaderSettingsRepository(
        storage = storages.readerSettings,
    )
    val sessionFactory = PlatformPdfSessionFactory(appContext)
    val metadataReader = ContentResolverDocumentMetadataReader(appContext)
    val outlineReader = ContentResolverPdfOutlineReader(appContext)
    val pdfPrinter = PdfPrinter(appContext, sessionFactory)
    val permissions = ContentResolverDocumentPermissionManager(appContext)

    val readerDependencies = ReaderDependencies(
        sessionFactory = sessionFactory,
        recentDocuments = recentDocuments,
        bookmarks = bookmarks,
        settings = settings,
        metadataReader = metadataReader,
        outlineReader = outlineReader,
    )

    val libraryDependencies = LibraryDependencies(
        recentDocuments = recentDocuments,
        bookmarks = bookmarks,
        permissions = permissions,
    )
}
