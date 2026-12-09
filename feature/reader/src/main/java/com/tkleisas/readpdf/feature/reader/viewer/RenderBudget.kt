package com.tkleisas.readpdf.feature.reader.viewer

import android.app.ActivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class RenderBudget(
    val maxPixels: Long,
    val maxDimension: Int,
)

object RenderBudgetPolicy {
    private const val MIN_PIXELS = 1_000_000L
    private const val MAX_PIXELS = 12_000_000L

    fun forMemoryClass(memoryClassMb: Int, isLowRamDevice: Boolean): RenderBudget {
        val safeMemoryClass = memoryClassMb.coerceAtLeast(16)
        val basePixels = safeMemoryClass.toLong() * 1024L * 1024L / 64L
        val budget = if (isLowRamDevice) basePixels / 2L else basePixels
        return RenderBudget(
            maxPixels = budget.coerceIn(MIN_PIXELS, MAX_PIXELS),
            maxDimension = 4096,
        )
    }
}

@Composable
fun rememberRenderBudget(): RenderBudget {
    val context = LocalContext.current
    return remember(context) {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        RenderBudgetPolicy.forMemoryClass(
            memoryClassMb = activityManager?.memoryClass ?: 256,
            isLowRamDevice = activityManager?.isLowRamDevice ?: false,
        )
    }
}
