package com.clipforge.editor.export

import java.io.File
import java.io.RandomAccessFile

/** Writes a mono 16-bit 16 kHz silent WAV file; used as a filler to offset audio on the timeline. */
object SilentWav {
    private const val RATE = 16_000

    fun create(file: File, durationMs: Long) {
        val samples = (durationMs * RATE / 1000L).coerceAtLeast(1L)
        val dataBytes = samples * 2
        RandomAccessFile(file, "rw").use { f ->
            f.setLength(0)
            fun le32(v: Long) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
            fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
            f.write("RIFF".toByteArray()); f.write(le32(36 + dataBytes))
            f.write("WAVE".toByteArray()); f.write("fmt ".toByteArray())
            f.write(le32(16)); f.write(le16(1)); f.write(le16(1))
            f.write(le32(RATE.toLong())); f.write(le32(RATE * 2L)); f.write(le16(2)); f.write(le16(16))
            f.write("data".toByteArray()); f.write(le32(dataBytes))
            val chunk = ByteArray(32_000)
            var left = dataBytes
            while (left > 0) {
                val n = minOf(left, chunk.size.toLong()).toInt()
                f.write(chunk, 0, n)
                left -= n
            }
        }
    }
}
