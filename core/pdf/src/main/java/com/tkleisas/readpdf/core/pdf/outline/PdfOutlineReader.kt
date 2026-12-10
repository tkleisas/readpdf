package com.tkleisas.readpdf.core.pdf.outline

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PdfOutlineReader {
    suspend fun read(uri: String): OutlineResult
}

class ContentResolverPdfOutlineReader(
    context: Context,
) : PdfOutlineReader {

    private val resolver = context.applicationContext.contentResolver

    override suspend fun read(uri: String): OutlineResult = withContext(Dispatchers.IO) {
        try {
            openInput(Uri.parse(uri)).use { input ->
                PdfOutlineParser(input).parse()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            OutlineResult.Unavailable(OutlineUnavailableReason.DAMAGED)
        }
    }

    private fun openInput(uri: Uri): PdfInput {
        return when (uri.scheme) {
            ContentResolver.SCHEME_FILE -> {
                val path = uri.path ?: throw IllegalArgumentException("Missing file path")
                FileChannelPdfInput(FileInputStream(File(path)).channel)
            }

            else -> {
                val descriptor: ParcelFileDescriptor = resolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalArgumentException("Cannot open $uri")
                val stream = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
                FileChannelPdfInput(stream.channel)
            }
        }
    }
}
