package com.tkleisas.readpdf.core.data.settings

import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.data.storage.RawStringStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ReaderSettingsRepository {
    val settings: Flow<ReaderSettings>

    suspend fun setReaderMode(mode: ReaderMode)

    suspend fun setKeepScreenOn(enabled: Boolean)

    suspend fun setInvertPageColors(enabled: Boolean)

    suspend fun setShowTabletThumbnailRail(enabled: Boolean)
}

class DataStoreReaderSettingsRepository(
    private val storage: RawStringStorage,
    private val codec: ReaderSettingsCodec = ReaderSettingsCodec(),
) : ReaderSettingsRepository {

    private val mutex = Mutex()

    override val settings: Flow<ReaderSettings> = storage.value
        .map(codec::decode)
        .distinctUntilChanged()

    override suspend fun setReaderMode(mode: ReaderMode) {
        update { it.copy(readerMode = mode) }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        update { it.copy(keepScreenOn = enabled) }
    }

    override suspend fun setInvertPageColors(enabled: Boolean) {
        update { it.copy(invertPageColors = enabled) }
    }

    override suspend fun setShowTabletThumbnailRail(enabled: Boolean) {
        update { it.copy(showTabletThumbnailRail = enabled) }
    }

    private suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        mutex.withLock {
            val current = codec.decode(storage.value.first())
            val updated = transform(current)
            if (updated != current) {
                storage.write(codec.encode(updated))
            }
        }
    }
}
