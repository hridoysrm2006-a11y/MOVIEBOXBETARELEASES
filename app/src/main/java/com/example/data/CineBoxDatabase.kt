package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MediaEntity::class, BannerEntity::class, DownloadEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class CineBoxDatabase : RoomDatabase() {
    abstract fun cineBoxDao(): CineBoxDao

    companion object {
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN localPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN headersJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE downloads ADD COLUMN errorMessage TEXT")
            }
        }

        @Volatile
        private var INSTANCE: CineBoxDatabase? = null

        fun getInstance(context: Context): CineBoxDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CineBoxDatabase::class.java,
                    "cinebox_database.db",
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
