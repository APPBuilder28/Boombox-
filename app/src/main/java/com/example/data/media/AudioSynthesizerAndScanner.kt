package com.example.data.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.TrackEntity
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real on-device music library scanner supporting:
 * 1) Real playable audio folders inside the app's local Music storage (seeded with warm
 *    polyphonic studio tracks on first launch so Boombox is immediately playable on any device).
 * 2) User-selected device folders via Android Storage Access Framework (OpenDocumentTree),
 *    requiring zero restricted storage permissions.
 */
class AudioSynthesizerAndScanner(private val context: Context) {

    private data class SeedTrackSpec(
        val id: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val album: String,
        val folderName: String,
        val artworkKey: String,
        val durationSec: Int,
        val bpm: Double,
        val chords: List<DoubleArray>,
        val bassNotes: DoubleArray,
        val melodyNotes: DoubleArray,
        val timbre: String,
        val daysAgo: Long,
        val initialPlays: Int,
    )

    private val seedSpecs = listOf(
        // Folder 1: Chill Beats
        SeedTrackSpec(
            id = "studio_chill_01",
            fileName = "Golden_Hour_Tape.wav",
            title = "Golden Hour Tape",
            artist = "Nora & The Rhodes",
            album = "Sunlit Vinyl",
            folderName = "Chill Beats",
            artworkKey = "chill_beats",
            durationSec = 24,
            bpm = 82.0,
            chords = listOf(
                doubleArrayOf(261.63, 329.63, 392.00, 493.88), // Cmaj7
                doubleArrayOf(220.00, 261.63, 329.63, 392.00), // Am7
                doubleArrayOf(293.66, 349.23, 440.00, 523.25), // Dm7
                doubleArrayOf(196.00, 246.94, 293.66, 349.23), // G7
            ),
            bassNotes = doubleArrayOf(130.81, 110.00, 146.83, 98.00),
            melodyNotes = doubleArrayOf(523.25, 659.25, 587.33, 493.88, 523.25, 440.00, 392.00, 493.88),
            timbre = "rhodes",
            daysAgo = 1,
            initialPlays = 14,
        ),
        SeedTrackSpec(
            id = "studio_chill_02",
            fileName = "Terracotta_Afternoon.wav",
            title = "Terracotta Afternoon",
            artist = "Milo Kaze",
            album = "Sunlit Vinyl",
            folderName = "Chill Beats",
            artworkKey = "chill_beats",
            durationSec = 22,
            bpm = 78.0,
            chords = listOf(
                doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
                doubleArrayOf(164.81, 196.00, 246.94, 293.66), // Em7
                doubleArrayOf(146.83, 174.61, 220.00, 261.63), // Dm7
                doubleArrayOf(130.81, 164.81, 196.00, 246.94), // Cmaj7
            ),
            bassNotes = doubleArrayOf(87.31, 82.41, 73.42, 65.41),
            melodyNotes = doubleArrayOf(440.00, 523.25, 493.88, 392.00, 440.00, 349.23, 329.63, 392.00),
            timbre = "rhodes",
            daysAgo = 3,
            initialPlays = 9,
        ),
        SeedTrackSpec(
            id = "studio_chill_03",
            fileName = "Dusty_Needle_Groove.wav",
            title = "Dusty Needle Groove",
            artist = "Nora & The Rhodes",
            album = "Warm Cassette",
            folderName = "Chill Beats",
            artworkKey = "chill_beats",
            durationSec = 20,
            bpm = 86.0,
            chords = listOf(
                doubleArrayOf(293.66, 349.23, 440.00, 523.25),
                doubleArrayOf(196.00, 246.94, 329.63, 392.00),
                doubleArrayOf(261.63, 329.63, 392.00, 493.88),
                doubleArrayOf(220.00, 261.63, 329.63, 392.00),
            ),
            bassNotes = doubleArrayOf(146.83, 98.00, 130.81, 110.00),
            melodyNotes = doubleArrayOf(587.33, 523.25, 493.88, 440.00, 392.00, 440.00, 523.25, 493.88),
            timbre = "rhodes",
            daysAgo = 6,
            initialPlays = 5,
        ),

        // Folder 2: Midnight Synth
        SeedTrackSpec(
            id = "studio_synth_01",
            fileName = "Prism_Overdrive.wav",
            title = "Prism Overdrive",
            artist = "Kovalis",
            album = "Neon Glass",
            folderName = "Midnight Synth",
            artworkKey = "midnight_synth",
            durationSec = 26,
            bpm = 112.0,
            chords = listOf(
                doubleArrayOf(220.00, 261.63, 329.63), // Am
                doubleArrayOf(174.61, 220.00, 261.63), // F
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(164.81, 196.00, 246.94), // Em
            ),
            bassNotes = doubleArrayOf(110.00, 87.31, 98.00, 82.41),
            melodyNotes = doubleArrayOf(440.00, 523.25, 659.25, 587.33, 523.25, 493.88, 392.00, 440.00),
            timbre = "synth",
            daysAgo = 0,
            initialPlays = 21,
        ),
        SeedTrackSpec(
            id = "studio_synth_02",
            fileName = "Cobalt_Horizon.wav",
            title = "Cobalt Horizon",
            artist = "Aurelia Wave",
            album = "Neon Glass",
            folderName = "Midnight Synth",
            artworkKey = "midnight_synth",
            durationSec = 24,
            bpm = 104.0,
            chords = listOf(
                doubleArrayOf(246.94, 293.66, 369.99), // Bm
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(293.66, 369.99, 440.00), // D
                doubleArrayOf(220.00, 277.18, 329.63), // A
            ),
            bassNotes = doubleArrayOf(123.47, 98.00, 146.83, 110.00),
            melodyNotes = doubleArrayOf(493.88, 587.33, 739.99, 659.25, 587.33, 554.37, 493.88, 440.00),
            timbre = "synth",
            daysAgo = 2,
            initialPlays = 16,
        ),
        SeedTrackSpec(
            id = "studio_synth_03",
            fileName = "Afterhours_Pulse.wav",
            title = "Afterhours Pulse",
            artist = "Kovalis",
            album = "Velvet Circuit",
            folderName = "Midnight Synth",
            artworkKey = "midnight_synth",
            durationSec = 22,
            bpm = 118.0,
            chords = listOf(
                doubleArrayOf(164.81, 196.00, 246.94), // Em
                doubleArrayOf(130.81, 164.81, 196.00), // C
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(146.83, 185.00, 220.00), // D
            ),
            bassNotes = doubleArrayOf(82.41, 65.41, 98.00, 73.42),
            melodyNotes = doubleArrayOf(659.25, 587.33, 493.88, 523.25, 587.33, 659.25, 739.99, 587.33),
            timbre = "synth",
            daysAgo = 5,
            initialPlays = 11,
        ),

        // Folder 3: Acoustic Sessions
        SeedTrackSpec(
            id = "studio_acoustic_01",
            fileName = "Cedar_Strings.wav",
            title = "Cedar & Strings",
            artist = "Soren Lind",
            album = "Linen Room",
            folderName = "Acoustic Sessions",
            artworkKey = "acoustic_sessions",
            durationSec = 25,
            bpm = 90.0,
            chords = listOf(
                doubleArrayOf(196.00, 246.94, 293.66, 392.00), // G
                doubleArrayOf(164.81, 196.00, 246.94, 329.63), // Em
                doubleArrayOf(261.63, 329.63, 392.00, 523.25), // C
                doubleArrayOf(293.66, 369.99, 440.00, 587.33), // D
            ),
            bassNotes = doubleArrayOf(98.00, 82.41, 130.81, 146.83),
            melodyNotes = doubleArrayOf(392.00, 493.88, 587.33, 523.25, 493.88, 440.00, 392.00, 440.00),
            timbre = "acoustic",
            daysAgo = 4,
            initialPlays = 18,
        ),
        SeedTrackSpec(
            id = "studio_acoustic_02",
            fileName = "Morning_Harmonics.wav",
            title = "Morning Harmonics",
            artist = "Clara Vane",
            album = "Linen Room",
            folderName = "Acoustic Sessions",
            artworkKey = "acoustic_sessions",
            durationSec = 21,
            bpm = 84.0,
            chords = listOf(
                doubleArrayOf(293.66, 369.99, 440.00), // D
                doubleArrayOf(220.00, 277.18, 329.63), // A
                doubleArrayOf(246.94, 293.66, 369.99), // Bm
                doubleArrayOf(196.00, 246.94, 293.66), // G
            ),
            bassNotes = doubleArrayOf(146.83, 110.00, 123.47, 98.00),
            melodyNotes = doubleArrayOf(587.33, 554.37, 493.88, 440.00, 392.00, 440.00, 493.88, 587.33),
            timbre = "acoustic",
            daysAgo = 7,
            initialPlays = 7,
        ),
        SeedTrackSpec(
            id = "studio_acoustic_03",
            fileName = "Walnut_Reverb.wav",
            title = "Walnut Reverb",
            artist = "Soren Lind",
            album = "Unplugged Sketches",
            folderName = "Acoustic Sessions",
            artworkKey = "acoustic_sessions",
            durationSec = 19,
            bpm = 94.0,
            chords = listOf(
                doubleArrayOf(261.63, 329.63, 392.00), // C
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(220.00, 261.63, 329.63), // Am
                doubleArrayOf(174.61, 220.00, 261.63), // F
            ),
            bassNotes = doubleArrayOf(130.81, 98.00, 110.00, 87.31),
            melodyNotes = doubleArrayOf(523.25, 493.88, 440.00, 392.00, 440.00, 523.25, 587.33, 523.25),
            timbre = "acoustic",
            daysAgo = 10,
            initialPlays = 4,
        ),

        // Folder 4: Focus Flow
        SeedTrackSpec(
            id = "studio_focus_01",
            fileName = "Still_Water_Rings.wav",
            title = "Still Water Rings",
            artist = "Hana Solis",
            album = "Architectural Calm",
            folderName = "Focus Flow",
            artworkKey = "focus_flow",
            durationSec = 26,
            bpm = 68.0,
            chords = listOf(
                doubleArrayOf(174.61, 261.63, 329.63, 392.00), // Fmaj9
                doubleArrayOf(196.00, 293.66, 392.00, 440.00), // G6/9
                doubleArrayOf(220.00, 329.63, 392.00, 493.88), // Am9
                doubleArrayOf(130.81, 196.00, 246.94, 329.63), // Cmaj7
            ),
            bassNotes = doubleArrayOf(87.31, 98.00, 110.00, 65.41),
            melodyNotes = doubleArrayOf(523.25, 587.33, 659.25, 587.33, 493.88, 523.25, 392.00, 440.00),
            timbre = "ambient",
            daysAgo = 0,
            initialPlays = 12,
        ),
        SeedTrackSpec(
            id = "studio_focus_02",
            fileName = "Deep_Slate_Drift.wav",
            title = "Deep Slate Drift",
            artist = "Northbound Lab",
            album = "Architectural Calm",
            folderName = "Focus Flow",
            artworkKey = "focus_flow",
            durationSec = 23,
            bpm = 64.0,
            chords = listOf(
                doubleArrayOf(146.83, 220.00, 261.63, 329.63), // Dm9
                doubleArrayOf(174.61, 261.63, 329.63, 440.00), // Fmaj7
                doubleArrayOf(130.81, 196.00, 246.94, 293.66), // Cmaj9
                doubleArrayOf(196.00, 246.94, 293.66, 392.00), // G
            ),
            bassNotes = doubleArrayOf(73.42, 87.31, 65.41, 98.00),
            melodyNotes = doubleArrayOf(440.00, 493.88, 523.25, 440.00, 392.00, 440.00, 329.63, 392.00),
            timbre = "ambient",
            daysAgo = 2,
            initialPlays = 8,
        ),
        SeedTrackSpec(
            id = "studio_focus_03",
            fileName = "Clear_Signal_Study.wav",
            title = "Clear Signal Study",
            artist = "Hana Solis",
            album = "Quiet Geometry",
            folderName = "Focus Flow",
            artworkKey = "focus_flow",
            durationSec = 20,
            bpm = 72.0,
            chords = listOf(
                doubleArrayOf(220.00, 261.63, 329.63, 493.88),
                doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                doubleArrayOf(130.81, 196.00, 246.94, 329.63),
                doubleArrayOf(196.00, 246.94, 329.63, 440.00),
            ),
            bassNotes = doubleArrayOf(110.00, 87.31, 65.41, 98.00),
            melodyNotes = doubleArrayOf(659.25, 587.33, 523.25, 493.88, 440.00, 493.88, 523.25, 392.00),
            timbre = "ambient",
            daysAgo = 8,
            initialPlays = 6,
        ),
    )

