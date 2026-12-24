package com.makd.afinity.data.repository

import com.makd.afinity.data.database.entities.AfinitySourceDto
import com.makd.afinity.data.database.entities.DownloadDto
import com.makd.afinity.data.database.entities.ItemMetadataCacheEntity
import com.makd.afinity.data.database.entities.LastFmArtistCacheAge
import com.makd.afinity.data.database.entities.LastFmArtistCacheEntity
import com.makd.afinity.data.database.entities.LastFmPopularCacheEntity
import com.makd.afinity.data.database.entities.OfflinePlayEntity
import com.makd.afinity.data.database.entities.WikidataAwardsCacheEntity
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.download.StoredItemRemoval
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityExternalUrl
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinitySegment
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.media.AfinityTrickplayInfo
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.music.AfinityAlbum
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.server.Server
import com.makd.afinity.data.models.server.ServerAddress
import com.makd.afinity.data.models.server.ServerWithAddresses
import com.makd.afinity.data.models.server.ServerWithAddressesAndUsers
import com.makd.afinity.data.models.user.AfinityUserDataDto
import com.makd.afinity.data.models.user.User
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import org.jellyfin.sdk.model.api.UserItemDataDto

interface DatabaseRepository {

    suspend fun insertServer(server: Server)

    suspend fun updateServer(server: Server)

    suspend fun deleteServer(serverId: String)

    suspend fun getServer(serverId: String): Server?

    suspend fun getAllServers(): List<Server>

    fun getAllServersFlow(): Flow<List<Server>>

    suspend fun insertServerAddress(serverAddress: ServerAddress)

    suspend fun updateServerAddress(serverAddress: ServerAddress)

    suspend fun deleteServerAddress(addressId: UUID)

    suspend fun getServerAddresses(serverId: String): List<ServerAddress>

    suspend fun getServerAddressByUrl(serverId: String, address: String): ServerAddress?

    suspend fun getServerWithAddresses(serverId: String): ServerWithAddresses?

    suspend fun getServerWithAddressesAndUsers(serverId: String): ServerWithAddressesAndUsers?

    suspend fun insertUser(user: User)

    suspend fun updateUser(user: User)

    suspend fun deleteUser(userId: UUID)

    suspend fun getUser(userId: UUID): User?

    suspend fun getUsersForServer(serverId: String): List<User>

    suspend fun getAllUsers(): List<User>

    suspend fun insertMovie(movie: AfinityMovie, serverId: String? = null)

    suspend fun updateMovie(movie: AfinityMovie)

    suspend fun updateMovieExternalIds(
        movieId: UUID,
        serverId: String,
        providerIds: Map<String, String>?,
        externalUrls: List<AfinityExternalUrl>?,
    )

    suspend fun deleteMovie(movieId: UUID)

    suspend fun getMovie(movieId: UUID, userId: UUID): AfinityMovie?

    suspend fun getAllMovies(userId: UUID, serverId: String? = null): List<AfinityMovie>

    suspend fun searchMovies(query: String, userId: UUID): List<AfinityMovie>

    fun getMoviesFlow(userId: UUID): Flow<List<AfinityMovie>>

    suspend fun insertVideo(video: AfinityVideo, serverId: String? = null)

    suspend fun getVideo(videoId: UUID, userId: UUID): AfinityVideo?

    suspend fun getAllVideos(userId: UUID): List<AfinityVideo>

    suspend fun insertMusicVideo(musicVideo: AfinityMusicVideo, serverId: String? = null)

    suspend fun getMusicVideo(musicVideoId: UUID, userId: UUID): AfinityMusicVideo?

    suspend fun getAllMusicVideos(userId: UUID): List<AfinityMusicVideo>

    suspend fun insertBook(book: AfinityBook, serverId: String)

    suspend fun getBook(bookId: UUID, userId: UUID): AfinityBook?

    suspend fun getBooksInSeries(seriesName: String, userId: UUID): List<AfinityBook>

