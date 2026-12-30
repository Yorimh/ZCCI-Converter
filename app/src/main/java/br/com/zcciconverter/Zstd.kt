package br.com.zcciconverter

import java.io.OutputStream
import java.io.RandomAccessFile

object Zstd {
    init { System.loadLibrary("zccizstd") }
    @JvmStatic external fun compress(data: ByteArray, level: Int): ByteArray
    @JvmStatic private external fun create(): Long
    @JvmStatic private external fun free(ctx: Long)
    /** Devolve [bytes consumidos, bytes produzidos, restante do frame]. */
    @JvmStatic private external fun step(ctx: Long, input: ByteArray, from: Int, to: Int, out: ByteArray): LongArray

    fun decompress(src: RandomAccessFile, length: Long, dest: OutputStream, limit: Long, onProgress: (Int) -> Unit): Long {
        val input = ByteArray(128 * 1024)
        val out = ByteArray(256 * 1024)
        val ctx = create()
        check(ctx != 0L) { "Sem memória para descompactar." }
        var left = length
        var total = 0L
        var pending = 0L
        var last = -1
        try {
            while (left > 0) {
                val n = src.read(input, 0, minOf(left, input.size.toLong()).toInt())
                check(n > 0) { "Arquivo truncado." }
                left -= n
                var pos = 0
                do {
                    val r = step(ctx, input, pos, n, out)
                    pos += r[0].toInt()
                    val produced = r[1].toInt()
                    pending = r[2]
                    total += produced
                    check(total <= limit) { "Arquivo corrompido (saída maior que o esperado)." }
                    dest.write(out, 0, produced)
                } while (pos < n || produced == out.size)
                val pct = (total * 100 / limit).toInt()
                if (pct != last) { last = pct; onProgress(pct) }
            }
            check(pending == 0L) { "Arquivo truncado." }
        } finally { free(ctx) }
        return total
    }
}
