package com.tkleisas.readpdf.feature.reader

/** Limits PDF hyperlinks to schemes that are safe to hand to the system. */
internal object ExternalLinkPolicy {
    private val supportedSchemes = setOf("http", "https", "mailto")

    fun isSupported(scheme: String?): Boolean {
        return scheme?.lowercase() in supportedSchemes
    }
}