    suspend fun insertAudiobookPart(part: AfinityAudiobook, serverId: String)

    suspend fun getAudiobookPart(partId: UUID, userId: UUID): AfinityAudiobook?

    suspend fun recordAudiobookParts(parts: List<AfinityAudiobook>, serverId: String)

    suspend fun getAudiobookPartCount(partId: UUID, serverId: String): Int?

    suspend fun removeStoredItem(download: DownloadDto): StoredItemRemoval

    suspend fun insertShow(show: AfinityShow, serverId: String? = null)

    suspend fun updateShow(show: AfinityShow)

    suspend fun updateShowExternalIds(
        showId: UUID,
        serverId: String,
        providerIds: Map<String, String>?,
        externalUrls: List<AfinityExternalUrl>?,
        tagline: String?,
    )

    suspend fun deleteShow(showId: UUID)

    suspend fun getShow(showId: UUID, userId: UUID): AfinityShow?

    suspend fun getAllShows(userId: UUID, serverId: String? = null): List<AfinityShow>

    suspend fun searchShows(query: String, userId: UUID): List<AfinityShow>

    fun getShowsFlow(userId: UUID): Flow<List<AfinityShow>>

    suspend fun insertSeason(season: AfinitySeason, serverId: String? = null)

    suspend fun updateSeason(season: AfinitySeason)

    suspend fun updateSeasonDates(
        seasonId: UUID,
        serverId: String,
        productionYear: Int?,
        premiereDate: LocalDateTime?,
    )

    suspend fun deleteSeason(seasonId: UUID)

    suspend fun getSeason(seasonId: UUID, userId: UUID): AfinitySeason?

    suspend fun getSeasonsForShow(showId: UUID, userId: UUID): List<AfinitySeason>

    suspend fun insertEpisode(episode: AfinityEpisode, serverId: String? = null)

    suspend fun updateEpisode(episode: AfinityEpisode)

    suspend fun deleteEpisode(episodeId: UUID)

    suspend fun getEpisode(episodeId: UUID, userId: UUID): AfinityEpisode?

    suspend fun getEpisodesForSeason(seasonId: UUID, userId: UUID): List<AfinityEpisode>

    suspend fun getEpisodesForShow(showId: UUID, userId: UUID): List<AfinityEpisode>

    suspend fun getNextEpisodesToWatch(userId: UUID, limit: Int = 16): List<AfinityEpisode>

    suspend fun searchEpisodes(query: String, userId: UUID): List<AfinityEpisode>

    fun getEpisodesFlow(seasonId: UUID, userId: UUID): Flow<List<AfinityEpisode>>

    suspend fun insertSource(source: AfinitySource, itemId: UUID)

    suspend fun updateSource(source: AfinitySource)

    suspend fun deleteSource(sourceId: String)

    suspend fun getSource(sourceId: String): AfinitySource?

    suspend fun getSourcesForItem(itemId: UUID): List<AfinitySource>

    suspend fun insertMediaStream(stream: AfinityMediaStream, sourceId: String)

    suspend fun deleteMediaStream(streamId: UUID)

    suspend fun getMediaStreamsForSource(sourceId: String): List<AfinityMediaStream>

    suspend fun insertTrickplayInfo(trickplayInfo: AfinityTrickplayInfo, sourceId: String)

    suspend fun getTrickplayInfo(sourceId: String): AfinityTrickplayInfo?

    suspend fun insertSegment(segment: AfinitySegment, itemId: UUID)

    suspend fun updateSegment(segment: AfinitySegment, itemId: UUID)

    suspend fun getSegmentsForItem(itemId: UUID): List<AfinitySegment>

    suspend fun replaceSegmentsForItem(itemId: UUID, segments: List<AfinitySegment>)

    suspend fun insertUserData(userData: AfinityUserDataDto)

    suspend fun updateUserData(userData: AfinityUserDataDto)

