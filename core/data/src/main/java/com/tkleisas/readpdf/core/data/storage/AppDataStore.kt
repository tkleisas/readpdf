package com.tkleisas.readpdf.core.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * One preferences file for all small, non-relational app data. A single
 * DataStore avoids the file/instance conflicts that multiple stores create.
 */
internal val Context.readPdfDataStore: DataStore<Preferences> by preferencesDataStore(name = "readpdf")
