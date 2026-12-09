package com.tkleisas.readpdf.core.data.document

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

interface DocumentPermissionManager {
    fun takePersistableReadPermission(uri: String)

    fun releaseReadPermission(uri: String)
}

class ContentResolverDocumentPermissionManager(
    context: Context,
) : DocumentPermissionManager {

    private val resolver = context.applicationContext.contentResolver

    override fun takePersistableReadPermission(uri: String) {
        runCatching {
            resolver.takePersistableUriPermission(
                uri.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    override fun releaseReadPermission(uri: String) {
        runCatching {
            resolver.releasePersistableUriPermission(
                uri.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}