    suspend fun patchUserDataLocally(
        itemId: UUID,
        userId: UUID,
        serverId: String,
        userData: UserItemDataDto,
    )

    suspend fun deleteUserData(userId: UUID, itemId: UUID)

    suspend fun getUserData(userId: UUID, itemId: UUID): AfinityUserDataDto?

    suspend fun getUserDataOrCreateNew(itemId: UUID, userId: UUID): AfinityUserDataDto

    suspend fun getAllUserDataToSync(userId: UUID): List<AfinityUserDataDto>

    suspend fun getAllUserDataToSync(userId: UUID, serverId: String): List<AfinityUserDataDto>

    suspend fun countUserDataToSync(): Int

    suspend fun insertOfflinePlay(itemId: UUID, userId: UUID, serverId: String, playedAt: Long)

    suspend fun getOfflinePlays(userId: UUID, serverId: String): List<OfflinePlayEntity>

    suspend fun deleteOfflinePlay(id: Long)

    fun getAllUserDataFlow(userId: UUID): Flow<List<AfinityUserDataDto>>

    suspend fun markUserDataSynced(userId: UUID, itemId: UUID)

    suspend fun markUserDataSynced(userId: UUID, itemId: UUID, serverId: String)

    suspend fun markUserDataSyncedIfUnchanged(uploaded: AfinityUserDataDto)

    suspend fun applyReportedPlaybackState(
        userId: UUID,
        itemId: UUID,
        serverId: String,
        positionTicks: Long,
        played: Boolean,
    )

    suspend fun getFavoriteMovies(userId: UUID): List<AfinityMovie>

    suspend fun getFavoriteShows(userId: UUID): List<AfinityShow>

    suspend fun getFavoriteEpisodes(userId: UUID): List<AfinityEpisode>

    fun getFavoriteMoviesFlow(userId: UUID): Flow<List<AfinityMovie>>

    fun getFavoriteShowsFlow(userId: UUID): Flow<List<AfinityShow>>

    suspend fun getRecentlyWatchedItems(userId: UUID, limit: Int = 20): List<AfinityItem>

    suspend fun getContinueWatchingMovies(userId: UUID, limit: Int = 16): List<AfinityMovie>

    suspend fun getContinueWatchingEpisodes(userId: UUID, limit: Int = 16): List<AfinityEpisode>

    fun getContinueWatchingFlow(userId: UUID): Flow<List<AfinityItem>>

    suspend fun searchAllItems(query: String, userId: UUID): List<AfinityItem>

    suspend fun clearAllData()

    suspend fun clearServerData(serverId: String)

    suspend fun clearUserData(userId: UUID)

    suspend fun insertDownload(download: DownloadDto)

    suspend fun getDownload(downloadId: UUID): DownloadDto?

    suspend fun getDownloadByItemId(itemId: UUID): DownloadDto?

    suspend fun getDownloadByItemIdScoped(
        itemId: UUID,
        serverId: String,
        userId: UUID,
    ): DownloadDto?

    fun getAllDownloadsFlow(): Flow<List<DownloadDto>>

    fun getAllDownloadsFlowScoped(serverId: String, userId: UUID): Flow<List<DownloadDto>>

    fun getDownloadsByStatusFlow(statuses: List<DownloadStatus>): Flow<List<DownloadDto>>

    fun getDownloadsByStatusFlowScoped(
        statuses: List<DownloadStatus>,
        serverId: String,
        userId: UUID,
    ): Flow<List<DownloadDto>>

    suspend fun getTotalBytesForServer(serverId: String): Long

    suspend fun getTotalBytesAllServers(): Long

    suspend fun getTotalBytesPerVolumeForServer(serverId: String): Map<String, Long>

    suspend fun getTotalBytesPerVolumeAllServers(): Map<String, Long>

    suspend fun backfillEmptyServerIds(serverId: String, userId: UUID)

    suspend fun deleteDownload(downloadId: UUID)

