package com.peachystream.iptv.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaylistProfileEntity::class,
        ChannelEntity::class,
        EpgProgramEntity::class,
        VodItemEntity::class,
        VodUserStateEntity::class,
        SeriesEpisodeEntity::class,
        SportsChannelPinEntity::class,
        HiddenCategoryEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class PeachyDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun channelDao(): ChannelDao
    abstract fun epgDao(): EpgDao
    abstract fun vodDao(): VodDao
    abstract fun vodUserStateDao(): VodUserStateDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun sportsPinDao(): SportsPinDao
    abstract fun hiddenCategoryDao(): HiddenCategoryDao

    companion object {
        @Volatile
        private var instance: PeachyDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hidden_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profileId` INTEGER NOT NULL,
                        `scope` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_hidden_categories_profileId_scope_categoryName`
                    ON `hidden_categories` (`profileId`, `scope`, `categoryName`)
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `channels` ADD COLUMN `lastWatchedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_channels_profileId_lastWatchedAt`
                    ON `channels` (`profileId`, `lastWatchedAt`)
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `vod_items` ADD COLUMN `favoritedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_vod_items_profileId_vodType_favoritedAt`
                    ON `vod_items` (`profileId`, `vodType`, `favoritedAt`)
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `channels` ADD COLUMN `catchupType` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `channels` ADD COLUMN `catchupSource` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_channels_profileId_catchupDays`
                    ON `channels` (`profileId`, `catchupDays`)
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vod_user_state` (
                        `profileId` INTEGER NOT NULL,
                        `vodType` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `favoritedAt` INTEGER NOT NULL DEFAULT 0,
                        `lastWatchedAt` INTEGER NOT NULL DEFAULT 0,
                        `resumePositionMs` INTEGER NOT NULL DEFAULT 0,
                        `durationMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`profileId`, `vodType`, `streamUrl`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `vod_user_state`
                    (`profileId`, `vodType`, `streamUrl`, `isFavorite`, `favoritedAt`, `lastWatchedAt`, `resumePositionMs`, `durationMs`)
                    SELECT `profileId`, `vodType`, `streamUrl`, `isFavorite`, `favoritedAt`, `lastWatchedAt`, `resumePositionMs`, `durationMs`
                    FROM `vod_items`
                    WHERE `profileId` > 0
                      AND `streamUrl` != ''
                      AND (`isFavorite` = 1 OR `lastWatchedAt` > 0 OR `resumePositionMs` > 0)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_vod_items_profileId_vodType_categoryName`
                    ON `vod_items` (`profileId`, `vodType`, `categoryName`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_vod_items_profileId_vodType_isFavorite_favoritedAt`
                    ON `vod_items` (`profileId`, `vodType`, `isFavorite`, `favoritedAt`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_vod_items_profileId_streamUrl`
                    ON `vod_items` (`profileId`, `streamUrl`)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PeachyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PeachyDatabase::class.java,
                    "peachystream.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
