package com.example.data

enum class MainTab(val title: String) {
    FOLDERS("Folders"),
    SONGS("Songs"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
    DAB("DAB"),
}

data class DabStation(
    val id: String,
    val name: String,
    val ensemble: String,
    val frequencyChannel: String,
    val genre: String,
    val bitrateLabel: String,
    val streamUrl: String,
    val artworkKey: String = "midnight_synth",
    val isFavorite: Boolean = false,
)

enum class VisualizerPreset(val title: String, val subtitle: String) {
    AMBIENCE_X("Ambience : X Marks the Spot", "Electric cyan plasma crossbeams"),
    PLASMA_ALCHEMY("Alchemy : Neon Nebula", "Violet & cyan beat shockwaves"),
    SOLAR_FLARE("Battery : Solar Flare", "Molten amber lightning arcs"),
    EMERALD_PULSE("Scope : Emerald Pulse", "High-voltage emerald waveforms");

    fun next(): VisualizerPreset = entries[(ordinal + 1) % entries.size]
    fun previous(): VisualizerPreset = entries[(ordinal - 1 + entries.size) % entries.size]
}

data class VisualizerFrame(
    val beatEnergy: Float = 0f,
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val waveform: List<Float> = List(64) { 0f },
    val isActive: Boolean = false,
)

enum class AudioFocusBehavior(val key: String, val label: String, val subtitle: String) {
    PAUSE_AND_DUCK(
        key = "pause_duck",
        label = "Pause • Lower volume for short sounds",
        subtitle = "Pauses for calls/media and ducks volume for notifications",
    ),
    PAUSE_ONLY(
        key = "pause_only",
        label = "Pause for all interruptions",
        subtitle = "Pauses playback whenever another app plays audio",
    ),
    IGNORE(
        key = "ignore",
        label = "Do not pause (ignore focus)",
        subtitle = "Keep playing alongside notifications and other apps",
    );

    companion object {
        fun fromKey(key: String?): AudioFocusBehavior =
            entries.firstOrNull { it.key == key } ?: PAUSE_AND_DUCK
    }
}

enum class AppLanguage(val tag: String, val displayName: String) {
    EN_GB("en-GB", "English (United Kingdom)"),
    EN_US("en-US", "English (United States)"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    PT("pt-BR", "Português (Brasil)");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: EN_GB
    }
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val stopAtEndOfSong: Boolean = false,
)

enum class RepeatMode(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One");

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

enum class FolderSortOption(val key: String, val label: String, val shortLabel: String) {
    NAME_ASC("name_asc", "Folder Name (A–Z)", "Name A–Z"),
    NAME_DESC("name_desc", "Folder Name (Z–A)", "Name Z–A"),
    DATE_DESC("date_desc", "Date Added (Newest)", "Newest"),
    DATE_ASC("date_asc", "Date Added (Oldest)", "Oldest"),
    TRACK_COUNT_DESC("count_desc", "Most Tracks", "Most Tracks"),
    TRACK_COUNT_ASC("count_asc", "Fewest Tracks", "Fewest");

    companion object {
        fun fromKey(key: String?): FolderSortOption =
            entries.firstOrNull { it.key == key } ?: NAME_ASC
    }
}

enum class SongSortOption(val key: String, val label: String, val shortLabel: String) {
    TITLE_ASC("title_asc", "Title (A–Z)", "Title A–Z"),
    TITLE_DESC("title_desc", "Title (Z–A)", "Title Z–A"),
    FILE_NAME_ASC("file_asc", "File Name (A–Z)", "File A–Z"),
    FILE_NAME_DESC("file_desc", "File Name (Z–A)", "File Z–A"),
    ARTIST_ASC("artist_asc", "Artist (A–Z)", "Artist"),
    DATE_ADDED_DESC("date_desc", "Date Added (Newest)", "Newest"),
    DATE_ADDED_ASC("date_asc", "Date Added (Oldest)", "Oldest"),
    DURATION_DESC("duration_desc", "Duration (Longest)", "Longest"),
    DURATION_ASC("duration_asc", "Duration (Shortest)", "Shortest"),
    MOST_PLAYED("most_played", "Most Played", "Most Played");

    companion object {
        fun fromKey(key: String?): SongSortOption =
            entries.firstOrNull { it.key == key } ?: TITLE_ASC
    }
}

enum class PlaylistSortOption(val key: String, val label: String, val shortLabel: String) {
    DATE_CREATED_DESC("created_desc", "Date Created (Newest)", "Newest"),
    DATE_CREATED_ASC("created_asc", "Date Created (Oldest)", "Oldest"),
    NAME_ASC("name_asc", "Name (A–Z)", "Name A–Z"),
    NAME_DESC("name_desc", "Name (Z–A)", "Name Z–A"),
    TRACK_COUNT_DESC("count_desc", "Most Songs", "Most Songs");

    companion object {
        fun fromKey(key: String?): PlaylistSortOption =
            entries.firstOrNull { it.key == key } ?: DATE_CREATED_DESC
    }
}

enum class SmartPlaylistType(val title: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your top tracks by play count"),
    RECENTLY_ADDED("Recently Added", "Fresh additions to your library"),
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    FOLDERS("Folders"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
}

enum class EqualizerPreset(
    val key: String,
    val label: String,
    val bandLevelsDb: List<Float>,
) {
    FLAT("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("bass", "Bass Boost", listOf(5.5f, 3.5f, 0.5f, 0f, 1f)),
    VOCAL("vocal", "Vocal Clarity", listOf(-1.5f, 0.5f, 4.0f, 3.0f, 1.0f)),
    JAZZ("jazz", "Warm Jazz", listOf(2.5f, 1.5f, -1.0f, 2.0f, 3.5f)),
    ROCK("rock", "Punchy Rock", listOf(4.0f, 2.0f, -1.5f, 2.5f, 4.5f)),
    ELECTRONIC("electronic", "Electronic", listOf(5.0f, 2.5f, 0.0f, 2.0f, 4.5f)),
    CUSTOM("custom", "Custom", listOf(0f, 0f, 0f, 0f, 0f));

    companion object {
        fun fromKey(key: String?): EqualizerPreset =
            entries.firstOrNull { it.key == key } ?: FLAT
    }
}

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderPath: String,
    val folderName: String,
    val filePath: String?,
    val contentUri: String?,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val dateAddedEpochSec: Long,
    val artworkKey: String,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long,
    val mimeType: String = "audio/wav",
) {
    val fileName: String
        get() = when {
            !filePath.isNullOrBlank() -> filePath.substringAfterLast('/')
            !contentUri.isNullOrBlank() -> contentUri.substringAfterLast('/').substringAfterLast("%2F")
            else -> title
        }.ifBlank { title }
}

data class MusicFolder(
    val folderPath: String,
    val folderName: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val latestModifiedEpochSec: Long,
    val previewArtworkKeys: List<String>,
    val isHidden: Boolean = false,
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int,
    val previewArtworkKeys: List<String>,
)

data class PlaybackState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLiveStream: Boolean = false,
    val activeDabStation: DabStation? = null,
    val dabStations: List<DabStation> = emptyList(),
    val dabIndex: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffleEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val volumeFraction: Float = 0.7f,
    val isMuted: Boolean = false,
    val sourceLabel: String = "Library",
)

data class EqualizerState(
    val isEnabled: Boolean = true,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bandFrequenciesLabel: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> "%.1f MB".format(mb)
        else -> "%.0f KB".format(kb)
    }
}
