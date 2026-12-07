package com.makd.afinity.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.makd.afinity.data.database.dao.AbsDownloadDao
import com.makd.afinity.data.database.dao.AudibleRatingDao
import com.makd.afinity.data.database.dao.AudiobookshelfDao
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
import com.makd.afinity.data.database.dao.JellyseerrDao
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
import com.makd.afinity.data.database.entities.AbsDownloadEntity
import com.makd.afinity.data.database.entities.AfinityAudiobookPartDto
import com.makd.afinity.data.database.entities.AfinityBookDto
import com.makd.afinity.data.database.entities.AfinityEpisodeDto
import com.makd.afinity.data.database.entities.AfinityMediaStreamDto
import com.makd.afinity.data.database.entities.AfinityMovieDto
import com.makd.afinity.data.database.entities.AfinityMusicVideoDto
import com.makd.afinity.data.database.entities.AfinitySeasonDto
import com.makd.afinity.data.database.entities.AfinitySegmentDto
import com.makd.afinity.data.database.entities.AfinityShowDto
import com.makd.afinity.data.database.entities.AfinitySourceDto
import com.makd.afinity.data.database.entities.AfinityTrickplayInfoDto
import com.makd.afinity.data.database.entities.AfinityVideoDto
import com.makd.afinity.data.database.entities.AudibleRatingEntity
import com.makd.afinity.data.database.entities.AudiobookshelfAddressEntity
import com.makd.afinity.data.database.entities.AudiobookshelfBookmarkEntity
import com.makd.afinity.data.database.entities.AudiobookshelfConfigEntity
import com.makd.afinity.data.database.entities.AudiobookshelfEpisodeEntity
import com.makd.afinity.data.database.entities.AudiobookshelfItemEntity
import com.makd.afinity.data.database.entities.AudiobookshelfLibraryEntity
import com.makd.afinity.data.database.entities.AudiobookshelfProgressEntity
import com.makd.afinity.data.database.entities.BookAnnotationEntity
import com.makd.afinity.data.database.entities.CustomHomeSectionEntity
import com.makd.afinity.data.database.entities.DeletedItemEntity
import com.makd.afinity.data.database.entities.DownloadDto
import com.makd.afinity.data.database.entities.GenreCacheEntity
import com.makd.afinity.data.database.entities.GenreMovieCacheEntity
import com.makd.afinity.data.database.entities.GenreShowCacheEntity
import com.makd.afinity.data.database.entities.HomeCacheEntity
import com.makd.afinity.data.database.entities.HomeLayoutPreferenceEntity
import com.makd.afinity.data.database.entities.ItemMetadataCacheEntity
import com.makd.afinity.data.database.entities.JellyfinStatsCacheEntity
import com.makd.afinity.data.database.entities.JellyseerrAddressEntity
import com.makd.afinity.data.database.entities.JellyseerrConfigEntity
import com.makd.afinity.data.database.entities.JellyseerrDiscoverFilterEntity
import com.makd.afinity.data.database.entities.JellyseerrRequestEntity
import com.makd.afinity.data.database.entities.LastFmArtistCacheEntity
import com.makd.afinity.data.database.entities.LastFmPopularCacheEntity
import com.makd.afinity.data.database.entities.MusicAlbumEntity
import com.makd.afinity.data.database.entities.MusicLyricsEntity
import com.makd.afinity.data.database.entities.MusicQueueEntity
import com.makd.afinity.data.database.entities.MusicQueueOriginalEntity
import com.makd.afinity.data.database.entities.MusicTrackEntity
import com.makd.afinity.data.database.entities.OfflinePlayEntity
import com.makd.afinity.data.database.entities.PersonSectionCacheEntity
import com.makd.afinity.data.database.entities.PlayHistoryEntity
import com.makd.afinity.data.database.entities.PlayedItemEntity
import com.makd.afinity.data.database.entities.SeerrArtworkEntity
import com.makd.afinity.data.database.entities.ServerStorageCacheEntity
import com.makd.afinity.data.database.entities.ShowGenreCacheEntity
import com.makd.afinity.data.database.entities.TopPeopleCacheEntity
import com.makd.afinity.data.database.entities.WikidataAwardsCacheEntity
import com.makd.afinity.data.database.entities.WikidataFranchiseEntityEntity
import com.makd.afinity.data.database.entities.WikidataFranchiseTitleEntity
import com.makd.afinity.data.database.entities.YearEstimateEntity
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.server.ServerAddress
import com.makd.afinity.data.models.server.ServerAddressMemory
import com.makd.afinity.data.models.user.AfinityUserDataDto
import com.makd.afinity.data.models.user.User

const val AFINITY_DB_VERSION = 96

