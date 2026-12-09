package com.tkleisas.readpdf.core.data.storage

import kotlinx.coroutines.flow.Flow

/**
 * Minimal persistence seam. Feature logic and codecs are tested against this
 * interface; DataStore is only one implementation detail behind it.
 */
interface RawStringStorage {
    val value: Flow<String?>

    suspend fun write(value: String?)
}
