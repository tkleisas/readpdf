package com.tkleisas.readpdf.feature.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tkleisas.readpdf.core.data.model.RecentDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateOpensThePicker() {
        var openPdf = false
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false),
                    onOpenPdf = { openPdf = true },
                    onOpenDocument = {},
                    onRemoveDocument = {},
                )
            }
        }

        composeRule.onNodeWithTag("library_open_pdf_empty").assertIsDisplayed().performClick()

        assertTrue(openPdf)
    }

    @Test
    fun recentDocumentOpensWhenClicked() {
        val document = document()
        var opened: RecentDocument? = null
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false, documents = listOf(document)),
                    onOpenPdf = {},
                    onOpenDocument = { opened = it },
                    onRemoveDocument = {},
                )
            }
        }

        composeRule.onNodeWithTag("library_document_${document.uri}").performClick()

        assertEquals(document, opened)
    }

    @Test
    fun recentDocumentCanBeRemovedFromItsMenu() {
        val document = document()
        var removed: RecentDocument? = null
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false, documents = listOf(document)),
                    onOpenPdf = {},
                    onOpenDocument = {},
                    onRemoveDocument = { removed = it },
                )
            }
        }

        composeRule.onNodeWithTag("library_document_menu_${document.uri}").performClick()
        composeRule.onNodeWithTag("library_remove_${document.uri}").performClick()

        assertEquals(document, removed)
    }

    @Test
    fun aboutButtonInvokesCallback() {
        var about = false
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false),
                    onOpenPdf = {},
                    onOpenDocument = {},
                    onRemoveDocument = {},
                    onShowAbout = { about = true },
                )
            }
        }

        composeRule.onNodeWithTag("library_about").performClick()

        assertTrue(about)
    }

    private fun document() = RecentDocument(
        uri = "content://library-test",
        displayName = "Book.pdf",
        pageCount = 10,
        lastPageIndex = 3,
        lastOpenedAtEpochMillis = System.currentTimeMillis(),
    )
}