@Database(
    entities =
        [
            Server::class,
            ServerAddress::class,
            ServerAddressMemory::class,
            User::class,
            GenreCacheEntity::class,
            GenreMovieCacheEntity::class,
            ShowGenreCacheEntity::class,
            GenreShowCacheEntity::class,
            TopPeopleCacheEntity::class,
            PersonSectionCacheEntity::class,
            AfinityMovieDto::class,
            AfinityShowDto::class,
            AfinitySeasonDto::class,
            AfinityEpisodeDto::class,
            AfinitySourceDto::class,
            AfinityMediaStreamDto::class,
            AfinityTrickplayInfoDto::class,
            AfinitySegmentDto::class,
            AfinityUserDataDto::class,
            DownloadDto::class,
            JellyseerrRequestEntity::class,
            JellyseerrConfigEntity::class,
            AudiobookshelfConfigEntity::class,
            AudiobookshelfLibraryEntity::class,
            AudiobookshelfItemEntity::class,
            AudiobookshelfEpisodeEntity::class,
            AudiobookshelfProgressEntity::class,
            AudiobookshelfBookmarkEntity::class,
            ItemMetadataCacheEntity::class,
            JellyseerrAddressEntity::class,
            AudiobookshelfAddressEntity::class,
            JellyfinStatsCacheEntity::class,
            AbsDownloadEntity::class,
            AudibleRatingEntity::class,
            MusicQueueEntity::class,
            MusicQueueOriginalEntity::class,
            MusicTrackEntity::class,
            MusicAlbumEntity::class,
            MusicLyricsEntity::class,
            HomeCacheEntity::class,
            JellyseerrDiscoverFilterEntity::class,
            CustomHomeSectionEntity::class,
            HomeLayoutPreferenceEntity::class,
            DeletedItemEntity::class,
            ServerStorageCacheEntity::class,
            WikidataAwardsCacheEntity::class,
            WikidataFranchiseTitleEntity::class,
            WikidataFranchiseEntityEntity::class,
            LastFmArtistCacheEntity::class,
            LastFmPopularCacheEntity::class,
            SeerrArtworkEntity::class,
            OfflinePlayEntity::class,
            BookAnnotationEntity::class,
            AfinityVideoDto::class,
            AfinityMusicVideoDto::class,
            AfinityBookDto::class,
            AfinityAudiobookPartDto::class,
            PlayHistoryEntity::class,
            PlayedItemEntity::class,
            YearEstimateEntity::class,
        ],
    version = AFINITY_DB_VERSION,
    exportSchema = true,
)
@TypeConverters(AfinityTypeConverters::class)
abstract class AfinityDatabase : RoomDatabase() {

    abstract fun serverDao(): ServerDao

    abstract fun serverAddressDao(): ServerAddressDao

    abstract fun serverAddressMemoryDao(): ServerAddressMemoryDao

    abstract fun userDao(): UserDao

    abstract fun movieDao(): MovieDao

    abstract fun showDao(): ShowDao

    abstract fun seasonDao(): SeasonDao

    abstract fun episodeDao(): EpisodeDao

    abstract fun sourceDao(): SourceDao

    abstract fun mediaStreamDao(): MediaStreamDao

    abstract fun userDataDao(): UserDataDao

    abstract fun serverDatabaseDao(): ServerDatabaseDao

    abstract fun genreCacheDao(): GenreCacheDao

    abstract fun topPeopleDao(): TopPeopleDao

    abstract fun personSectionDao(): PersonSectionDao

    abstract fun jellyseerrDao(): JellyseerrDao

    abstract fun audiobookshelfDao(): AudiobookshelfDao

    abstract fun itemMetadataCacheDao(): ItemMetadataCacheDao

    abstract fun jellyfinStatsDao(): JellyfinStatsDao

    abstract fun serverStorageDao(): ServerStorageDao

    abstract fun absDownloadDao(): AbsDownloadDao

    abstract fun audibleRatingDao(): AudibleRatingDao

    abstract fun musicQueueDao(): MusicQueueDao

    abstract fun musicTrackDao(): MusicTrackDao

    abstract fun musicAlbumDao(): MusicAlbumDao

    abstract fun musicLyricsDao(): MusicLyricsDao

    abstract fun homeCacheDao(): HomeCacheDao

    abstract fun customHomeSectionDao(): CustomHomeSectionDao

    abstract fun homeLayoutPreferenceDao(): HomeLayoutPreferenceDao

    abstract fun wikidataAwardsDao(): WikidataAwardsDao

    abstract fun wikidataFranchiseDao(): WikidataFranchiseDao

    abstract fun lastFmArtistDao(): LastFmArtistDao

    abstract fun deletedItemDao(): DeletedItemDao

    abstract fun offlinePlayDao(): OfflinePlayDao

    abstract fun bookAnnotationDao(): BookAnnotationDao

    abstract fun videoDao(): VideoDao

    abstract fun bookDao(): BookDao

    abstract fun playHistoryDao(): PlayHistoryDao
}
