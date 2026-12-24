package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MediaEntity::class, BannerEntity::class, DownloadEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class CineBoxDatabase : RoomDatabase() {
    abstract fun cineBoxDao(): CineBoxDao

    companion object {
        @Volatile
        private var INSTANCE: CineBoxDatabase? = null

        fun getInstance(context: Context): CineBoxDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CineBoxDatabase::class.java,
                    "cinebox_database.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
