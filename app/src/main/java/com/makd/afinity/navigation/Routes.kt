package com.makd.afinity.navigation

import androidx.navigation3.runtime.NavKey
import com.makd.afinity.ui.settings.SettingsPaneDestination
import kotlinx.serialization.Serializable

@Serializable data object SplashKey : NavKey

@Serializable data class LoginKey(val serverUrl: String? = null) : NavKey

@Serializable data class ServicesHubKey(val entry: String = "firstRun") : NavKey

@Serializable data object HomeKey : NavKey

@Serializable data object LibrariesKey : NavKey

@Serializable data object LiveTvKey : NavKey

@Serializable data object FavoritesKey : NavKey

@Serializable data object WatchlistKey : NavKey

@Serializable data object RequestsKey : NavKey

@Serializable data object AudiobookshelfLibrariesKey : NavKey

@Serializable sealed interface LibraryContentSource : NavKey

@Serializable
data class LibraryContentKey(val libraryId: String, val libraryName: String) : LibraryContentSource

@Serializable data class CustomSectionContentKey(val sectionId: String) : LibraryContentSource

@Serializable data class StudioContentKey(val studioName: String) : LibraryContentSource

@Serializable
data class FolderContentKey(
    val folderId: String,
    val folderName: String,
    val gallery: Boolean = false,
) : LibraryContentSource

@Serializable data class FranchiseKey(val franchiseId: String) : NavKey

@Serializable data class CuratedListKey(val listId: String) : NavKey

@Serializable data object CalendarKey : NavKey

@Serializable data class WatchPathKey(val packId: String) : NavKey

@Serializable data class WatchPathCharactersKey(val packId: String, val routeId: String) : NavKey

@Serializable
data class ItemDetailKey(
    val itemId: String,
    val itemType: String? = null,
    val seriesId: String? = null,
) : NavKey

@Serializable data class PersonKey(val personId: String) : NavKey

@Serializable data object SearchKey : NavKey

@Serializable data object TvAppsKey : NavKey

@Serializable data class GenreResultsKey(val genre: String) : NavKey

@Serializable data object SettingsKey : NavKey

@Serializable data class SettingsSectionKey(val section: SettingsPaneDestination) : NavKey

@Serializable data object CustomSectionsKey : NavKey

@Serializable data class AddEditServerKey(val serverId: String? = null) : NavKey

@Serializable data object LiveTvGuideKey : NavKey

@Serializable data object LiveTvChannelsKey : NavKey

@Serializable data object LiveTvRecordingsKey : NavKey

@Serializable data class LiveTvProgramKey(val programId: String) : NavKey

@Serializable data class LiveTvChannelKey(val channelId: String) : NavKey

@Serializable
data class FilteredMediaKey(
    val filterType: String,
    val filterId: Int,
    val filterName: String,
    val filterData: String? = null,
) : NavKey

@Serializable data class FavoritesCategoryKey(val category: String) : NavKey

@Serializable data class WatchlistCategoryKey(val category: String) : NavKey

@Serializable data class DownloadedCategoryKey(val category: String) : NavKey

@Serializable
data class SeerrMediaDetailKey(
    val mediaType: String,
    val tmdbId: Int,
    val title: String? = null,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
) : NavKey

@Serializable data class EditMetadataKey(val itemId: String) : NavKey

@Serializable data class IdentifyItemKey(val itemId: String, val itemType: String) : NavKey

@Serializable data class EditImagesKey(val itemId: String, val seriesId: String? = null) : NavKey

@Serializable data class EditLyricsKey(val itemId: String) : NavKey

@Serializable data object AdminServerKey : NavKey

@Serializable data class AbsEditMetadataKey(val itemId: String) : NavKey

@Serializable data class AbsMatchKey(val itemId: String) : NavKey

@Serializable data class AbsCoverKey(val itemId: String) : NavKey

@Serializable data class AbsChaptersKey(val itemId: String) : NavKey

@Serializable data class AbsFilesKey(val itemId: String) : NavKey

@Serializable data class AbsFindEpisodesKey(val itemId: String) : NavKey

@Serializable data class AbsEditEpisodeKey(val itemId: String, val episodeId: String) : NavKey

@Serializable data class AbsMatchEpisodeKey(val itemId: String, val episodeId: String) : NavKey

@Serializable data class AbsAddPodcastKey(val libraryId: String) : NavKey

@Serializable data class AbsImportPodcastsKey(val libraryId: String, val source: String) : NavKey

@Serializable data class AbsUploadKey(val libraryId: String) : NavKey

@Serializable data class AbsEditItemsKey(val libraryId: String, val itemIds: List<String>) : NavKey

@Serializable data class AbsAudioToolsKey(val itemId: String) : NavKey

@Serializable data class AbsEditSeriesKey(val seriesId: String, val libraryId: String) : NavKey

@Serializable data object AbsAdminServerKey : NavKey

@Serializable data object AbsAdminOverviewKey : NavKey

@Serializable data object AbsAdminGeneralKey : NavKey

@Serializable data object AbsAdminApiKeysKey : NavKey

@Serializable data object AbsAdminBackupsKey : NavKey

@Serializable data object AbsAdminLogsKey : NavKey

