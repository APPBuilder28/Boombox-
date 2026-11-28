package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        HiddenFolderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class BoomboxDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun hiddenFolderDao(): HiddenFolderDao

    companion object {
        @Volatile
        private var INSTANCE: BoomboxDatabase? = null

        fun getInstance(context: Context): BoomboxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoomboxDatabase::class.java,
                    "boombox_music.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
