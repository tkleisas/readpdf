package com.tkleisas.readpdf.core.pdf.outline

import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

internal interface PdfInput : Closeable {
    val length: Long

    /** Reads up to [size] bytes at [offset]. Never reads before 0 or beyond EOF. */
    fun read(offset: Long, size: Int): ByteArray
}

internal class ByteArrayPdfInput(
    private val bytes: ByteArray,
) : PdfInput {
    override val length: Long
        get() = bytes.size.toLong()

    override fun read(offset: Long, size: Int): ByteArray {
        if (offset < 0 || size <= 0 || offset >= bytes.size) return ByteArray(0)
        val start = offset.toInt()
        val end = (start + size).coerceAtMost(bytes.size)
        return bytes.copyOfRange(start, end)
    }

    override fun close() = Unit
}

internal class FileChannelPdfInput(
    private val channel: FileChannel,
) : PdfInput {
    override val length: Long
        get() = channel.size()

    override fun read(offset: Long, size: Int): ByteArray {
        if (offset < 0 || size <= 0 || offset >= length) return ByteArray(0)
        val available = (length - offset).coerceAtMost(size.toLong()).toInt()
        val buffer = ByteBuffer.allocate(available)
        var position = offset
        while (buffer.hasRemaining()) {
            val count = channel.read(buffer, position)
            if (count <= 0) break
            position += count
        }
        return buffer.array().copyOf(buffer.position())
    }

    override fun close() {
        channel.close()
    }
}
