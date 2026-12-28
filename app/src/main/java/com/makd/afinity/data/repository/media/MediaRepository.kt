package com.makd.afinity.data.repository.media

import androidx.paging.PagingData
import androidx.paging.PagingSource
import com.makd.afinity.data.models.GenreCount
import com.makd.afinity.data.models.GenreType
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.mdblist.MdbListRatingsResult
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityStudio
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.ContinueWatchingOrder
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryIndexEntry
import com.makd.afinity.data.models.media.PersonRoleFilter
import com.makd.afinity.data.models.media.ThemeSongLookup
import com.makd.afinity.data.models.music.AfinityPlaylistContents
import com.makd.afinity.data.models.omdb.OmdbApiResult
import com.makd.afinity.data.repository.FieldSets
import java.io.File
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.ParentalRating
import org.jellyfin.sdk.model.api.UserItemDataDto

interface MediaRepository {

    fun getBaseUrl(): String

    fun getImageBase(): String

    val libraries: Flow<List<AfinityCollection>>
    val hasLiveTvLibrary: Flow<Boolean?>
    val continueWatching: Flow<List<AfinityItem>>
    val continueReading: Flow<List<AfinityBook>>
    val nextUp: Flow<List<AfinityEpisode>>
    val continueWatchingOrder: Flow<ContinueWatchingOrder>

    suspend fun getSeriesPlayedAt(refresh: Boolean): Map<UUID, LocalDateTime>

    suspend fun getShowKey(seriesId: UUID): UUID?

    suspend fun getShowLastPlayed(seriesId: UUID): LocalDateTime?

    suspend fun findPersonImage(name: String): AfinityPersonImage?

    suspend fun seedHasLiveTvLibrary()

    fun getNextUpFlow(): Flow<List<AfinityEpisode>>

    suspend fun invalidateContinueWatchingCache()

    suspend fun invalidateContinueReadingCache()

    val continueListening: Flow<List<AfinityAudiobook>>

    suspend fun invalidateContinueListeningCache()

    suspend fun invalidateNextUpCache()

    suspend fun invalidateAllCaches()

    fun clearPlaybackCaches()

    fun patchItemImages(updatedItem: AfinityItem)

    fun removeItemFromCache(itemId: String)

    suspend fun invalidateItemCache(itemId: UUID)

    suspend fun refreshItemUserData(itemId: UUID, fields: List<ItemFields>? = null): AfinityItem?

    suspend fun getLibraries(): List<AfinityCollection>

    suspend fun getLibrariesResult(): Result<List<AfinityCollection>> =
        Result.success(getLibraries())

    suspend fun restoreCachedLibraries(): List<AfinityCollection>? = null

    suspend fun getLatestMediaResult(
        parentId: UUID? = null,
        limit: Int = 16,
        fields: List<ItemFields>? = null,
        groupItems: Boolean = true,
        includeItemTypes: List<BaseItemKind>? = null,
    ): Result<List<AfinityItem>>

    suspend fun getLatestDtosResult(
        parentId: UUID? = null,
        limit: Int = 16,
        fields: List<ItemFields>? = null,
        groupItems: Boolean = true,
        includeItemTypes: List<BaseItemKind>? = null,
    ): Result<List<BaseItemDto>>

    suspend fun getContinueWatching(
        limit: Int = 16,
        fields: List<ItemFields>? = null,
    ): List<AfinityItem>

    suspend fun getItems(
        parentId: UUID? = null,
        collectionTypes: List<CollectionType> = emptyList(),
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        includeItemTypes: List<String> = emptyList(),
        nameStartsWith: String? = null,
        fields: List<ItemFields>? = null,
        imageTypes: List<String> = emptyList(),
        recursive: Boolean? = null,
        criteria: ItemFilterCriteria = ItemFilterCriteria(),
        enableTotalRecordCount: Boolean = false,
        enableImageTypes: List<String> = emptyList(),
        mediaTypes: List<MediaType> = emptyList(),
    ): BaseItemDtoQueryResult

    suspend fun getItemsResult(
        parentId: UUID? = null,
        collectionTypes: List<CollectionType> = emptyList(),
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        includeItemTypes: List<String> = emptyList(),
        nameStartsWith: String? = null,
        fields: List<ItemFields>? = null,
        imageTypes: List<String> = emptyList(),
        recursive: Boolean? = null,
        criteria: ItemFilterCriteria = ItemFilterCriteria(),
        enableTotalRecordCount: Boolean = false,
        enableImageTypes: List<String> = emptyList(),
        enableImages: Boolean = true,
        enableUserData: Boolean = true,
        nameLessThan: String? = null,
        mediaTypes: List<MediaType> = emptyList(),
    ): Result<BaseItemDtoQueryResult>

