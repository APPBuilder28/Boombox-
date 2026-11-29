package com.example.data.media

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class WmaMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0L,
)

/**
 * Pure-Kotlin ASF (Advanced Systems Format) header parser for .wma / .asf audio files.
 * Extracts Title, Artist, Album, and exact Play Duration even on Android devices whose
 * MediaMetadataRetriever does not ship with a Windows Media Audio extractor.
 */
object WmaAsfMetadataParser {

    // ASF_Header_Object: 75B22630-668E-11CF-A6D9-00AA0062CE6C
    private val GUID_HEADER = byteArrayOf(
        0x30, 0x26, 0xB2.toByte(), 0x75, 0x8E.toByte(), 0x66, 0xCF.toByte(), 0x11,
        0xA6.toByte(), 0xD9.toByte(), 0x00, 0xAA.toByte(), 0x00, 0x62, 0xCE.toByte(), 0x6C,
    )

    // ASF_File_Properties_Object: 8CABDCA1-A947-11CF-8EE4-00C00C205365
    private val GUID_FILE_PROPERTIES = byteArrayOf(
        0xA1.toByte(), 0xDC.toByte(), 0xAB.toByte(), 0x8C.toByte(), 0x47, 0xA9.toByte(), 0xCF.toByte(), 0x11,
        0x8E.toByte(), 0xE4.toByte(), 0x00, 0xC0.toByte(), 0x0C, 0x20, 0x53, 0x65,
    )

    // ASF_Content_Description_Object: 75B22633-668E-11CF-A6D9-00AA0062CE6C
    private val GUID_CONTENT_DESCRIPTION = byteArrayOf(
        0x33, 0x26, 0xB2.toByte(), 0x75, 0x8E.toByte(), 0x66, 0xCF.toByte(), 0x11,
        0xA6.toByte(), 0xD9.toByte(), 0x00, 0xAA.toByte(), 0x00, 0x62, 0xCE.toByte(), 0x6C,
    )

    // ASF_Extended_Content_Description_Object: D2D0A440-E307-11D2-97F0-00A0C95EA850
    private val GUID_EXTENDED_CONTENT = byteArrayOf(
        0x40, 0xA4.toByte(), 0xD0.toByte(), 0xD2.toByte(), 0x07, 0xE3.toByte(), 0xD2.toByte(), 0x11,
        0x97.toByte(), 0xF0.toByte(), 0x00, 0xA0.toByte(), 0xC9.toByte(), 0x5E, 0xA8.toByte(), 0x50,
    )

    fun parseFile(file: File): WmaMetadata = runCatching {
        BufferedInputStream(FileInputStream(file), 16384).use { parseStream(it) }
    }.getOrDefault(WmaMetadata())

    fun parseUri(context: Context, uri: Uri): WmaMetadata = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedInputStream(stream, 16384).use { parseStream(it) }
        } ?: WmaMetadata()
    }.getOrDefault(WmaMetadata())

    private fun parseStream(stream: InputStream): WmaMetadata {
        val topHeader = readExact(stream, 30) ?: return WmaMetadata()
        if (!matchesGuid(topHeader, 0, GUID_HEADER)) return WmaMetadata()

        val bb = ByteBuffer.wrap(topHeader).order(ByteOrder.LITTLE_ENDIAN)
        val headerSize = bb.getLong(16)
        val childCount = bb.getInt(24).coerceIn(0, 64)

        val remainingHeaderBytes = (headerSize - 30L).coerceIn(0L, 512L * 1024L).toInt()
        if (remainingHeaderBytes <= 0) return WmaMetadata()
        val payload = readExact(stream, remainingHeaderBytes) ?: return WmaMetadata()
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs = 0L

        var offset = 0
        for (i in 0 until childCount) {
            if (offset + 24 > payload.size) break
            val objSize = buf.getLong(offset + 16).toInt()
            if (objSize < 24 || offset + objSize > payload.size) break

            val bodyStart = offset + 24
            val bodyLen = objSize - 24

            when {
                matchesGuid(payload, offset, GUID_FILE_PROPERTIES) && bodyLen >= 56 -> {
                    // Play Duration (100ns units) at bodyStart + 40, Preroll (ms) at bodyStart + 56
                    val playDuration100Ns = buf.getLong(bodyStart + 40)
                    val prerollMs = if (bodyLen >= 64) buf.getLong(bodyStart + 56) else 0L
                    val rawMs = (playDuration100Ns / 10_000L) - prerollMs
                    if (rawMs > 0L) durationMs = rawMs
                }

                matchesGuid(payload, offset, GUID_CONTENT_DESCRIPTION) && bodyLen >= 10 -> {
                    val titleLen = buf.getShort(bodyStart).toInt() and 0xFFFF
                    val authorLen = buf.getShort(bodyStart + 2).toInt() and 0xFFFF
                    var cursor = bodyStart + 10
                    if (titleLen > 0 && cursor + titleLen <= offset + objSize) {
                        val parsed = decodeUtf16Le(payload, cursor, titleLen)
                        if (parsed.isNotBlank()) title = parsed
                        cursor += titleLen
                    }
                    if (authorLen > 0 && cursor + authorLen <= offset + objSize) {
                        val parsed = decodeUtf16Le(payload, cursor, authorLen)
                        if (parsed.isNotBlank()) artist = parsed
                    }
                }

                matchesGuid(payload, offset, GUID_EXTENDED_CONTENT) && bodyLen >= 2 -> {
                    val descriptorCount = (buf.getShort(bodyStart).toInt() and 0xFFFF).coerceAtMost(128)
                    var cursor = bodyStart + 2
                    val end = offset + objSize
                    for (d in 0 until descriptorCount) {
                        if (cursor + 2 > end) break
                        val nameLen = buf.getShort(cursor).toInt() and 0xFFFF
                        cursor += 2
                        if (cursor + nameLen + 4 > end) break
                        val name = decodeUtf16Le(payload, cursor, nameLen)
                        cursor += nameLen
                        val valueType = buf.getShort(cursor).toInt() and 0xFFFF
                        cursor += 2
                        val valueLen = buf.getShort(cursor).toInt() and 0xFFFF
                        cursor += 2
                        if (cursor + valueLen > end) break
                        if (valueType == 0) { // Unicode string
                            val value = decodeUtf16Le(payload, cursor, valueLen)
                            if (value.isNotBlank()) {
                                when (name.lowercase()) {
                                    "wm/albumtitle" -> if (album.isNullOrBlank()) album = value
                                    "wm/albumartist", "author" -> if (artist.isNullOrBlank()) artist = value
                                    "title" -> if (title.isNullOrBlank()) title = value
                                }
                            }
                        }
                        cursor += valueLen
                    }
                }
            }
            offset += objSize
        }

        return WmaMetadata(
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
        )
    }

    private fun readExact(stream: InputStream, count: Int): ByteArray? {
        val out = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = stream.read(out, read, count - read)
            if (n <= 0) return null
            read += n
        }
        return out
    }

    private fun matchesGuid(data: ByteArray, offset: Int, guid: ByteArray): Boolean {
        if (offset + 16 > data.size) return false
        for (i in 0 until 16) {
            if (data[offset + i] != guid[i]) return false
        }
        return true
    }

    private fun decodeUtf16Le(data: ByteArray, offset: Int, length: Int): String {
        if (length <= 0 || offset + length > data.size) return ""
        return String(data, offset, length, Charsets.UTF_16LE)
            .trimEnd('\u0000')
            .trim()
    }
}
