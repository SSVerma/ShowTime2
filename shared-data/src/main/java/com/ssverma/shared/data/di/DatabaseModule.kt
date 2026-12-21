package com.ssverma.shared.data.di

import android.content.Context
import com.ssverma.core.storage.StorageClient
import com.ssverma.core.storage.db.DatabaseConfig
import com.ssverma.shared.data.local.db.ShowTimeDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideShowTimeDatabase(
        @ApplicationContext context: Context,
        storageClient: StorageClient
    ): ShowTimeDatabase {
        return storageClient.createDatabase(
            context = context,
            config = DatabaseConfig(
                databaseName = "showtime_database",
                databaseClass = ShowTimeDatabase::class.java,
                migrations = listOf(ShowTimeDatabase.MIGRATION_12_13)
            )
        )
    }

    @Provides
    @Singleton
    fun provideFavoriteDao(database: ShowTimeDatabase): FavoriteDao {
        return database.favoriteDao()
    }

    @Provides
    @Singleton
    fun provideWatchlistDao(database: ShowTimeDatabase): WatchlistDao {
        return database.watchlistDao()
    }

    @Provides
    @Singleton
    fun provideWatchHistoryDao(database: ShowTimeDatabase): WatchHistoryDao {
        return database.watchHistoryDao()
    }

    @Provides
    @Singleton
    fun provideCustomListDao(database: ShowTimeDatabase): CustomListDao {
        return database.customListDao()
    }

    @Provides
    @Singleton
    fun provideEpisodeWatchHistoryDao(database: ShowTimeDatabase): EpisodeWatchHistoryDao {
        return database.episodeWatchHistoryDao()
    }

    @Provides
    @Singleton
    fun provideShowWatchProgressDao(database: ShowTimeDatabase): ShowWatchProgressDao {
        return database.showWatchProgressDao()
    }

    @Provides
    @Singleton
    fun provideDiaryDao(database: ShowTimeDatabase): DiaryDao {
        return database.diaryDao()
    }

    @Provides
    @Singleton
    fun provideAiringReminderDao(database: ShowTimeDatabase): AiringReminderDao {
        return database.airingReminderDao()
    }

    @Provides
    @Singleton
    fun provideJoinedSecretListDao(database: ShowTimeDatabase): JoinedSecretListDao {
        return database.joinedSecretListDao()
    }

    @Provides
    @Singleton
    fun provideCustomPosterDao(database: ShowTimeDatabase): CustomPosterDao {
        return database.customPosterDao()
    }
}