@Serializable data class AbsAdminSessionsKey(val userId: String? = null) : NavKey

@Serializable data object AbsAdminUsersKey : NavKey

@Serializable data class AbsAdminUserKey(val userId: String) : NavKey

@Serializable data class AbsAdminUserProgressKey(val userId: String) : NavKey

@Serializable data class AbsAdminUserPermissionsKey(val userId: String) : NavKey

@Serializable data object AbsAdminLibrariesKey : NavKey

@Serializable data object AbsAdminAddLibraryKey : NavKey

@Serializable data object AbsAdminTermsKey : NavKey

@Serializable data object AbsAdminMetadataProvidersKey : NavKey

@Serializable data object AbsAdminRssFeedsKey : NavKey

@Serializable data object AbsAdminNotificationsKey : NavKey

@Serializable data class AbsAdminNotificationKey(val notificationId: String? = null) : NavKey

@Serializable data object AbsAdminEmailKey : NavKey

@Serializable data object AbsAdminMailServerKey : NavKey

@Serializable data object AbsAdminSignInKey : NavKey

@Serializable
data class AbsAdminLibraryKey(val libraryId: String, val isScheduleMissing: Boolean = false) :
    NavKey

@Serializable data class AbsAdminLibraryIssuesKey(val libraryId: String) : NavKey

@Serializable data class AbsAdminEpisodeDownloadsKey(val libraryId: String) : NavKey

@Serializable data class AbsAdminAuthorsKey(val libraryId: String) : NavKey

@Serializable data class AbsAdminAuthorKey(val libraryId: String, val authorId: String) : NavKey

@Serializable data class AbsAdminNarratorsKey(val libraryId: String) : NavKey

@Serializable data object AbsAdminYearKey : NavKey

@Serializable data object AdminOverviewKey : NavKey

@Serializable data object AdminTasksKey : NavKey

@Serializable data class AdminTaskDetailKey(val taskId: String) : NavKey

@Serializable data object AdminUsersKey : NavKey

@Serializable data class AdminUserDetailKey(val userId: String) : NavKey

@Serializable data class AdminUserPermissionsKey(val userId: String) : NavKey

@Serializable data class AdminUserParentalKey(val userId: String) : NavKey

@Serializable data object AdminLibrariesKey : NavKey

@Serializable data object AdminLibraryAddKey : NavKey

@Serializable data class AdminLibraryDetailKey(val libraryName: String) : NavKey

@Serializable data object AdminDevicesKey : NavKey

@Serializable data class AdminActivityKey(val filter: String? = null) : NavKey

@Serializable data object AdminPluginsKey : NavKey

@Serializable data class AdminPluginDetailKey(val pluginId: String) : NavKey

@Serializable data object AdminPluginRepositoriesKey : NavKey

@Serializable data object AdminApiKeysKey : NavKey

@Serializable data object AdminBackupsKey : NavKey

@Serializable data class AdminSettingsKey(val formId: String) : NavKey

@Serializable data object AdminLogsKey : NavKey

@Serializable data class AdminLogViewerKey(val name: String) : NavKey

@Serializable
sealed interface MusicLibrarySource : NavKey {
    val libraryId: String
    val libraryName: String
}

@Serializable
data class MusicLibraryKey(override val libraryId: String, override val libraryName: String) :
    MusicLibrarySource

@Serializable
data class MusicBrowseKey(
    override val libraryId: String,
    override val libraryName: String,
    val tab: String,
) : MusicLibrarySource

@Serializable data class BookDetailKey(val itemId: String) : NavKey

@Serializable data class BookReaderKey(val itemId: String) : NavKey

@Serializable
data class PhotoViewerKey(
    val parentId: String,
    val startId: String,
    val sortBy: String,
    val descending: Boolean,
) : NavKey

@Serializable data class AudiobookDetailKey(val itemId: String) : NavKey

@Serializable data class MusicAlbumKey(val albumId: String) : NavKey

@Serializable data class MusicArtistKey(val artistId: String) : NavKey

@Serializable
data class PlaylistKey(val playlistId: String, val audioOnly: Boolean = false) : NavKey

@Serializable data object MusicPlayerKey : NavKey

@Serializable
data class MusicGenreKey(
    val genreName: String,
    val imageUrl: String? = null,
    val genreId: String? = null,
    val libraryId: String? = null,
) : NavKey

@Serializable data object AudiobookshelfSeriesListKey : NavKey

@Serializable
data class AudiobookshelfLibraryKey(val libraryId: String, val libraryName: String) : NavKey

@Serializable data class AudiobookshelfRewindKey(val year: Int) : NavKey

@Serializable data class AudiobookshelfItemKey(val itemId: String) : NavKey

@Serializable
data class AudiobookshelfSeriesKey(
    val seriesId: String,
    val libraryId: String,
    val seriesName: String,
) : NavKey

@Serializable data class AudiobookshelfGenreResultsKey(val genre: String) : NavKey

@Serializable
data class AudiobookshelfPlayerKey(
    val itemId: String,
    val episodeId: String? = null,
    val startPosition: Double? = null,
    val episodeSort: String? = null,
    val includePlayed: Boolean = false,
    val source: String? = null,
) : NavKey

@Serializable data class YourYearKey(val year: Int) : NavKey
