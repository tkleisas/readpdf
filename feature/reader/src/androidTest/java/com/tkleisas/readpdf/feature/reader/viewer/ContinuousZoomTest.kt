package com.tkleisas.readpdf.feature.reader.viewer

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContinuousZoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pinchAnchorsHorizontallyAndAllowsPanning() {
        val session = FakeSession()
        var zoom by mutableFloatStateOf(1f)

        composeRule.setContent {
            val viewportState = remember {
                ReaderViewportState(pageCount = 1, initialPage = 0) {}
            }
            Box(Modifier.fillMaxSize()) {
                ContinuousPdfViewer(
                    session = session,
                    info = session.info,
                    viewportState = viewportState,
                    zoom = zoom,
                    onZoomChange = { zoom = it },
                    invertPageColors = false,
                )
            }
        }

        composeRule.onNodeWithTag("reader_continuous_horizontal_scroll")
            .performTouchInput {
                pinch(
                    start0 = center + Offset(-80f, 0f),
                    end0 = center + Offset(-380f, 0f),
                    start1 = center + Offset(80f, 0f),
                    end1 = center + Offset(380f, 0f),
                )
            }
        composeRule.waitForIdle()

        assertTrue("pinch should zoom in, was $zoom", zoom > 1.01f)

        val beforePan = scrollValue()
        composeRule.onNodeWithTag("reader_continuous_horizontal_scroll")
            .performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val afterPan = scrollValue()

        assertTrue(
            "horizontal scroll should have been anchored by the pinch and allow panning; " +
                "before=$beforePan after=$afterPan",
            beforePan > 0f && afterPan > beforePan,
        )
    }

    private fun scrollValue(): Float {
        val node = composeRule.onNodeWithTag("reader_continuous_horizontal_scroll")
            .fetchSemanticsNode()
        val range = node.config[SemanticsProperties.HorizontalScrollAxisRange]
        return range.value()
    }

    private class FakeSession : PdfDocumentSession {
        override val info = PdfDocumentInfo(listOf(PdfPageSize(595f, 842f)))
        override val capabilities = PdfCapabilities.modern()

        override suspend fun renderPage(request: PageRenderRequest): Bitmap {
            return Bitmap.createBitmap(
                request.targetWidthPx,
                request.targetHeightPx,
                Bitmap.Config.ARGB_8888,
            ).apply { eraseColor(Color.WHITE) }
        }

        override suspend fun searchPage(pageIndex: Int, query: String): List<TextMatch> = emptyList()

        override suspend fun selectText(
            pageIndex: Int,
            start: PagePoint,
            end: PagePoint,
        ): TextSelection? = null

        override suspend fun pageLinks(pageIndex: Int): List<PdfLink> = emptyList()

        override fun close() = Unit
    }
}