    suspend fun updateDownloadProgress(
        downloadId: UUID,
        progress: Float,
        bytesDownloaded: Long,
        totalBytes: Long,
        updatedAt: Long,
    )

    suspend fun getSources(itemId: UUID): List<AfinitySourceDto>

    suspend fun getItemMetadata(
        itemId: UUID,
        serverId: String,
        userId: String,
    ): ItemMetadataCacheEntity?

    suspend fun insertItemMetadata(metadata: ItemMetadataCacheEntity)

    suspend fun getWikidataAwards(subjectType: String, tmdbId: String): WikidataAwardsCacheEntity?

    suspend fun insertWikidataAwards(awards: WikidataAwardsCacheEntity)

    suspend fun getLastFmArtist(artistKey: String): LastFmArtistCacheEntity?

    suspend fun getLastFmArtistAges(artistKeys: List<String>): List<LastFmArtistCacheAge>

    suspend fun insertLastFmArtist(artist: LastFmArtistCacheEntity)

    suspend fun deleteLastFmArtistsOlderThan(cutoff: Long)

    suspend fun getLastFmPopular(
        serverId: String,
        userId: String,
        artistId: String,
    ): LastFmPopularCacheEntity?

    suspend fun insertLastFmPopular(popular: LastFmPopularCacheEntity)

    suspend fun insertMusicTrack(track: AfinityTrack, serverId: String, userId: String)

    suspend fun insertMusicAlbum(album: AfinityAlbum, serverId: String, userId: String)

    suspend fun getMusicTrack(id: UUID, serverId: String, userId: String): AfinityTrack?

    suspend fun getMusicAlbumTracks(
        albumId: UUID,
        serverId: String,
        userId: String,
    ): List<AfinityTrack>

    fun getAllMusicTracksFlow(serverId: String, userId: String): Flow<List<AfinityTrack>>

    fun getAllMusicAlbumsFlow(serverId: String, userId: String): Flow<List<AfinityAlbum>>

    fun getAllMusicTracksFlowByUser(userId: UUID): Flow<List<AfinityTrack>>

    fun getAllMusicAlbumsFlowByUser(userId: UUID): Flow<List<AfinityAlbum>>

    suspend fun getAllMusicTracksByUser(userId: UUID): List<AfinityTrack>

    suspend fun getAllMusicAlbumsByUser(userId: UUID): List<AfinityAlbum>

    suspend fun deleteMusicTrack(id: UUID, serverId: String, userId: String)

    suspend fun deleteMusicAlbum(id: UUID, serverId: String, userId: String)

    suspend fun updateMusicTrackLocalFilePath(
        id: UUID,
        serverId: String,
        userId: String,
        path: String,
    )

    suspend fun updateMusicTrackLocalImagePath(
        id: UUID,
        serverId: String,
        userId: String,
        path: String,
    )

    suspend fun updateMusicAlbumLocalImagePath(
        id: UUID,
        serverId: String,
        userId: String,
        path: String,
    )

    suspend fun updateMusicAlbumDetails(
        id: UUID,
        serverId: String,
        userId: String,
        overview: String?,
        externalUrls: List<AfinityExternalUrl>?,
    )

    suspend fun updateMusicAlbumArtistImagePath(
        id: UUID,
        serverId: String,
        userId: String,
        path: String,
    )

    suspend fun getMusicArtistImagePath(artistId: UUID, serverId: String, userId: String): String?

    suspend fun getMusicAlbum(id: UUID, serverId: String, userId: String): AfinityAlbum?

    suspend fun insertMusicLyrics(
        trackId: UUID,
        serverId: String,
        userId: String,
        lyricsJson: String,
    )

    suspend fun getMusicLyricsJson(trackId: UUID, serverId: String, userId: String): String?

    suspend fun deleteMusicLyrics(trackId: UUID, serverId: String, userId: String)

    suspend fun getCompletedAudioDownloadsByAlbum(
        albumSeriesId: String,
        serverId: String,
        userId: UUID,
    ): List<DownloadDto>
}
