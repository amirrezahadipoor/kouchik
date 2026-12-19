package ir.kuchik.core.media

import java.io.OutputStream

internal object GifLzw {

    fun write(indices: ByteArray, minCodeSize: Int, out: OutputStream) {
        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1
        val writer = BlockWriter(out)
        val table = HashMap<Int, Int>(1 shl 12)
        var codeSize = minCodeSize + 1
        var nextCode = endCode + 1
        writer.code(clearCode, codeSize)
        var prefix = -1
        indices.forEach { byte ->
            val symbol = byte.toInt() and 0xFF
            if (prefix < 0) {
                prefix = symbol
            } else {
                val key = (prefix shl 8) or symbol
                val existing = table[key]
                if (existing != null) {
                    prefix = existing
                } else {
                    writer.code(prefix, codeSize)
                    if (nextCode == MAX_CODE) {
                        writer.code(clearCode, codeSize)
                        table.clear()
                        codeSize = minCodeSize + 1
                        nextCode = endCode + 1
                    } else {
                        if (nextCode >= (1 shl codeSize)) codeSize++
                        table[key] = nextCode++
                    }
                    prefix = symbol
                }
            }
        }
        if (prefix >= 0) writer.code(prefix, codeSize)
        writer.code(endCode, codeSize)
        writer.finish()
    }

    private class BlockWriter(private val out: OutputStream) {
        private val block = ByteArray(255)
        private var size = 0
        private var bits = 0
        private var accumulator = 0

        fun code(value: Int, codeSize: Int) {
            accumulator = accumulator or (value shl bits)
            bits += codeSize
            while (bits >= 8) {
                emit(accumulator and 0xFF)
                accumulator = accumulator shr 8
                bits -= 8
            }
        }

        fun finish() {
            if (bits > 0) {
                emit(accumulator and 0xFF)
                accumulator = 0
                bits = 0
            }
            flush()
            out.write(0)
        }

        private fun emit(byte: Int) {
            block[size++] = byte.toByte()
            if (size == 255) flush()
        }

        private fun flush() {
            if (size == 0) return
            out.write(size)
            out.write(block, 0, size)
            size = 0
        }
    }

    private const val MAX_CODE = 4096
}
