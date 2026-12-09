package com.tkleisas.readpdf

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

object DocumentIntentParser {
    fun extractUri(intent: Intent?): String? {
        if (intent == null) return null

        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(
                intent,
                Intent.EXTRA_STREAM,
                Uri::class.java,
            )

            else -> null
        }

        return uri
            ?.takeIf { it.scheme == "content" || it.scheme == "file" }
            ?.toString()
    }
}
