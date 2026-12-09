package com.tkleisas.readpdf.core.data.bookmarks

import com.tkleisas.readpdf.core.data.clock.AppClock
import com.tkleisas.readpdf.core.data.testing.FakeRawStringStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarksRepositoryTest {

    private var now = 1_000L
    private val storage = FakeRawStringStorage()
    private val repository = PersistentBookmarksRepository(
        storage = storage,
        clock = AppClock { now },
    )

    @Test
    fun `toggle adds a bookmark and toggling again removes it`() = runTest {
        repository.toggle("content://one", pageIndex = 3)
        assertEquals(listOf(3), repository.bookmarks("content://one").first().map { it.pageIndex })

        repository.toggle("content://one", pageIndex = 3)
        assertTrue(repository.bookmarks("content://one").first().isEmpty())
    }

    @Test
    fun `bookmarks are sorted by page and isolated per document`() = runTest {
        repository.toggle("content://one", 7)
        repository.toggle("content://one", 2)
        repository.toggle("content://two", 4)

        assertEquals(listOf(2, 7), repository.bookmarks("content://one").first().map { it.pageIndex })
        assertEquals(listOf(4), repository.bookmarks("content://two").first().map { it.pageIndex })
    }

    @Test
    fun `created timestamp is supplied by the clock`() = runTest {
        now = 42_000L
        repository.toggle("content://one", 1)

        assertEquals(42_000L, repository.bookmarks("content://one").first().single().createdAtEpochMillis)
    }

    @Test
    fun `removing one page and all pages works`() = runTest {
        repository.toggle("content://one", 1)
        repository.toggle("content://one", 2)

        repository.remove("content://one", 1)
        assertEquals(listOf(2), repository.bookmarks("content://one").first().map { it.pageIndex })

        repository.removeAllForDocument("content://one")
        assertTrue(repository.bookmarks("content://one").first().isEmpty())
    }

    @Test
    fun `negative page indexes are rejected`() = runTest {
        assertTrue(runCatching { repository.toggle("content://one", -1) }.isFailure)
    }

    @Test
    fun `corrupt data is treated as empty`() = runTest {
        val repo = PersistentBookmarksRepository(FakeRawStringStorage("not json"), AppClock { now })
        assertTrue(repo.bookmarks("content://one").first().isEmpty())
    }

    @Test
    fun `bookmarks survive repository recreation`() = runTest {
        repository.toggle("content://one", 5)

        val recreated = PersistentBookmarksRepository(storage, AppClock { now })

        assertEquals(listOf(5), recreated.bookmarks("content://one").first().map { it.pageIndex })
    }
}
