package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        FavoriteSongEntity::class,
        LinkedLyricsEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class MplayDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao

    companion object {
        const val DATABASE_NAME = "mplay_local.db"

        // Explicit migration registry to protect user playlists & favorites on future upgrades.
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            // Example placeholder for future 1 -> 2 upgrades:
            // object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) {} }
        )

        @Volatile
        private var instance: MplayDatabase? = null

        fun getInstance(context: Context): MplayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MplayDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
