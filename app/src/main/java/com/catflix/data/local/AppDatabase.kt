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
        EpgProgramEntity::class,
        LiveSourceEntity::class,
        MediaArtOverrideEntity::class,
        DroppedMediaEntity::class,
        TrackingPendingActionEntity::class
    ],
    version = 17,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun topTenDao(): TopTenDao
    abstract fun downloadAuthContextDao(): DownloadAuthContextDao
    abstract fun liveDao(): LiveDao
    abstract fun liveSourceDao(): LiveSourceDao
    abstract fun mediaArtOverrideDao(): MediaArtOverrideDao
    abstract fun droppedMediaDao(): DroppedMediaDao
    abstract fun trackingPendingActionDao(): TrackingPendingActionDao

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

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_source` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `catalogUrl` TEXT,
                        `tablesUrl` TEXT,
                        `playlistUrl` TEXT,
                        `guideUrl` TEXT,
                        `guideFormat` TEXT,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        `lastRefreshAt` INTEGER NOT NULL DEFAULT 0,
                        `lastError` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_live_source_sortOrder` ON `live_source` (`sortOrder`)")

                // Saimo e a playlist IPTV Brasil já vêm prontas; as duas podem
                // ser desligadas, editadas ou apagadas como qualquer outra.
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `live_source`
                        (`id`, `name`, `kind`, `catalogUrl`, `tablesUrl`, `guideUrl`,
                         `guideFormat`, `enabled`, `sortOrder`, `lastRefreshAt`)
                    VALUES
                        ('saimo', 'Saimo', 'SAIMO',
                         'https://canais-saimo.pages.dev/catalogo.txt',
                         'https://canais-saimo.pages.dev/guia.txt',
                         'https://canais-saimo.pages.dev/epg.json',
                         'JSON', 1, 0, $now),
                        ('saimo-mix-canais', 'Saimo - Mix Canais', 'SAIMO',
                         'https://mix-canais.pages.dev/catalogo.txt',
                         NULL, NULL,
                         'JSON', 1, 1, $now),
                        ('saimo-mix-filmes', 'Saimo - Mix Filmes & Séries', 'SAIMO',
                         'https://mix-filmes.pages.dev/catalogo.txt',
                         NULL, NULL,
                         'JSON', 1, 2, $now)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `live_source`
                        (`id`, `name`, `kind`, `playlistUrl`, `guideUrl`, `guideFormat`,
                         `enabled`, `sortOrder`, `lastRefreshAt`)
                    VALUES
                        ('iptv-brasil', 'IPTV Brasil', 'M3U',
                         'https://github.com/iptv-com/iptv/raw/refs/heads/main/lists/brazil.m3u',
                         'https://iptv-epg.org/files/epg-br.xml.gz',
                         'XMLTV', 1, 1, $now)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_art_override` (
                        `mediaId` TEXT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `backdropUrl` TEXT,
                        `isDeleted` INTEGER NOT NULL DEFAULT 0,
                        `isDirty` INTEGER NOT NULL DEFAULT 1,
                        `clientUpdatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`mediaId`, `profileId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_art_override_profileId_clientUpdatedAtMs` ON `media_art_override` (`profileId`, `clientUpdatedAtMs`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                val guideOpenEpg = "https://www.open-epg.com/files/brazil.xml.gz"

                // Ramys / Iptv-Brasil-2027 Playlists
                val ramysPlaylists = listOf(
                    "ramys-canais" to ("Ramys - Canais" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Canais.m3u8"),
                    "ramys-br01" to ("Ramys - Canais BR 01" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR01.m3u8"),
                    "ramys-br02" to ("Ramys - Canais BR 02" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR02.m3u8"),
                    "ramys-br03" to ("Ramys - Canais BR 03" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR03.m3u8"),
                    "ramys-br04" to ("Ramys - Canais BR 04" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR04.m3u8"),
                    "ramys-so-canais" to ("Ramys - Só Canais" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/S%C3%B3-Canais.m3u8"),
                    "ramys-so-canais-2" to ("Ramys - Só Canais 2" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/S%C3%B3-Canais%20(2).m3u8"),
                    "ramys-filmes-series" to ("Ramys - Filmes & Séries" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Filmes-Series.m3u8"),
                    "ramys-filmes-series-2" to ("Ramys - Filmes & Séries 2" to "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Filmes-Series-2.m3u8")
                )

                var order = 2
                for ((id, pair) in ramysPlaylists) {
                    val (name, url) = pair
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO `live_source`
                            (`id`, `name`, `kind`, `playlistUrl`, `guideUrl`, `guideFormat`,
                             `enabled`, `sortOrder`, `lastRefreshAt`)
                        VALUES
                            ('$id', '$name', 'M3U', '$url', '$guideOpenEpg', 'XMLTV', 1, $order, $now)
                        """.trimIndent()
                    )
                    order++
                }

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `live_source`
                        (`id`, `name`, `kind`, `playlistUrl`, `guideUrl`, `guideFormat`,
                         `enabled`, `sortOrder`, `lastRefreshAt`)
                    VALUES
                        ('free-epg-de', 'Free-EPG DE Brasil', 'M3U',
                         'https://free-epg.de/api/playlists/br.m3u',
                         'https://free-epg.de/api/epg/br.xml.gz',
                         'XMLTV', 1, $order, $now)
                    """.trimIndent()
                )
                order++

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `live_source`
                        (`id`, `name`, `kind`, `guideUrl`, `guideFormat`,
                         `enabled`, `sortOrder`, `lastRefreshAt`)
                    VALUES
                        ('iptv-epg-org', 'IPTV-EPG Org Brasil', 'GUIDE',
                         'https://iptv-epg.org/files/epg-br.xml',
                         'XMLTV', 1, $order, $now)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                val saimoMixSources = listOf(
                    "saimo-mix-canais" to ("Saimo - Mix Canais" to "https://mix-canais.pages.dev/catalogo.txt"),
                    "saimo-mix-filmes" to ("Saimo - Mix Filmes & Séries" to "https://mix-filmes.pages.dev/catalogo.txt")
                )
                var order = 1
                for ((id, pair) in saimoMixSources) {
                    val (name, url) = pair
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO `live_source`
                            (`id`, `name`, `kind`, `catalogUrl`, `guideFormat`,
                             `enabled`, `sortOrder`, `lastRefreshAt`)
                        VALUES
                            ('$id', '$name', 'SAIMO', '$url', 'JSON', 1, $order, $now)
                        """.trimIndent()
                    )
                    order++
                }
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dropped_media` (
                        `mediaId` TEXT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `isDropped` INTEGER NOT NULL DEFAULT 1,
                        `isDirty` INTEGER NOT NULL DEFAULT 1,
                        `isDeleted` INTEGER NOT NULL DEFAULT 0,
                        `clientUpdatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`mediaId`, `profileId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dropped_media_profileId_clientUpdatedAtMs` ON `dropped_media` (`profileId`, `clientUpdatedAtMs`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM live_source WHERE id IN ('saimo', 'saimo-mix-canais', 'saimo-mix-filmes')")
                db.execSQL("UPDATE live_source SET playlistUrl = REPLACE(playlistUrl, '/main/', '/master/') WHERE id LIKE 'ramys-%'")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_watchlist_profileId_isDeleted ON watchlist (profileId, isDeleted)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_watchlist_profileId_isDirty ON watchlist (profileId, isDirty)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_history_profileId_isDeleted ON playback_history (profileId, isDeleted)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_history_profileId_isDirty ON playback_history (profileId, isDirty)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playback_history_profileId_clientUpdatedAtMs ON playback_history (profileId, clientUpdatedAtMs)")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tracking_pending_actions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `provider` TEXT,
                        `action` TEXT NOT NULL,
                        `itemKey` TEXT NOT NULL,
                        `mediaKind` TEXT NOT NULL,
                        `tmdbId` INTEGER,
                        `imdbId` TEXT,
                        `title` TEXT,
                        `posterUrl` TEXT,
                        `year` INTEGER,
                        `season` INTEGER,
                        `episode` INTEGER,
                        `favorite` INTEGER,
                        `watched` INTEGER,
                        `progress` REAL,
                        `durationMs` INTEGER,
                        `scrobbleKind` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL DEFAULT 0,
                        `lastError` TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracking_pending_actions_itemKey` ON `tracking_pending_actions` (`itemKey`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "euthopiar_database"
                )
                .addMigrations(MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
                .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6)
                .build()
                .also { instance = it }
            }
        }
    }
}
