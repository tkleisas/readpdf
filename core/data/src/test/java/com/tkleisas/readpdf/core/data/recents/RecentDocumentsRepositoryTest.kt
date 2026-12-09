package com.tkleisas.readpdf.core.data.recents

import com.tkleisas.readpdf.core.data.clock.AppClock
import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.testing.FakeRawStringStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentDocumentsRepositoryTest {

    private var now = 1_000L
    private val storage = FakeRawStringStorage()
    private val repository = PersistentRecentDocumentsRepository(
        storage = storage,
        clock = AppClock { now },
        maxDocuments = 3,
    )

    @Test
    fun `starts with an empty list`() = runTest {
        assertEquals(emptyList<RecentDocument>(), repository.documents.first())
    }

    @Test
    fun `recordOpened inserts newest first`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 10)
        now = 2_000L
        repository.recordOpened("content://two", "Two.pdf", pageCount = 5)

        val documents = repository.documents.first()

        assertEquals(listOf("content://two", "content://one"), documents.map { it.uri })
        assertEquals(2_000L, documents[0].lastOpenedAtEpochMillis)
        assertEquals(1_000L, documents[1].lastOpenedAtEpochMillis)
    }

    @Test
    fun `reopening a document dedupes it moves it to the front and keeps progress`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 10)
        repository.updateLastPage("content://one", 7)
        now = 2_000L
        repository.recordOpened("content://one", "Renamed.pdf", pageCount = 12)

        val documents = repository.documents.first()

        assertEquals(1, documents.size)
        assertEquals("Renamed.pdf", documents[0].displayName)
        assertEquals(12, documents[0].pageCount)
        assertEquals(7, documents[0].lastPageIndex)
        assertEquals(2_000L, documents[0].lastOpenedAtEpochMillis)
    }

    @Test
    fun `reopening with fewer pages clamps the saved position`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 10)
        repository.updateLastPage("content://one", 9)

        repository.recordOpened("content://one", "One.pdf", pageCount = 3)

        assertEquals(2, repository.documents.first().single().lastPageIndex)
    }

    @Test
    fun `updateLastPage clamps to the last page and ignores unknown documents`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 4)

        repository.updateLastPage("content://one", 99)
        assertEquals(3, repository.documents.first().single().lastPageIndex)

        repository.updateLastPage("content://missing", 1)
        assertEquals(3, repository.documents.first().single().lastPageIndex)

        repository.updateLastPage("content://one", -5)
        assertEquals(0, repository.documents.first().single().lastPageIndex)
    }

    @Test
    fun `the recent list is capped and evicts the oldest entry`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 1)
        repository.recordOpened("content://two", "Two.pdf", pageCount = 1)
        repository.recordOpened("content://three", "Three.pdf", pageCount = 1)
        repository.recordOpened("content://four", "Four.pdf", pageCount = 1)

        assertEquals(
            listOf("content://four", "content://three", "content://two"),
            repository.documents.first().map { it.uri },
        )
    }

    @Test
    fun `remove and clear update the persisted list`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 1)
        repository.recordOpened("content://two", "Two.pdf", pageCount = 1)

        repository.remove("content://one")
        assertEquals(listOf("content://two"), repository.documents.first().map { it.uri })

        repository.clear()
        assertTrue(repository.documents.first().isEmpty())
    }

    @Test
    fun `corrupt persisted data is treated as empty and later writes recover`() = runTest {
        val corrupt = FakeRawStringStorage("{ definitely not json")
        val repo = PersistentRecentDocumentsRepository(corrupt, AppClock { now })

        assertTrue(repo.documents.first().isEmpty())

        repo.recordOpened("content://one", "One.pdf", pageCount = 1)
        assertEquals(1, repo.documents.first().size)
    }

    @Test
    fun `state survives a new repository instance over the same storage`() = runTest {
        repository.recordOpened("content://one", "One.pdf", pageCount = 10)
        repository.updateLastPage("content://one", 3)

        val recreated = PersistentRecentDocumentsRepository(storage, AppClock { now })

        assertEquals(3, recreated.documents.first().single().lastPageIndex)
    }

    @Test
    fun `blank uri and display name are rejected`() = runTest {
        val failures = runCatching {
            repository.recordOpened("", "One.pdf", pageCount = 1)
        }.isFailure
        assertTrue(failures)

        val nameFailure = runCatching {
            repository.recordOpened("content://one", "  ", pageCount = 1)
        }.isFailure
        assertTrue(nameFailure)
    }
}
