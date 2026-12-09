package com.tkleisas.readpdf.core.data.clock

fun interface AppClock {
    fun nowMillis(): Long

    companion object {
        val Default = AppClock { System.currentTimeMillis() }
    }
}