    private val musicRootDir: File
        get() = File(context.filesDir, "music")

    suspend fun ensureStudioFoldersSeeded(): Unit = withContext(Dispatchers.IO) {
        val marker = File(musicRootDir, ".seeded_v1")
        if (marker.exists()) return@withContext
        musicRootDir.mkdirs()

        for (spec in seedSpecs) {
            val folder = File(musicRootDir, spec.folderName)
            folder.mkdirs()
            val outFile = File(folder, spec.fileName)
            if (!outFile.exists()) {
                writeSynthesizedWav(outFile, spec)
            }
        }
        marker.writeText("ok")
    }

    suspend fun scanAllTracks(
        persistedTreeUris: Set<String>,
        existingMap: Map<String, TrackEntity>,
    ): List<TrackEntity> = withContext(Dispatchers.IO) {
        ensureStudioFoldersSeeded()
        val discovered = mutableListOf<TrackEntity>()
        val nowSec = System.currentTimeMillis() / 1000L

        // 1. Scan real local app music folders
        val specByFileName = seedSpecs.associateBy { "${it.folderName}/${it.fileName}" }
        musicRootDir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            dir.listFiles()?.filter { it.isFile && isSupportedAudioFile(it.name) }?.forEach { file ->
                val relKey = "${dir.name}/${file.name}"
                val spec = specByFileName[relKey]
                val trackId = spec?.id ?: "local_${file.absolutePath.hashCode()}"
                val prev = existingMap[trackId]

                val (metaTitle, metaArtist, metaAlbum, metaDuration) = extractFileMetadata(file)
                val durationMs = if (metaDuration > 0L) metaDuration else (spec?.durationSec ?: 20) * 1000L
                val dateAdded = prev?.dateAddedEpochSec
                    ?: spec?.let { nowSec - (it.daysAgo * 86_400L) }
                    ?: (file.lastModified() / 1000L)

                discovered += TrackEntity(
                    id = trackId,
                    title = spec?.title ?: metaTitle ?: file.nameWithoutExtension.replace("_", " "),
                    artist = spec?.artist ?: metaArtist ?: "Unknown Artist",
                    album = spec?.album ?: metaAlbum ?: dir.name,
                    folderPath = "/Music/${dir.name}",
                    folderName = dir.name,
                    filePath = file.absolutePath,
                    contentUri = null,
                    durationMs = durationMs,
                    fileSizeBytes = file.length(),
                    dateAddedEpochSec = dateAdded,
                    artworkKey = spec?.artworkKey ?: pickArtworkKeyForFolder(dir.name),
                    isFavorite = prev?.isFavorite ?: false,
                    playCount = prev?.playCount ?: (spec?.initialPlays ?: 0),
                    lastPlayedAt = prev?.lastPlayedAt ?: if ((spec?.initialPlays ?: 0) > 0) (dateAdded * 1000L) else 0L,
                    mimeType = guessMimeType(file.name),
                )
            }
        }