    suspend fun getAudiobooksResult(
        parentId: UUID?,
        fields: List<ItemFields>? = FieldSets.AUDIOBOOK_GRID,
        criteria: ItemFilterCriteria = ItemFilterCriteria(),
    ): Result<List<AfinityAudiobook>>

    suspend fun getItem(itemId: UUID, fields: List<ItemFields>? = null): BaseItemDto?

    suspend fun getItemResult(
        itemId: UUID,
        fields: List<ItemFields>? = null,
    ): Result<BaseItemDto?>

    suspend fun getItemDetail(itemId: UUID): BaseItemDto?

    suspend fun getPlaylistItems(
        playlistId: UUID,
        fields: List<ItemFields>? = null,
    ): List<BaseItemDto>

    suspend fun getPlaylistEntries(
        playlistId: UUID,
        fields: List<ItemFields>? = null,
    ): AfinityPlaylistContents

    suspend fun movePlaylistItem(
        playlistId: UUID,
        playlistItemId: String,
        newIndex: Int,
    ): Boolean

    suspend fun getItemById(itemId: UUID): AfinityItem?

    suspend fun getItemsByIds(ids: List<UUID>, fields: List<ItemFields>? = null): List<AfinityItem>

    suspend fun getItemsByIdsResult(
        ids: List<UUID>,
        fields: List<ItemFields>?,
        enableUserData: Boolean = false,
    ): Result<List<BaseItemDto>>

    suspend fun getRecentlyPlayedPageResult(
        itemTypes: List<BaseItemKind>,
        fields: List<ItemFields>?,
        startIndex: Int,
        limit: Int,
    ): Result<List<BaseItemDto>>

    suspend fun getOwnersByIds(
        ids: List<UUID>,
        fields: List<ItemFields>? = null,
    ): List<AfinityUserDataOwner>

    suspend fun getLibraryIndexResult(itemType: BaseItemKind): Result<List<LibraryIndexEntry>>

    suspend fun getCollectionTmdbIdsResult(): Result<Set<String>>

    suspend fun getEpisodesPremieringResult(
        from: LocalDateTime,
        to: LocalDateTime,
    ): Result<List<AfinityEpisode>>

    suspend fun getMoviesPremieredSinceResult(since: LocalDateTime): Result<List<AfinityMovie>>

    suspend fun getUserDataByIds(ids: List<UUID>): List<UserItemDataDto>

    suspend fun getIntros(itemId: UUID): List<AfinityItem>

    suspend fun getAdditionalParts(itemId: UUID): List<AfinityItem>

    suspend fun getSimilarItems(
        itemId: UUID,
        limit: Int = 12,
        fields: List<ItemFields>? = null,
    ): List<AfinityItem>

    suspend fun getRelatedItems(
        excludeItemId: UUID,
        personId: UUID? = null,
        genre: String? = null,
        limit: Int = 12,
        excludeProviderIds: Map<String, String>? = null,
    ): List<AfinityItem>

    suspend fun getMovies(
        parentId: UUID? = null,
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        isPlayed: Boolean? = null,
        isFavorite: Boolean? = null,
        isLiked: Boolean? = null,
        fields: List<ItemFields>? = null,
    ): List<AfinityMovie>

    suspend fun getMoviesResult(
        parentId: UUID? = null,
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        isPlayed: Boolean? = null,
        isFavorite: Boolean? = null,
        isLiked: Boolean? = null,
        fields: List<ItemFields>? = null,
    ): Result<List<AfinityMovie>>

    suspend fun getMoviesByGenre(
        genre: String,
        parentId: UUID? = null,
        limit: Int = 20,
        shuffle: Boolean = true,
        fields: List<ItemFields>? = null,
    ): List<AfinityMovie>

    suspend fun getShowsByGenre(
        genre: String,
        parentId: UUID? = null,
        limit: Int = 20,
        shuffle: Boolean = true,
        fields: List<ItemFields>? = null,
    ): List<AfinityShow>

