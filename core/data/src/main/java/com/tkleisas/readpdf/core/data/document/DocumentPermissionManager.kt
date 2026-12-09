package com.tkleisas.readpdf.core.data.document

import android.content.Context
import android.content.Intent
import android.net.Uri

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
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    override fun releaseReadPermission(uri: String) {
        runCatching {
            resolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}