        // 2. Scan user-mounted device folders via SAF (OpenDocumentTree)
        for (treeUriStr in persistedTreeUris) {
            runCatching {
                val treeUri = Uri.parse(treeUriStr)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val rootFolderName = rootDocId.substringAfterLast('/').substringAfterLast(':').ifBlank { "Device Music" }
                scanSafDirectoryRecursive(
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    folderPath = "/Device/$rootFolderName",
                    folderName = rootFolderName,
                    existingMap = existingMap,
                    out = discovered,
                    depth = 0,
                )
            }
        }

        discovered
    }

    private fun scanSafDirectoryRecursive(
        treeUri: Uri,
        parentDocId: String,
        folderPath: String,
        folderName: String,
        existingMap: Map<String, TrackEntity>,
        out: MutableList<TrackEntity>,
        depth: Int,
    ) {
        if (depth > 4) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val displayName = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: ""
                val size = cursor.getLong(sizeIdx)
                val lastModMs = cursor.getLong(modIdx)

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    scanSafDirectoryRecursive(
                        treeUri = treeUri,
                        parentDocId = docId,
                        folderPath = "$folderPath/$displayName",
                        folderName = displayName,
                        existingMap = existingMap,
                        out = out,
                        depth = depth + 1,
                    )
                } else if (isSupportedMimeType(mime) || isSupportedAudioFile(displayName)) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val trackId = "saf_${docUri.toString().hashCode()}"
                    val prev = existingMap[trackId]
                    val (metaTitle, metaArtist, metaAlbum, metaDuration) = extractUriMetadata(docUri, displayName)

                    out += TrackEntity(
                        id = trackId,
                        title = metaTitle ?: displayName.substringBeforeLast('.'),
                        artist = metaArtist ?: "Unknown Artist",
                        album = metaAlbum ?: folderName,
                        folderPath = folderPath,
                        folderName = folderName,
                        filePath = null,
                        contentUri = docUri.toString(),
                        durationMs = metaDuration.coerceAtLeast(1000L),
                        fileSizeBytes = size,
                        dateAddedEpochSec = prev?.dateAddedEpochSec ?: (lastModMs / 1000L),
                        artworkKey = pickArtworkKeyForFolder(folderName),
                        isFavorite = prev?.isFavorite ?: false,
                        playCount = prev?.playCount ?: 0,
                        lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                        mimeType = mime.ifBlank { guessMimeType(displayName) },
                    )
                }
            }
        }
    }

    fun deleteLocalTrackFile(track: TrackEntity): Boolean {
        val path = track.filePath ?: return true
        return runCatching {
            val f = File(path)
            if (f.exists()) f.delete() else true
        }.getOrDefault(false)
    }

    private data class AudioMeta(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long,
    )

    private fun extractFileMetadata(file: File): AudioMeta {
        val isWma = file.name.lowercase().let { it.endsWith(".wma") || it.endsWith(".asf") }
        val retriever = MediaMetadataRetriever()
        val systemMeta = try {
            retriever.setDataSource(file.absolutePath)
            AudioMeta(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
            )
        } catch (_: Exception) {
            AudioMeta(null, null, null, 0L)
        } finally {
            runCatching { retriever.release() }
        }
        if (isWma && (systemMeta.durationMs <= 0L || systemMeta.title.isNullOrBlank())) {
            val asf = WmaAsfMetadataParser.parseFile(file)
            return AudioMeta(
                title = systemMeta.title ?: asf.title,
                artist = systemMeta.artist ?: asf.artist,
                album = systemMeta.album ?: asf.album,
                durationMs = if (systemMeta.durationMs > 0L) systemMeta.durationMs else asf.durationMs,
            )
        }
        return systemMeta
    }

    private fun extractUriMetadata(uri: Uri, displayName: String = ""): AudioMeta {
        val isWma = displayName.lowercase().let { it.endsWith(".wma") || it.endsWith(".asf") }
        val retriever = MediaMetadataRetriever()
        val systemMeta = try {
            retriever.setDataSource(context, uri)
            AudioMeta(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
            )
        } catch (_: Exception) {
            AudioMeta(null, null, null, 0L)
        } finally {
            runCatching { retriever.release() }
        }
        if (isWma && (systemMeta.durationMs <= 0L || systemMeta.title.isNullOrBlank())) {
            val asf = WmaAsfMetadataParser.parseUri(context, uri)
            return AudioMeta(
                title = systemMeta.title ?: asf.title,
                artist = systemMeta.artist ?: asf.artist,
                album = systemMeta.album ?: asf.album,
                durationMs = if (systemMeta.durationMs > 0L) systemMeta.durationMs else asf.durationMs,
            )
        }
        return systemMeta
    }

    private fun isSupportedMimeType(mime: String): Boolean {
        val lower = mime.lowercase()
        return lower.startsWith("audio/") ||
            lower == "application/vnd.ms-asf" ||
            lower == "video/x-ms-asf"
    }

    private fun isSupportedAudioFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".mp3") || lower.endsWith(".wav") ||
            lower.endsWith(".m4a") || lower.endsWith(".ogg") ||
            lower.endsWith(".flac") || lower.endsWith(".aac") ||
            lower.endsWith(".opus") || lower.endsWith(".wma") ||
            lower.endsWith(".asf")
    }

    private fun guessMimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "wma" -> "audio/x-ms-wma"
        "asf" -> "audio/x-ms-asf"
        else -> "audio/wav"
    }

    private fun pickArtworkKeyForFolder(folderName: String): String {
        val lower = folderName.lowercase()
        return when {
            lower.contains("synth") || lower.contains("night") || lower.contains("electro") -> "midnight_synth"
            lower.contains("chill") || lower.contains("lofi") || lower.contains("beat") -> "chill_beats"
            lower.contains("acoustic") || lower.contains("folk") || lower.contains("guitar") -> "acoustic_sessions"
            lower.contains("focus") || lower.contains("ambient") || lower.contains("study") -> "focus_flow"
            else -> listOf("chill_beats", "midnight_synth", "acoustic_sessions", "focus_flow")[kotlin.math.abs(folderName.hashCode()) % 4]
        }
    }

    /**
     * Synthesizes warm, musical 16-bit PCM mono WAV tracks at 16kHz (compact file size, rich harmonics).
     */
    private fun writeSynthesizedWav(file: File, spec: SeedTrackSpec) {
        val sampleRate = 16000
        val totalSamples = sampleRate * spec.durationSec
        val dataSize = totalSamples * 2

        val beatDurationSec = 60.0 / spec.bpm
        val chordDurationSec = beatDurationSec * 4.0
        val melodyStepSec = beatDurationSec * 0.5

        BufferedOutputStream(FileOutputStream(file), 32768).use { out ->
            // WAV header (44 bytes)
            out.write("RIFF".toByteArray())
            out.writeIntLE(36 + dataSize)
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray())
            out.writeIntLE(16) // PCM chunk size
            out.writeShortLE(1) // AudioFormat = PCM
            out.writeShortLE(1) // NumChannels = 1
            out.writeIntLE(sampleRate)
            out.writeIntLE(sampleRate * 2) // ByteRate
            out.writeShortLE(2) // BlockAlign
            out.writeShortLE(16) // BitsPerSample
            out.write("data".toByteArray())
            out.writeIntLE(dataSize)

            val buffer = ByteArray(4096)
            var bufPos = 0

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate.toDouble()
                val chordIndex = ((t / chordDurationSec).toInt()) % spec.chords.size
                val chordLocalT = t % chordDurationSec
                val chordEnv = (1.0 - exp(-chordLocalT * 14.0)) * exp(-chordLocalT * if (spec.timbre == "ambient") 0.35 else 0.75)

                val chord = spec.chords[chordIndex]
                var chordSample = 0.0
                for (freq in chord) {
                    val fundamental = sin(2.0 * PI * freq * t)
                    val overtone = when (spec.timbre) {
                        "rhodes" -> 0.28 * sin(2.0 * PI * freq * 2.0 * t) * exp(-chordLocalT * 2.2)
                        "synth" -> 0.22 * sin(2.0 * PI * freq * 2.0 * t) + 0.12 * sin(2.0 * PI * freq * 3.0 * t)
                        "acoustic" -> 0.30 * sin(2.0 * PI * freq * 2.0 * t) * exp(-chordLocalT * 3.0) +
                            0.12 * sin(2.0 * PI * freq * 3.0 * t) * exp(-chordLocalT * 4.5)
                        else -> 0.18 * sin(2.0 * PI * freq * 0.5 * t)
                    }
                    chordSample += (fundamental + overtone)
                }
                chordSample = (chordSample / chord.size) * chordEnv * 0.42

                // Warm sub-bass pulse
                val bassFreq = spec.bassNotes[chordIndex % spec.bassNotes.size]
                val beatLocalT = t % beatDurationSec
                val bassEnv = (1.0 - exp(-beatLocalT * 25.0)) * exp(-beatLocalT * 2.6)
                val bassSample = sin(2.0 * PI * bassFreq * t) * bassEnv * 0.26

                // Gentle plucked arpeggio / melody
                val melStep = ((t / melodyStepSec).toInt()) % spec.melodyNotes.size
                val melLocalT = t % melodyStepSec
                val melFreq = spec.melodyNotes[melStep]
                val melEnv = (1.0 - exp(-melLocalT * 40.0)) * exp(-melLocalT * 5.2)
                val melSample = (sin(2.0 * PI * melFreq * t) + 0.2 * sin(2.0 * PI * melFreq * 2.0 * t)) * melEnv * 0.20

                // Subtle master fade in/out to avoid clicks
                val fadeIn = (t / 0.4).coerceIn(0.0, 1.0)
                val fadeOut = ((spec.durationSec - t) / 0.8).coerceIn(0.0, 1.0)
                val mixed = ((chordSample + bassSample + melSample) * fadeIn * fadeOut).coerceIn(-0.95, 0.95)

                val pcm = (mixed * 32767.0).toInt().toShort()
                buffer[bufPos++] = (pcm.toInt() and 0xFF).toByte()
                buffer[bufPos++] = ((pcm.toInt() shr 8) and 0xFF).toByte()

                if (bufPos == buffer.size) {
                    out.write(buffer, 0, bufPos)
                    bufPos = 0
                }
            }
            if (bufPos > 0) {
                out.write(buffer, 0, bufPos)
            }
        }
    }

    private fun BufferedOutputStream.writeIntLE(v: Int) {
        write(v and 0xFF)
        write((v shr 8) and 0xFF)
        write((v shr 16) and 0xFF)
        write((v shr 24) and 0xFF)
    }

    private fun BufferedOutputStream.writeShortLE(v: Int) {
        write(v and 0xFF)
        write((v shr 8) and 0xFF)
    }
}