    suspend fun getShows(
        parentId: UUID? = null,
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        isPlayed: Boolean? = null,
        isFavorite: Boolean? = null,
        isLiked: Boolean? = null,
        fields: List<ItemFields>? = null,
    ): List<AfinityShow>

    suspend fun getShowsResult(
        parentId: UUID? = null,
        sortBy: SortBy = SortBy.NAME,
        sortDescending: Boolean = false,
        limit: Int? = null,
        startIndex: Int = 0,
        searchTerm: String? = null,
        isPlayed: Boolean? = null,
        isFavorite: Boolean? = null,
        isLiked: Boolean? = null,
        fields: List<ItemFields>? = null,
    ): Result<List<AfinityShow>>

    suspend fun getSeasons(seriesId: UUID, fields: List<ItemFields>? = null): List<AfinitySeason>

    suspend fun getEpisodes(
        seasonId: UUID,
        seriesId: UUID? = null,
        fields: List<ItemFields>? = null,
        startIndex: Int = 0,
        limit: Int? = null,
        imageTypes: List<ImageType>? = null,
    ): List<AfinityEpisode>

    suspend fun getSeriesEpisodes(
        seriesId: UUID,
        fields: List<ItemFields>? = null,
        limit: Int? = null,
        imageTypes: List<ImageType>? = null,
    ): List<AfinityEpisode>

    suspend fun getFavoriteShows(fields: List<ItemFields>? = null): List<AfinityShow>

    suspend fun getFavoriteMovies(fields: List<ItemFields>? = null): List<AfinityMovie>

    suspend fun getFavoriteEpisodes(fields: List<ItemFields>? = null): List<AfinityEpisode>

    suspend fun getFavoriteSeasons(fields: List<ItemFields>? = null): List<AfinitySeason>

    suspend fun getFavoriteBoxSets(fields: List<ItemFields>? = null): List<AfinityBoxSet>

    suspend fun getFavoritePeople(fields: List<ItemFields>? = null): List<AfinityPersonDetail>

    suspend fun getShowLanguagesResult(): Result<LibraryFilterOptions>

    suspend fun getFavoritePeopleIdsResult(role: PersonRoleFilter): Result<Set<UUID>>

    suspend fun getFavoriteMedia(fields: List<ItemFields>? = null): List<AfinityItem>

    suspend fun getFavoriteMediaResult(fields: List<ItemFields>? = null): Result<List<AfinityItem>>

    suspend fun getFavoritesCountResult(): Result<Int>

    suspend fun getGenresResult(
        parentId: UUID? = null,
        limit: Int? = null,
        includeItemTypes: List<String> = emptyList(),
    ): Result<List<String>>

    suspend fun getGenreCountsResult(
        parentId: UUID? = null,
        limit: Int? = null,
        includeItemTypes: List<String> = emptyList(),
    ): Result<List<GenreCount>>

    suspend fun getStudios(
        includeItemTypes: List<String>,
        parentId: UUID? = null,
        limit: Int? = null,
        requireImages: Boolean = true,
        minItemCount: Int = 5,
    ): List<AfinityStudio>

    suspend fun getStudiosResult(
        includeItemTypes: List<String>,
        parentId: UUID? = null,
        limit: Int? = null,
        requireImages: Boolean = true,
        minItemCount: Int = 5,
    ): Result<List<AfinityStudio>>

    suspend fun getNextUp(
        seriesId: UUID? = null,
        limit: Int = 16,
        fields: List<ItemFields>? = null,
        enableResumable: Boolean = false,
    ): List<AfinityEpisode>

    suspend fun getUpcomingEpisodes(
        limit: Int = 24,
        fields: List<ItemFields>? = null,
    ): List<AfinityEpisode>

    suspend fun getSpecialFeatures(itemId: UUID, userId: UUID): List<AfinityItem>

    suspend fun getLocalTrailers(itemId: UUID): List<AfinityVideo>

    suspend fun getMusicVideos(
        artistIds: List<UUID> = emptyList(),
        genreIds: List<UUID> = emptyList(),
        studioIds: List<UUID> = emptyList(),
        personIds: List<UUID> = emptyList(),
        genres: List<String> = emptyList(),
        studios: List<String> = emptyList(),
        limit: Int? = null,
    ): List<AfinityMusicVideo> = emptyList()

    suspend fun getThemeSong(itemId: UUID): ThemeSongLookup?

    suspend fun getTrickplayLocalDir(itemId: UUID, mediaSourceId: String?): File?

