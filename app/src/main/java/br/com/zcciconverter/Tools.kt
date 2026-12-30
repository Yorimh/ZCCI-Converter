package br.com.zcciconverter

import java.io.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future

object Tools {
    /** Tamanho comprimido em % do que já foi processado. */
    @Volatile var ratio = 100
    fun writeZ3ds(input: InputStream, file: File, total: Long, threads: Int, level: Int, onProgress: (Int) -> Unit) {
        val frameSize = 256 * 1024
        val entries = ArrayList<Pair<Long, Long>>()
        var uncompressedBytes = 0L
        val buffer = ByteArray(frameSize)

        RandomAccessFile(file, "rw").use { output ->
            output.setLength(0)
            val header = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
            header.put("Z3DS".toByteArray(Charsets.US_ASCII))
            header.put("NCSD".toByteArray(Charsets.US_ASCII))
            header.put(1.toByte()); header.put(0.toByte())
            header.putShort(32.toShort())
            header.putInt(16)
            header.putLong(0L); header.putLong(0L)
            output.write(header.array())

            // Metadata v1 minimal: version, TYPE_END, then 11 bytes of alignment padding.
            output.write(byteArrayOf(1, 0, 0, 0, 0))
            output.write(ByteArray(11))

            var packedSum = 0L
            val pool = Executors.newFixedThreadPool(threads.coerceAtLeast(1))
            val queue = ArrayDeque<Pair<Int, Future<ByteArray>>>()
            fun writeNext() {
                val (count, job) = queue.removeFirst()
                val compressed = job.get()
                output.write(compressed)
                entries.add(Pair(compressed.size.toLong(), count.toLong()))
                uncompressedBytes += count
                packedSum += compressed.size
                ratio = (packedSum * 100 / uncompressedBytes).toInt()
                if (total > 0) onProgress(((uncompressedBytes * 100 / total).coerceIn(0, 99)).toInt())
            }
            try {
                while (true) {
                    var count = 0
                    while (count < frameSize) {
                        val n = input.read(buffer, count, frameSize - count)
                        if (n < 0) break
                        count += n
                    }
                    if (count == 0) break
                    val plain = buffer.copyOf(count)
                    queue.addLast(Pair(count, pool.submit(Callable { Zstd.compress(plain, level) })))
                    if (queue.size >= threads * 2) writeNext()
                }
                while (queue.isNotEmpty()) writeNext()
            } finally { pool.shutdownNow() }

            // Seekable Zstandard index as a skippable frame.
            val payloadSize = entries.size * 8L + 9L
            require(payloadSize <= 0xFFFFFFFFL) { "Índice seekable grande demais." }
            val idx = ByteBuffer.allocate((8 + payloadSize).toInt()).order(ByteOrder.LITTLE_ENDIAN)
            idx.putInt(0x184D2A5E)
            idx.putInt(payloadSize.toInt())
            for ((c, d) in entries) {
                require(c <= 0xFFFFFFFFL && d <= 0xFFFFFFFFL) { "Frame excede limite do índice seekable." }
                idx.putInt(c.toInt()); idx.putInt(d.toInt())
            }
            idx.putInt(entries.size)
            idx.put(0.toByte())
            idx.putInt(0x8F92EAB1.toInt())
            output.write(idx.array())

            val compressedRomSize = output.filePointer - 48L
            // Patch Z3DS header fields at offsets 0x10 and 0x18.
            output.seek(16L)
            output.write(ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
                .putLong(compressedRomSize).putLong(uncompressedBytes).array())
            output.fd.sync()
        }
        onProgress(100)
    }

    fun at(b: ByteArray, off: Int, text: String) =
        b.size >= off + text.length && String(b, off, text.length, Charsets.US_ASCII) == text

    /** Devolve null se o arquivo serve para a ferramenta; senão, o motivo. */
    fun check(tool: Int, head: ByteArray): String? =
        if (tool == 0) { if (at(head, 0x100, "NCSD")) null else "Não é uma ROM .3ds/.cci descriptografada válida (sem assinatura NCSD)." }
        else { if (at(head, 0, "Z3DS") && at(head, 4, "NCSD")) null else "Não é um arquivo .zcci válido." }

    /** true = criptografada, false = descriptografada, null = não é NCSD/NCCH. */
    fun isEncrypted(input: InputStream): Boolean? {
        val d = DataInputStream(input)
        return try {
            val h = ByteArray(0x200); d.readFully(h)
            if (!at(h, 0x100, "NCSD")) return null
            val offset = (ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN).getInt(0x120).toLong() and 0xFFFFFFFFL) * 0x200
            if (offset < 0x200) return null
            val skip = ByteArray(8192)
            var left = offset - 0x200
            while (left > 0) { val n = minOf(left, skip.size.toLong()).toInt(); d.readFully(skip, 0, n); left -= n }
            val p = ByteArray(0x200); d.readFully(p)
            if (!at(p, 0x100, "NCCH")) null else (p[0x18F].toInt() and 0x04) == 0
        } catch (e: EOFException) { null }
    }

    fun decompressZ3ds(source: File, dest: File, onProgress: (Int) -> Unit) {
        RandomAccessFile(source, "r").use { f ->
            val h = ByteArray(32)
            f.readFully(h)
            val b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
            require(at(h, 0, "Z3DS") && h[8].toInt() == 1) { "Arquivo Z3DS inválido ou de versão não suportada." }
            val start = (b.getShort(10).toInt() and 0xFFFF) + (b.getInt(12).toLong() and 0xFFFFFFFFL)
            val packed = b.getLong(16)
            val expected = b.getLong(24)
            require(packed > 0 && expected > 0 && start >= 32 && start + packed <= f.length()) { "Arquivo .zcci incompleto ou corrompido." }
            f.seek(start)
            dest.outputStream().use { out ->
                val written = Zstd.decompress(f, packed, out, expected, onProgress)
                require(written == expected) { "Tamanho final não confere: arquivo corrompido." }
            }
        }
    }
}
