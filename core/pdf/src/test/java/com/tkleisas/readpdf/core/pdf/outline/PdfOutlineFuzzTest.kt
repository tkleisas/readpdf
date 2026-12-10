package com.tkleisas.readpdf.core.pdf.outline

import kotlin.random.Random
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * A deterministic malformed-input corpus. It is not a replacement for a
 * coverage-guided fuzzer, but it exercises truncation and random mutations
 * without making the unit suite nondeterministic.
 */
class PdfOutlineFuzzTest {

    @Test(timeout = 15_000)
    fun `random and mutated documents finish with a bounded result`() {
        val random = Random(0x5EED)
        val seed = classicOutlinePdf()

        repeat(300) { iteration ->
            val bytes = when (iteration % 3) {
                0 -> ByteArray(random.nextInt(0, 4096)).also(random::nextBytes)
                1 -> seed.copyOf().also { mutated ->
                    repeat(random.nextInt(1, 12)) {
                        mutated[random.nextInt(mutated.size)] = random.nextInt(256).toByte()
                    }
                }

                else -> seed.copyOf(random.nextInt(seed.size + 1))
            }

            val result = PdfOutlineParser(ByteArrayPdfInput(bytes)).parse()
            assertNotNull(result)
        }
    }

    @Test(timeout = 15_000)
    fun `every truncation of a valid outline is handled`() {
        val seed = classicOutlinePdf()
        for (length in 0..seed.size) {
            val result = PdfOutlineParser(
                ByteArrayPdfInput(seed.copyOf(length)),
            ).parse()
            assertNotNull(result)
        }
    }
}
