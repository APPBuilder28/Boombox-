package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.MusicTrack

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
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
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val mimeType: String = "audio/wav",
) {
    fun toDomain(): MusicTrack = MusicTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        folderPath = folderPath,
        folderName = folderName,
        filePath = filePath,
        contentUri = contentUri,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        dateAddedEpochSec = dateAddedEpochSec,
        artworkKey = artworkKey,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        mimeType = mimeType,
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "hidden_folders")
data class HiddenFolderEntity(
    @PrimaryKey val folderPath: String,
    val folderName: String,
    val hiddenAt: Long = System.currentTimeMillis(),
)
