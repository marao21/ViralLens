package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedAnalysisEntity::class, SavedSearchEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedAnalysisDao(): SavedAnalysisDao
    abstract fun savedSearchDao(): SavedSearchDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_searches` (
                        `id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `regionCode` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `channelFilterName` TEXT NOT NULL,
                        `durationFilterName` TEXT NOT NULL,
                        `minViewsFilterName` TEXT NOT NULL,
                        `sortModeName` TEXT NOT NULL,
                        `videoCount` INTEGER NOT NULL,
                        `videosJson` TEXT NOT NULL,
                        `savedAtMillis` INTEGER NOT NULL,
                        `note` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "virallens_cache.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
