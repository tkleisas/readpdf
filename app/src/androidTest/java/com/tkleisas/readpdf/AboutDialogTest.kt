package com.tkleisas.readpdf

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsVersionAndCloses() {
        var closed = false
        composeRule.setContent {
            MaterialTheme {
                AboutDialog(onDismiss = { closed = true })
            }
        }

        composeRule.onNodeWithTag("about_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("about_version")
            .assertTextContains(BuildConfig.VERSION_NAME, substring = true)
        composeRule.onNodeWithTag("about_close").performClick()

        assertTrue(closed)
    }
}
