package com.tkleisas.readpdf.feature.reader.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderBudgetPolicyTest {

    @Test
    fun `low-memory devices get a smaller bitmap budget`() {
        val normal = RenderBudgetPolicy.forMemoryClass(memoryClassMb = 128, isLowRamDevice = false)
        val lowRam = RenderBudgetPolicy.forMemoryClass(memoryClassMb = 128, isLowRamDevice = true)

        assertEquals(2_097_152L, normal.maxPixels)
        assertEquals(1_048_576L, lowRam.maxPixels)
        assertEquals(4096, normal.maxDimension)
    }

    @Test
    fun `budget scales with memory class but caps at twelve megapixels`() {
        assertEquals(4_194_304L, RenderBudgetPolicy.forMemoryClass(256, false).maxPixels)
        assertEquals(8_388_608L, RenderBudgetPolicy.forMemoryClass(512, false).maxPixels)
        assertEquals(12_000_000L, RenderBudgetPolicy.forMemoryClass(2048, false).maxPixels)
    }

    @Test
    fun `tiny memory classes still get a usable minimum`() {
        val budget = RenderBudgetPolicy.forMemoryClass(memoryClassMb = 16, isLowRamDevice = false)

        assertEquals(1_000_000L, budget.maxPixels)
        assertTrue(budget.maxPixels > 0)
    }
}
