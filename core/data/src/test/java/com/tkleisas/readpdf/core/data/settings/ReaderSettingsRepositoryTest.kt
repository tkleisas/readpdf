package com.tkleisas.readpdf.core.data.settings

import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.data.testing.FakeRawStringStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsRepositoryTest {

    private val storage = FakeRawStringStorage()
    private val repository = DataStoreReaderSettingsRepository(storage)

    @Test
    fun `defaults are continuous reading with a visible tablet rail`() = runTest {
        assertEquals(ReaderSettings(), repository.settings.first())
        assertEquals(ReaderMode.CONTINUOUS, repository.settings.first().readerMode)
        assertFalse(repository.settings.first().keepScreenOn)
        assertFalse(repository.settings.first().invertPageColors)
        assertTrue(repository.settings.first().showTabletThumbnailRail)
    }

    @Test
    fun `each setting can be updated and is persisted`() = runTest {
        repository.setReaderMode(ReaderMode.PAGED)
        repository.setKeepScreenOn(true)
        repository.setInvertPageColors(true)
        repository.setShowTabletThumbnailRail(false)

        val settings = repository.settings.first()
        assertEquals(ReaderMode.PAGED, settings.readerMode)
        assertTrue(settings.keepScreenOn)
        assertTrue(settings.invertPageColors)
        assertFalse(settings.showTabletThumbnailRail)

        val recreated = DataStoreReaderSettingsRepository(storage)
        assertEquals(settings, recreated.settings.first())
    }

    @Test
    fun `corrupt settings fall back to defaults`() = runTest {
        val repo = DataStoreReaderSettingsRepository(FakeRawStringStorage("{"))
        assertEquals(ReaderSettings(), repo.settings.first())
    }
}
