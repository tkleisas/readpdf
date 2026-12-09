package com.tkleisas.readpdf.core.pdf.geometry

/**
 * The intrinsic size of a PDF page in points (1/72 inch), after page rotation
 * has been applied by the platform renderer.
 */
data class PdfPageSize(
    val widthPoints: Float,
    val heightPoints: Float,
) {
    init {
        require(widthPoints.isFinite() && widthPoints > 0f) {
            "Page width must be finite and positive, was $widthPoints"
        }
        require(heightPoints.isFinite() && heightPoints > 0f) {
            "Page height must be finite and positive, was $heightPoints"
        }
    }

    val aspectRatio: Float
        get() = widthPoints / heightPoints
}
