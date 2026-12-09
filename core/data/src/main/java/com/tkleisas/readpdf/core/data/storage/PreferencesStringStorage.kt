package com.tkleisas.readpdf.core.data.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class PreferencesStringStorage(
    private val dataStore: DataStore<Preferences>,
    key: String,
) : RawStringStorage {

    private val preferenceKey = stringPreferencesKey(key)

    override val value: Flow<String?> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { preferences -> preferences[preferenceKey] }

    override suspend fun write(value: String?) {
        dataStore.edit { preferences ->
            if (value == null) {
                preferences.remove(preferenceKey)
            } else {
                preferences[preferenceKey] = value
            }
        }
    }
}
