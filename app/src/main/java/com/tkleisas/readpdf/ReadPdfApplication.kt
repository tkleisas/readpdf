package com.tkleisas.readpdf

import android.app.Application

class ReadPdfApplication : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }
}
