package com.catflix.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WatchlistEntity::class,
        PlaybackHistoryEntity::class,
        TopTenEntity::class,
        DownloadAuthContextEntity::class,
        LiveChannelEntity::class,
        LiveStreamEntity::class,
        EpgProgramEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun topTenDao(): TopTenDao
    abstract fun downloadAuthContextDao(): DownloadAuthContextDao
    abstract fun liveDao(): LiveDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playback_history ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE playback_history ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE playback_history ADD COLUMN clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE watchlist ADD COLUMN isDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE watchlist ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE watchlist ADD COLUMN clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_channel` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `logoUrl` TEXT,
                        `groupName` TEXT,
                        `playable` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_channel_displayName` ON `live_channel` (`displayName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_channel_groupName` ON `live_channel` (`groupName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_stream` (
                        `channelId` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `referer` TEXT,
                        `userAgent` TEXT,
                        `keyId` TEXT,
                        `key` TEXT,
                        `quality` TEXT,
                        `label` TEXT,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`channelId`, `url`),
                        FOREIGN KEY(`channelId`) REFERENCES `live_channel`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_stream_channelId` ON `live_stream` (`channelId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_program` (
                        `channelId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `category` TEXT,
                        `startMillis` INTEGER NOT NULL,
                        `stopMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`channelId`, `startMillis`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_program_startMillis` ON `live_program` (`startMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_program_stopMillis` ON `live_program` (`stopMillis`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "euthopiar_database"
                )
                .addMigrations(MIGRATION_7_8, MIGRATION_8_9)
                .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6)
                .build()
                .also { instance = it }
            }
        }
    }
}
