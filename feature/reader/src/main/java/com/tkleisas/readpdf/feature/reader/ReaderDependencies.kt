package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.data.bookmarks.BookmarksRepository
import com.tkleisas.readpdf.core.data.document.DocumentMetadataReader
import com.tkleisas.readpdf.core.data.recents.RecentDocumentsRepository
import com.tkleisas.readpdf.core.data.settings.ReaderSettingsRepository
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory

data class ReaderDependencies(
    val sessionFactory: PdfSessionFactory,
    val recentDocuments: RecentDocumentsRepository,
    val bookmarks: BookmarksRepository,
    val settings: ReaderSettingsRepository,
    val metadataReader: DocumentMetadataReader,
)
