package com.tkleisas.readpdf.core.pdf.printing

import android.app.Activity
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory

class PdfPrinter(
    context: Context,
    private val sessionFactory: PdfSessionFactory,
) {
    private val appContext = context.applicationContext

    fun print(activity: Activity, request: PrintRequest) {
        if (request.pageCount <= 0) return
        val printManager = activity.getSystemService(PrintManager::class.java) ?: return
        val adapter = PdfPrintDocumentAdapter(
            context = appContext,
            sessionFactory = sessionFactory,
            request = request,
        )
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setResolution(
                PrintAttributes.Resolution("readpdf-300", "300 dpi", 300, 300),
            )
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()

        printManager.print(request.displayName, adapter, attributes)
    }
}