    suspend fun getTrickplayTile(
        itemId: UUID,
        mediaSourceId: String?,
        width: Int,
        index: Int,
        localDir: File?,
    ): ByteArray?

    suspend fun searchItems(
        query: String,
        limit: Int = 50,
        includeItemTypes: List<String> = emptyList(),
        fields: List<ItemFields>? = null,
    ): List<AfinityItem>

    suspend fun getPerson(personId: UUID): AfinityPersonDetail?

    suspend fun getPersonResult(personId: UUID): Result<AfinityPersonDetail?>

    suspend fun getPersonWithoutRefresh(
        personId: UUID,
        fields: List<ItemFields>? = null,
    ): AfinityPersonDetail?

    suspend fun getPersonItems(
        personId: UUID,
        includeItemTypes: List<String> = emptyList(),
        fields: List<ItemFields>? = null,
        personTypes: List<String> = emptyList(),
    ): List<AfinityItem>

    suspend fun getSimilarMovies(
        movieId: UUID,
        limit: Int = 32,
        fields: List<ItemFields>? = null,
    ): List<AfinityMovie>

    suspend fun getMovieRecommendations(
        parentId: UUID? = null,
        categoryLimit: Int = 6,
        itemLimit: Int = 10,
        fields: List<ItemFields>? = null,
    ): List<AfinityItem>

    suspend fun getParentalRatings(): List<ParentalRating>

    suspend fun getBoxSetsContaining(
        itemId: UUID,
        fields: List<ItemFields>? = null,
    ): List<AfinityBoxSet>

    suspend fun getBoxSetChildrenResult(
        boxSetId: UUID,
        limit: Int,
        fields: List<ItemFields>,
    ): Result<List<BaseItemDto>>

    suspend fun getBoxSetPlaybackItemsResult(boxSetId: UUID): Result<List<AfinityItem>>

    suspend fun getBoxSetsForSpotlight(
        minChildCount: Int = 3,
        maxBoxSets: Int = 15,
    ): List<Pair<AfinityBoxSet, List<AfinityItem>>>

    fun getItemsPaging(
        parentId: UUID?,
        libraryType: CollectionType,
        sortBy: SortBy,
        sortDescending: Boolean,
        filters: LibraryFilters,
        nameStartsWith: String? = null,
        nameLessThan: String? = null,
        studioNames: List<String> = emptyList(),
        includeItemTypes: List<String>? = null,
        recursive: Boolean = true,
        placeholders: Boolean = false,
        onSourceCreated: ((PagingSource<Int, AfinityItem>) -> Unit)? = null,
    ): Flow<PagingData<AfinityItem>>

    fun getBookLibraryPaging(
        parentId: UUID?,
        composition: BookLibraryComposition,
        sortBy: SortBy,
        sortDescending: Boolean,
        filters: LibraryFilters,
        nameStartsWith: String? = null,
        onSourceCreated: ((PagingSource<*, AfinityItem>) -> Unit)? = null,
    ): Flow<PagingData<AfinityItem>>

    suspend fun getBookLibraryCompositionResult(parentId: UUID?): Result<BookLibraryComposition>

    suspend fun getFilterOptions(
        parentId: UUID?,
        libraryType: CollectionType,
        includeItemTypes: List<String> = emptyList(),
    ): LibraryFilterOptions

    suspend fun getFilterOptionsResult(
        parentId: UUID?,
        libraryType: CollectionType,
        includeItemTypes: List<String> = emptyList(),
    ): Result<LibraryFilterOptions>

    fun getLibrariesFlow(): Flow<List<AfinityCollection>>

    fun getContinueWatchingFlow(): Flow<List<AfinityItem>>

    suspend fun getMdbListRatings(tmdbId: String, isMovie: Boolean): MdbListRatingsResult

    suspend fun getOmdbDetails(imdbId: String): OmdbApiResult?

    suspend fun getEpisodeToPlay(seriesId: UUID): AfinityEpisode?

    suspend fun getEpisodeToPlayForSeason(seasonId: UUID, seriesId: UUID): AfinityEpisode?

    suspend fun getSeriesNextEpisode(seriesId: UUID): AfinityEpisode?

    suspend fun getTopRatedByGenre(
        genre: String,
        type: GenreType,
        limit: Int = 10,
    ): List<AfinityItem>

    suspend fun getTopRatedByStudio(studioName: String, limit: Int = 10): List<AfinityItem>
}
