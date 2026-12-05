package com.makd.afinity.di

import android.content.Context
import androidx.room.Room
import com.makd.afinity.data.database.AfinityDatabase
import com.makd.afinity.data.database.DatabaseMigrations
import com.makd.afinity.data.database.dao.BookAnnotationDao
import com.makd.afinity.data.database.dao.BookDao
import com.makd.afinity.data.database.dao.CustomHomeSectionDao
import com.makd.afinity.data.database.dao.DeletedItemDao
import com.makd.afinity.data.database.dao.EpisodeDao
import com.makd.afinity.data.database.dao.GenreCacheDao
import com.makd.afinity.data.database.dao.HomeCacheDao
import com.makd.afinity.data.database.dao.HomeLayoutPreferenceDao
import com.makd.afinity.data.database.dao.ItemMetadataCacheDao
import com.makd.afinity.data.database.dao.JellyfinStatsDao
import com.makd.afinity.data.database.dao.LastFmArtistDao
import com.makd.afinity.data.database.dao.MediaStreamDao
import com.makd.afinity.data.database.dao.MovieDao
import com.makd.afinity.data.database.dao.MusicAlbumDao
import com.makd.afinity.data.database.dao.MusicLyricsDao
import com.makd.afinity.data.database.dao.MusicQueueDao
import com.makd.afinity.data.database.dao.MusicTrackDao
import com.makd.afinity.data.database.dao.OfflinePlayDao
import com.makd.afinity.data.database.dao.PersonSectionDao
import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.database.dao.SeasonDao
import com.makd.afinity.data.database.dao.ServerAddressDao
import com.makd.afinity.data.database.dao.ServerAddressMemoryDao
import com.makd.afinity.data.database.dao.ServerDao
import com.makd.afinity.data.database.dao.ServerDatabaseDao
import com.makd.afinity.data.database.dao.ServerStorageDao
import com.makd.afinity.data.database.dao.ShowDao
import com.makd.afinity.data.database.dao.SourceDao
import com.makd.afinity.data.database.dao.TopPeopleDao
import com.makd.afinity.data.database.dao.UserDao
import com.makd.afinity.data.database.dao.UserDataDao
import com.makd.afinity.data.database.dao.VideoDao
import com.makd.afinity.data.database.dao.WikidataAwardsDao
import com.makd.afinity.data.database.dao.WikidataFranchiseDao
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
    fun provideAfinityDatabase(@ApplicationContext context: Context): AfinityDatabase {
        return Room.databaseBuilder(
                context.applicationContext,
                AfinityDatabase::class.java,
                "afinity_database",
            )
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .build()
    }

    @Provides
    fun provideServerDao(database: AfinityDatabase): ServerDao {
        return database.serverDao()
    }

    @Provides
    fun provideServerAddressDao(database: AfinityDatabase): ServerAddressDao {
        return database.serverAddressDao()
    }

    @Provides
    fun provideServerAddressMemoryDao(database: AfinityDatabase): ServerAddressMemoryDao {
        return database.serverAddressMemoryDao()
    }

    @Provides
    fun provideUserDao(database: AfinityDatabase): UserDao {
        return database.userDao()
    }

    @Provides
    fun provideMovieDao(database: AfinityDatabase): MovieDao {
        return database.movieDao()
    }

    @Provides
    fun provideShowDao(database: AfinityDatabase): ShowDao {
        return database.showDao()
    }

    @Provides
    fun provideSeasonDao(database: AfinityDatabase): SeasonDao {
        return database.seasonDao()
    }

    @Provides
    fun provideEpisodeDao(database: AfinityDatabase): EpisodeDao {
        return database.episodeDao()
    }

    @Provides
    fun provideSourceDao(database: AfinityDatabase): SourceDao {
        return database.sourceDao()
    }

    @Provides
    fun provideMediaStreamDao(database: AfinityDatabase): MediaStreamDao {
        return database.mediaStreamDao()
    }

    @Provides
    fun provideUserDataDao(database: AfinityDatabase): UserDataDao {
        return database.userDataDao()
    }

    @Provides
    fun provideServerDatabaseDao(database: AfinityDatabase): ServerDatabaseDao {
        return database.serverDatabaseDao()
    }

    @Provides
    fun provideItemMetadataCacheDao(database: AfinityDatabase): ItemMetadataCacheDao {
        return database.itemMetadataCacheDao()
    }

    @Provides
    fun provideWikidataAwardsDao(database: AfinityDatabase): WikidataAwardsDao {
        return database.wikidataAwardsDao()
    }

    @Provides
    fun provideWikidataFranchiseDao(database: AfinityDatabase): WikidataFranchiseDao {
        return database.wikidataFranchiseDao()
    }

    @Provides
    fun provideLastFmArtistDao(database: AfinityDatabase): LastFmArtistDao {
        return database.lastFmArtistDao()
    }

    @Provides
    fun provideJellyfinStatsDao(database: AfinityDatabase): JellyfinStatsDao {
        return database.jellyfinStatsDao()
    }

    @Provides
    fun provideServerStorageDao(database: AfinityDatabase): ServerStorageDao {
        return database.serverStorageDao()
    }

    @Provides
    fun provideGenreCacheDao(database: AfinityDatabase): GenreCacheDao {
        return database.genreCacheDao()
    }

    @Provides
    fun provideTopPeopleDao(database: AfinityDatabase): TopPeopleDao {
        return database.topPeopleDao()
    }

    @Provides
    fun providePersonSectionDao(database: AfinityDatabase): PersonSectionDao {
        return database.personSectionDao()
    }

    @Provides
    fun provideMusicQueueDao(database: AfinityDatabase): MusicQueueDao {
        return database.musicQueueDao()
    }

    @Provides
    fun provideMusicTrackDao(database: AfinityDatabase): MusicTrackDao {
        return database.musicTrackDao()
    }

    @Provides
    fun provideMusicAlbumDao(database: AfinityDatabase): MusicAlbumDao {
        return database.musicAlbumDao()
    }

    @Provides
    fun provideMusicLyricsDao(database: AfinityDatabase): MusicLyricsDao {
        return database.musicLyricsDao()
    }

    @Provides
    fun provideOfflinePlayDao(database: AfinityDatabase): OfflinePlayDao {
        return database.offlinePlayDao()
    }

    @Provides
    fun providePlayHistoryDao(database: AfinityDatabase): PlayHistoryDao {
        return database.playHistoryDao()
    }

    @Provides
    fun provideBookAnnotationDao(database: AfinityDatabase): BookAnnotationDao {
        return database.bookAnnotationDao()
    }

    @Provides
    fun provideVideoDao(database: AfinityDatabase): VideoDao {
        return database.videoDao()
    }

    @Provides
    fun provideBookDao(database: AfinityDatabase): BookDao {
        return database.bookDao()
    }

    @Provides
    fun provideHomeCacheDao(database: AfinityDatabase): HomeCacheDao {
        return database.homeCacheDao()
    }

    @Provides
    fun provideCustomHomeSectionDao(database: AfinityDatabase): CustomHomeSectionDao {
        return database.customHomeSectionDao()
    }

    @Provides
    fun provideHomeLayoutPreferenceDao(database: AfinityDatabase): HomeLayoutPreferenceDao {
        return database.homeLayoutPreferenceDao()
    }

    @Provides
    fun provideDeletedItemDao(database: AfinityDatabase): DeletedItemDao {
        return database.deletedItemDao()
    }
}
