package app.cyto.patches

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

private const val BLOCK = 512

/** Fills [buffer] completely. Returns false at a clean end of stream (nothing read); a short read is an error. */
private fun InputStream.readFully(buffer: ByteArray): Boolean {
    var offset = 0
    while (offset < buffer.size) {
        val n = read(buffer, offset, buffer.size - offset)
        if (n < 0) {
            check(offset == 0) { "The archive is cut short. Make it again with the helper." }
            return false
        }
        offset += n
    }
    return true
}

private fun field(block: ByteArray, from: Int, length: Int): String {
    var end = from
    while (end < from + length && block[end] != 0.toByte()) end++
    return String(block, from, end - from, Charsets.UTF_8)
}

private fun octal(block: ByteArray, from: Int, length: Int): Long {
    check(block[from].toInt() and 0x80 == 0) { "The archive has a file too large for this reader." }
    val text = field(block, from, length).trim()
    return if (text.isEmpty()) 0 else text.toLong(8)
}

/** The `path=` record of a pax extended header, if it has one. */
private fun paxPath(data: ByteArray): String? {
    for (line in String(data, Charsets.UTF_8).split('\n')) {
        val record = line.substringAfter(' ', "")
        if (record.startsWith("path=")) return record.removePrefix("path=")
    }
    return null
}

/**
 * Reads a .tar.gz held in memory and calls [action] with each regular file's path and bytes, one at a time, so
 * only one file is in memory besides the archive itself. Handles ustar, GNU long names and pax paths.
 */
fun forEachTarEntry(archive: ByteArray, action: (path: String, data: ByteArray) -> Unit) {
    val input = GZIPInputStream(ByteArrayInputStream(archive), 1 shl 16)
    val header = ByteArray(BLOCK)
    var longName: String? = null
    var paxName: String? = null

    while (input.readFully(header)) {
        if (header.all { it == 0.toByte() }) break // end-of-archive marker

        val size = octal(header, 124, 12)
        check(size <= Int.MAX_VALUE) { "The archive has a file too large for this reader." }
        val data = ByteArray(size.toInt())
        input.readFully(data)
        val padding = ((BLOCK - size % BLOCK) % BLOCK).toInt()
        if (padding > 0) input.readFully(ByteArray(padding))

        when (header[156].toInt().toChar()) {
            'L' -> longName = field(data, 0, data.size) // GNU long file name
            'x' -> paxName = paxPath(data) // pax header for the next entry
            'g' -> Unit // global pax header
            '0', '\u0000', '7' -> {
                val prefix = if (field(header, 257, 5) == "ustar") field(header, 345, 155) else ""
                val name = field(header, 0, 100)
                val path = longName ?: paxName ?: if (prefix.isEmpty()) name else "$prefix/$name"
                longName = null
                paxName = null
                action(path, data)
            }
            else -> {
                // directories, links and anything else carry no file data we need
                longName = null
                paxName = null
            }
        }
    }
}

/** A tar path made safe and uniform: forward slashes, no leading "./" or "/", and no ".." segments. Null if unusable. */
fun cleanArchivePath(raw: String): String? {
    val path = raw.replace('\\', '/').trimStart('/').removePrefix("./")
    if (path.isEmpty() || path.endsWith("/")) return null
    if (path.split('/').any { it == ".." || it.isEmpty() || it == "." }) return null
    return path
}
