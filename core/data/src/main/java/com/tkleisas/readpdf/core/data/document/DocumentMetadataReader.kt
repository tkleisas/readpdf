package com.tkleisas.readpdf.core.data.document

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.provider.OpenableColumns
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DocumentMetadata(
    val displayName: String,
    val sizeBytes: Long? = null,
)

interface DocumentMetadataReader {
    suspend fun read(uri: String): DocumentMetadata
}

class ContentResolverDocumentMetadataReader(
    context: Context,
) : DocumentMetadataReader {

    private val resolver = context.applicationContext.contentResolver

    override suspend fun read(uri: String): DocumentMetadata = withContext(Dispatchers.IO) {
        val parsed = uri.toUri()
        val fromProvider = runCatching { queryMetadata(parsed) }.getOrNull()
        val fromFile = runCatching {
            if (parsed.scheme == ContentResolver.SCHEME_FILE) {
                parsed.path?.let(::File)?.takeIf { it.isFile }?.let {
                    DocumentMetadata(displayName = it.name, sizeBytes = it.length())
                }
            } else {
                null
            }
        }.getOrNull()

        fromProvider ?: fromFile ?: DocumentMetadata(
            displayName = DocumentNameFallback.fromUri(uri),
            sizeBytes = null,
        )
    }

    private fun queryMetadata(uri: Uri): DocumentMetadata? {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                cursor.getString(nameIndex)
            } else {
                null
            }
            val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                cursor.getLong(sizeIndex)
            } else {
                null
            }
            return DocumentMetadata(
                displayName = name?.takeIf { it.isNotBlank() }
                    ?: DocumentNameFallback.fromUri(uri.toString()),
                sizeBytes = size?.takeIf { it >= 0 },
            )
        }
        return null
    }
}

object DocumentNameFallback {
    private const val FALLBACK_NAME = "Document.pdf"

    fun fromUri(uri: String): String {
        if (uri.isBlank()) return FALLBACK_NAME

        val parsed = runCatching { java.net.URI(uri) }.getOrNull()
            ?: return FALLBACK_NAME

        val path = parsed.path
            ?.takeIf { it.isNotBlank() }
            ?: return FALLBACK_NAME

        return path.substringAfterLast('/')
            .takeIf { it.isNotBlank() && it != "/" }
            ?: FALLBACK_NAME
    }
}
