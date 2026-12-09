package com.tkleisas.readpdf.feature.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderStateScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun passwordScreenSubmitsTheEnteredPassword() {
        var submitted: String? = null
        composeRule.setContent {
            MaterialTheme {
                ReaderScreen(
                    state = ReaderUiState.PasswordRequired(passwordRejected = false),
                    settings = ReaderSettings(),
                    bookmarks = emptyList(),
                    outline = ReaderOutlineState.Idle,
                    search = ReaderSearchState(),
                    session = null,
                    onBack = {},
                    onRetry = {},
                    onSubmitPassword = { submitted = it },
                    onPageChanged = {},
                    onToggleBookmarkAt = {},
                    onSetReaderMode = {},
                    onSetInvertPageColors = {},
                    onSetKeepScreenOn = {},
                    onSetShowTabletThumbnailRail = {},
                    onPrint = {},
                    onSearchQueryChange = {},
                    onNextSearchHit = {},
                    onPreviousSearchHit = {},
                    onSelectSearchHit = {},
                    onClearSearch = {},
                )
            }
        }

        composeRule.onNodeWithTag("reader_password_field").performTextInput("secret")
        composeRule.onNodeWithTag("reader_password_open").performClick()

        assertEquals("secret", submitted)
    }

    @Test
    fun errorScreenRetries() {
        var retried = false
        composeRule.setContent {
            MaterialTheme {
                ReaderScreen(
                    state = ReaderUiState.Error(ReaderFailure.CORRUPT),
                    settings = ReaderSettings(),
                    bookmarks = emptyList(),
                    outline = ReaderOutlineState.Idle,
                    search = ReaderSearchState(),
                    session = null,
                    onBack = {},
                    onRetry = { retried = true },
                    onSubmitPassword = {},
                    onPageChanged = {},
                    onToggleBookmarkAt = {},
                    onSetReaderMode = {},
                    onSetInvertPageColors = {},
                    onSetKeepScreenOn = {},
                    onSetShowTabletThumbnailRail = {},
                    onPrint = {},
                    onSearchQueryChange = {},
                    onNextSearchHit = {},
                    onPreviousSearchHit = {},
                    onSelectSearchHit = {},
                    onClearSearch = {},
                )
            }
        }

        composeRule.onNodeWithTag("reader_retry").assertIsDisplayed().performClick()

        assertTrue(retried)
    }

    @Test
    fun passwordScreenCanBeCancelled() {
        var backed = false
        composeRule.setContent {
            MaterialTheme {
                ReaderScreen(
                    state = ReaderUiState.PasswordRequired(passwordRejected = true),
                    settings = ReaderSettings(readerMode = ReaderMode.PAGED),
                    bookmarks = emptyList(),
                    outline = ReaderOutlineState.Unavailable,
                    search = ReaderSearchState(query = "needle"),
                    session = null,
                    onBack = { backed = true },
                    onRetry = {},
                    onSubmitPassword = {},
                    onPageChanged = {},
                    onToggleBookmarkAt = {},
                    onSetReaderMode = {},
                    onSetInvertPageColors = {},
                    onSetKeepScreenOn = {},
                    onSetShowTabletThumbnailRail = {},
                    onPrint = {},
                    onSearchQueryChange = {},
                    onNextSearchHit = {},
                    onPreviousSearchHit = {},
                    onSelectSearchHit = {},
                    onClearSearch = {},
                )
            }
        }

        composeRule.onNodeWithTag("reader_password_cancel").assertIsDisplayed().performClick()

        assertTrue(backed)
    }
}
