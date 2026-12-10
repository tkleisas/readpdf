package com.tkleisas.readpdf.core.pdf.platform

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.ext.SdkExtensions
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

class PlatformPdfSessionFactory(
    context: Context,
) : PdfSessionFactory {

    private val contentResolver = context.applicationContext.contentResolver
    private val threadIds = AtomicLong()

    override suspend fun open(uri: String, password: String?): PdfDocumentSession {
        val parsedUri = Uri.parse(uri)
        val pfd = openFileDescriptor(parsedUri)
        val backendKind = detectBackendKind()

        val executor = Executors.newSingleThreadExecutor(
            ThreadFactory { runnable ->
                Thread(runnable, "ReadPDF-render-${threadIds.incrementAndGet()}").apply {
                    isDaemon = true
                }
            },
        )
        val dispatcher = executor.asCoroutineDispatcher()
        val rendererOwnsPfd = AtomicBoolean(false)

        try {
            val opened = withContext(dispatcher) {
                @SuppressLint("NewApi")
                val backend = createBackend(pfd, password, backendKind)
                rendererOwnsPfd.set(true)
                try {
                    val pageSizes = (0 until backend.pageCount).map { pageIndex ->
                        backend.pageSize(pageIndex)
                    }
                    OpenedDocument(backend, PdfDocumentInfo(pageSizes))
                } catch (throwable: Throwable) {
                    runCatching { backend.close() }
                    throw throwable
                }
            }

            return PlatformPdfSession(
                executor = executor,
                backend = opened.backend,
                info = opened.info,
            )
        } catch (cancellation: CancellationException) {
            executor.shutdownNow()
            dispatcher.close()
            if (!rendererOwnsPfd.get()) {
                runCatching { pfd.close() }
            }
            throw cancellation
        } catch (throwable: Throwable) {
            executor.shutdownNow()
            dispatcher.close()
            if (!rendererOwnsPfd.get()) {
                runCatching { pfd.close() }
            }
            throw PdfOpenFailureMapper.map(
                error = throwable,
                backend = backendKind,
                passwordSupplied = password != null,
            )
        }
    }

    private fun openFileDescriptor(uri: Uri): ParcelFileDescriptor {
        return try {
            when (uri.scheme) {
                ContentResolver.SCHEME_FILE -> {
                    val path = uri.path ?: throw FileNotFoundException("Missing file path")
                    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                }

                else -> {
                    contentResolver.openFileDescriptor(uri, "r")
                        ?: throw FileNotFoundException("No file descriptor for $uri")
                }
            }
        } catch (notFound: FileNotFoundException) {
            throw PdfOpenException.NotFound(notFound)
        } catch (security: SecurityException) {
            throw PdfOpenException.PermissionDenied(security)
        }
    }

    @SuppressLint("NewApi")
    private fun createBackend(
        pfd: ParcelFileDescriptor,
        password: String?,
        kind: PdfBackendKind,
    ): RendererAdapter {
        return when (kind) {
            PdfBackendKind.LEGACY -> LegacyRendererAdapter(
                android.graphics.pdf.PdfRenderer(pfd),
            )

            PdfBackendKind.PRE_V -> PreVRendererAdapter.open(pfd, password)

            PdfBackendKind.MODERN -> ModernRendererAdapter.open(pfd, password)
        }
    }

    private fun detectBackendKind(): PdfBackendKind {
        val extensionVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S)
            }.getOrDefault(0)
        } else {
            0
        }
        return PdfBackendSelector.select(
            sdkInt = Build.VERSION.SDK_INT,
            pdfExtensionVersion = extensionVersion,
        )
    }

    private data class OpenedDocument(
        val backend: RendererAdapter,
        val info: PdfDocumentInfo,
    )
}
