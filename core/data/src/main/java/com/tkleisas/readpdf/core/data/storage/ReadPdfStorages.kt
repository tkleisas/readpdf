package com.tkleisas.readpdf.core.data.storage

import android.content.Context

/**
 * All small persisted stores exposed as raw-string seams. Keeping DataStore out
 * of consumers lets the persistence engine change without touching the app graph.
 */
class ReadPdfStorages internal constructor(
    val recentDocuments: RawStringStorage,
    val bookmarks: RawStringStorage,
    val readerSettings: RawStringStorage,
)

fun createReadPdfStorages(context: Context): ReadPdfStorages {
    val dataStore = context.applicationContext.readPdfDataStore
    return ReadPdfStorages(
        recentDocuments = PreferencesStringStorage(dataStore, key = "recents"),
        bookmarks = PreferencesStringStorage(dataStore, key = "bookmarks"),
        readerSettings = PreferencesStringStorage(dataStore, key = "reader_settings"),
    )
}
