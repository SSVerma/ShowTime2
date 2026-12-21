package com.ssverma.shared.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ssverma.shared.data.local.db.dao.AiringReminderDao
import com.ssverma.shared.data.local.db.dao.CustomListDao
import com.ssverma.shared.data.local.db.dao.CustomPosterDao
import com.ssverma.shared.data.local.db.dao.DiaryDao
import com.ssverma.shared.data.local.db.dao.EpisodeWatchHistoryDao
import com.ssverma.shared.data.local.db.dao.FavoriteDao
import com.ssverma.shared.data.local.db.dao.JoinedSecretListDao
import com.ssverma.shared.data.local.db.dao.ShowWatchProgressDao
import com.ssverma.shared.data.local.db.dao.WatchHistoryDao
import com.ssverma.shared.data.local.db.dao.WatchlistDao
import com.ssverma.shared.data.local.db.entity.AiringReminderEntity
import com.ssverma.shared.data.local.db.entity.CustomListEntity
import com.ssverma.shared.data.local.db.entity.CustomListItemEntity
import com.ssverma.shared.data.local.db.entity.CustomPosterEntity
import com.ssverma.shared.data.local.db.entity.DiaryEntryEntity
import com.ssverma.shared.data.local.db.entity.EpisodeWatchHistoryEntity
import com.ssverma.shared.data.local.db.entity.FavoriteEntity
import com.ssverma.shared.data.local.db.entity.JoinedSecretListEntity
import com.ssverma.shared.data.local.db.entity.ShowWatchProgressEntity
import com.ssverma.shared.data.local.db.entity.WatchHistoryEntity
import com.ssverma.shared.data.local.db.entity.WatchlistEntity

@Database(
    entities = [
        FavoriteEntity::class,
        WatchlistEntity::class,
        WatchHistoryEntity::class,
        CustomListEntity::class,
        CustomListItemEntity::class,
        EpisodeWatchHistoryEntity::class,
        ShowWatchProgressEntity::class,
        DiaryEntryEntity::class,
        AiringReminderEntity::class,
        JoinedSecretListEntity::class,
        CustomPosterEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class ShowTimeDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun customListDao(): CustomListDao
    abstract fun episodeWatchHistoryDao(): EpisodeWatchHistoryDao
    abstract fun showWatchProgressDao(): ShowWatchProgressDao
    abstract fun diaryDao(): DiaryDao
    abstract fun airingReminderDao(): AiringReminderDao
    abstract fun joinedSecretListDao(): JoinedSecretListDao
    abstract fun customPosterDao(): CustomPosterDao

    companion object {
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_posters` (
                        `mediaId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `posterImageUrl` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaId`, `mediaType`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}

