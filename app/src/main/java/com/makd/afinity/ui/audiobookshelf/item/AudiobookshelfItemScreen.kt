package com.makd.afinity.ui.audiobookshelf.item

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsDownloadStatus
import com.makd.afinity.data.models.audiobookshelf.EpisodeSort
import com.makd.afinity.data.models.audiobookshelf.EpisodeSortKey
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.models.audiobookshelf.coverUrl
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.ui.admin.abs.AbsPodcastPanels
import com.makd.afinity.ui.admin.abs.AbsRssFeedPanels
import com.makd.afinity.ui.admin.abs.AbsSendEbookPanels
import com.makd.afinity.ui.admin.abs.AbsShareSheet
import com.makd.afinity.ui.admin.abs.EpisodeQueueCard
import com.makd.afinity.ui.admin.abs.EpisodeSelectionBar
import com.makd.afinity.ui.admin.abs.NoEpisodesMessage
import com.makd.afinity.ui.admin.abs.PodcastActionsButton
import com.makd.afinity.ui.admin.abs.rssFeedMenuAction
import com.makd.afinity.ui.admin.abs.sendEbookMenuAction
import com.makd.afinity.ui.audiobookshelf.item.components.AbsDeleteItemDialog
import com.makd.afinity.ui.audiobookshelf.item.components.AbsSectionTitle
import com.makd.afinity.ui.audiobookshelf.item.components.AuthorCard
import com.makd.afinity.ui.audiobookshelf.item.components.EpisodeAdminActions
import com.makd.afinity.ui.audiobookshelf.item.components.EpisodeSelection
import com.makd.afinity.ui.audiobookshelf.item.components.IncludedInSeriesSection
import com.makd.afinity.ui.audiobookshelf.item.components.ItemActionRow
import com.makd.afinity.ui.audiobookshelf.item.components.ItemDetailsSection
import com.makd.afinity.ui.audiobookshelf.item.components.ItemHeaderContent
import com.makd.afinity.ui.audiobookshelf.item.components.ListeningSection
import com.makd.afinity.ui.audiobookshelf.item.components.NarratorsSection
import com.makd.afinity.ui.audiobookshelf.item.components.PodcastUpNextCard
import com.makd.afinity.ui.audiobookshelf.item.components.RecommendationRowSection
import com.makd.afinity.ui.audiobookshelf.item.components.chapterWindowItems
import com.makd.afinity.ui.audiobookshelf.item.components.episodeListItems
import com.makd.afinity.ui.audiobookshelf.item.components.hasItemActions
import com.makd.afinity.ui.audiobookshelf.withAbsWidth
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityScreenMode
import com.makd.afinity.ui.components.AfinityTopAppBar
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.BackdropStyle
import com.makd.afinity.ui.components.DetailGutter
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LandscapeDetailArrangement
import com.makd.afinity.ui.components.LandscapeDetailLayout
import com.makd.afinity.ui.components.PortraitDetailLayout
import com.makd.afinity.ui.components.PortraitHero
import com.makd.afinity.ui.components.SeeMoreButton
import com.makd.afinity.ui.components.SortOptionsDialog
import com.makd.afinity.ui.components.backdropChainOf
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.mediainfo.PodcastEpisodeMediaInfoSheet
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberDownloadVolumes
import com.makd.afinity.ui.item.components.StorageLocationDialog
import com.makd.afinity.ui.item.components.shared.DetailSectionGap
import com.makd.afinity.ui.item.components.shared.LocalDetailLayout
import com.makd.afinity.ui.item.components.shared.OverviewSection
import com.makd.afinity.ui.item.components.shared.detailItem
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.rememberTopBarOpacity

private const val EPISODE_PREVIEW_COUNT = 5
private val SelectionBarSpace = 72.dp

@get:StringRes
private val EpisodeSortKey.labelRes: Int
    get() =
        when (this) {
            EpisodeSortKey.PUB_DATE -> R.string.abs_sort_pub_date
            EpisodeSortKey.TITLE -> R.string.abs_sort_title
            EpisodeSortKey.SEASON -> R.string.abs_sort_season
            EpisodeSortKey.EPISODE -> R.string.abs_sort_episode
            EpisodeSortKey.FILENAME -> R.string.abs_sort_filename
        }

private fun LibraryItem?.canHaveChapters(): Boolean =
    this != null &&
        isMissing != true &&
        !mediaType.equals(ABS_MEDIA_TYPE_PODCAST, ignoreCase = true) &&
        !media.tracks.isNullOrEmpty()

@Composable
fun AudiobookshelfItemScreen(
    onNavigateToPlayer: (String, String?, Double?, String?, Boolean) -> Unit,
    onNavigateToSeries: (seriesId: String, libraryId: String, seriesName: String) -> Unit =
        { _, _, _ ->
        },
    onNavigateToItem: (itemId: String) -> Unit = {},
    onEditMetadata: (itemId: String) -> Unit = {},
    onMatch: (itemId: String) -> Unit = {},
    onChangeCover: (itemId: String) -> Unit = {},
    onEditChapters: (itemId: String) -> Unit = {},
    onOpenFiles: (itemId: String) -> Unit = {},
    onOpenAudioTools: (itemId: String) -> Unit = {},
    onFindEpisodes: (itemId: String) -> Unit = {},
    onEditEpisode: (itemId: String, episodeId: String) -> Unit = { _, _ -> },
    onMatchEpisode: (itemId: String, episodeId: String) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    onNavigateHome: (() -> Unit)? = null,
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    viewModel: AudiobookshelfItemViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val item by viewModel.item.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val config by viewModel.currentConfig.collectAsStateWithLifecycle()
    val episodeProgressMap by viewModel.episodeProgressMap.collectAsStateWithLifecycle()
    val downloadInfo by viewModel.downloadInfo.collectAsStateWithLifecycle()
    val episodeDownloadMap by viewModel.episodeDownloadMap.collectAsStateWithLifecycle()
    val nowPlayingEpisodeId by viewModel.nowPlayingEpisodeId.collectAsStateWithLifecycle()
    val isThisItemPlaying by viewModel.isThisItemPlaying.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val canDownload by viewModel.canDownload.collectAsStateWithLifecycle()
    val audibleRating by viewModel.audibleRating.collectAsStateWithLifecycle()
    val authorDetails by viewModel.authorDetails.collectAsStateWithLifecycle()
    val listening by viewModel.listening.collectAsStateWithLifecycle()
    val recommendationRows by viewModel.recommendationRows.collectAsStateWithLifecycle()
    val sortedEpisodes by viewModel.sortedEpisodes.collectAsStateWithLifecycle()
    val episodeSort by viewModel.episodeSort.collectAsStateWithLifecycle()
    val upNext by viewModel.podcastUpNext.collectAsStateWithLifecycle()
    val detailLayout by viewModel.detailLayout.collectAsStateWithLifecycle()
    val rights by viewModel.rights.collectAsStateWithLifecycle()
    val adminState by viewModel.adminState.collectAsStateWithLifecycle()
    val rssFeedState by viewModel.rssFeed.state.collectAsStateWithLifecycle()
    val sendEbookState by viewModel.sendEbook.state.collectAsStateWithLifecycle()
    val podcastState by viewModel.podcast.state.collectAsStateWithLifecycle()
    val selectedEpisodeIds = podcastState.selectedIds
    val moreActions = buildList {
        if (rights.canUpdate) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.admin_action_edit_metadata),
                    iconRes = R.drawable.ic_edit_circle,
                    onClick = { onEditMetadata(viewModel.itemId) },
                ),
            )
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_match_action),
                    iconRes = R.drawable.ic_search,
                    onClick = { onMatch(viewModel.itemId) },
                ),
            )
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_cover_action),
                    iconRes = R.drawable.ic_photo_search,
                    onClick = { onChangeCover(viewModel.itemId) },
                ),
            )
            if (item.canHaveChapters()) {
                add(
                    DetailMenuAction(
                        label =
                            stringResource(
                                if (uiState.chapters.isEmpty()) R.string.abs_chapters_add
                                else R.string.abs_chapters_edit,
                            ),
                        iconRes = R.drawable.ic_list_numbers,
                        onClick = { onEditChapters(viewModel.itemId) },
                    ),
                )
            }
        }
        if (rights.canSeeFiles) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_files_title),
                    iconRes = R.drawable.ic_folder,
                    onClick = { onOpenFiles(viewModel.itemId) },
                ),
            )
        }
        if (rights.canUseAudioTools) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_audio_tools_title),
                    iconRes = R.drawable.ic_file_music,
                    onClick = { onOpenAudioTools(viewModel.itemId) },
                ),
            )
        }
        if (rights.canScan) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_scan_action),
                    iconRes = R.drawable.ic_refresh,
                    onClick = viewModel::scanItem,
                    enabled = !adminState.isScanning,
                ),
            )
        }
        if (sendEbookState.isAvailable && item?.media?.ebookFile != null) {
            add(sendEbookMenuAction(onClick = viewModel.sendEbook::show))
        }
        if (rssFeedState.isVisible) add(rssFeedMenuAction(onClick = viewModel.rssFeed::show))
        if (rights.canShare) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.abs_share_title),
                    iconRes = R.drawable.ic_link,
                    onClick = viewModel.share::show,
                ),
            )
        }
        if (rights.canDelete) {
            add(
                DetailMenuAction(
                    label = stringResource(R.string.admin_action_delete),
                    iconRes = R.drawable.ic_delete,
                    onClick = viewModel::openDelete,
                    destructive = true,
                    dividerBefore = isNotEmpty(),
                ),
            )
        }
    }

    val isPodcast = item?.mediaType?.lowercase() == "podcast"

    val currentOnBackClick by rememberUpdatedState(onBackClick)
    val currentOnShowMessage by rememberUpdatedState(onShowMessage)
    val adminMessage = adminState.message
    val adminMessageText = adminMessage?.let { message ->
        message.serverText
            ?: if (message.itemTitle != null) stringResource(message.textRes, message.itemTitle)
            else stringResource(message.textRes)
    }
    LaunchedEffect(adminMessage) {
        if (adminMessageText != null) {
            currentOnShowMessage(adminMessageText)
            viewModel.consumeAdminMessage()
        }
    }
    LaunchedEffect(adminState.isRemoved) { if (adminState.isRemoved) currentOnBackClick() }

    if (adminState.isDeleteOpen) {
        item?.let { target ->
            AbsDeleteItemDialog(
                title = target.media.metadata.title.orEmpty(),
                isPodcast = isPodcast,
                isSingleFile = target.isFile == true,
                deleting = adminState.isDeleting,
                errorRes = adminState.deleteErrorRes,
                onConfirm = viewModel::deleteItem,
                onDismiss = viewModel::closeDelete,
            )
        }
    }
    AbsRssFeedPanels(
        controller = viewModel.rssFeed,
        name = item?.media?.metadata?.title.orEmpty(),
        hasUndatedEpisodes = uiState.episodes.any { it.pubDate.isNullOrBlank() },
    )
    AbsShareSheet(controller = viewModel.share)
    AbsSendEbookPanels(
        controller = viewModel.sendEbook,
        title = item?.media?.metadata?.title.orEmpty(),
        ebook = item?.media?.ebookFile,
        onShowMessage = onShowMessage,
    )
    AbsPodcastPanels(controller = viewModel.podcast, onShowMessage = onShowMessage)
    BackHandler(enabled = selectedEpisodeIds != null) { viewModel.podcast.endSelection() }
    val isTelevision = LocalIsTelevision.current
    val isLandscape = isLandscapeWindow()
    val localEpisodeCover =
        remember(episodeDownloadMap) {
            episodeDownloadMap.values.firstNotNullOfOrNull { info ->
                info.coverUrl?.takeIf {
                    info.status == AbsDownloadStatus.COMPLETED && it.startsWith("file://")
                }
            }
        }

    var showAllChapters by rememberSaveable { mutableStateOf(false) }
    var showListenedChapters by rememberSaveable { mutableStateOf(false) }
    var showAllEpisodes by rememberSaveable { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    var expandedEpisodeId by remember { mutableStateOf<String?>(null) }
    var mediaInfoEpisode by remember { mutableStateOf<PodcastEpisode?>(null) }

    val downloadVolumes = rememberDownloadVolumes()
    var showLocationDialog by remember { mutableStateOf(false) }
    var selectedVolumeId by remember { mutableStateOf<String?>(null) }
    var locationEpisodeId by remember { mutableStateOf<String?>(null) }
    if (showLocationDialog) {
        StorageLocationDialog(
            volumes = downloadVolumes.volumes,
            selectedVolumeId = selectedVolumeId,
            onVolumeSelected = { selectedVolumeId = it },
            onConfirm = {
                viewModel.startDownload(episodeId = locationEpisodeId, volumeId = selectedVolumeId)
            },
            onDismiss = { showLocationDialog = false },
            showQuality = false,
        )
    }
    val onEpisodeDownloadLongClick: ((String) -> Unit)? =
        if (isPodcast && canDownload && downloadVolumes.hasChoice) {
            { episodeId ->
                locationEpisodeId = episodeId
                selectedVolumeId = downloadVolumes.defaultSelection
                showLocationDialog = true
            }
        } else null
    val onDownloadLongClick: (() -> Unit)? =
        if (!isPodcast && canDownload) {
            {
                if (downloadVolumes.hasChoice) {
                    locationEpisodeId = null
                    selectedVolumeId = downloadVolumes.defaultSelection
                    showLocationDialog = true
                } else {
                    viewModel.startDownload()
                }
            }
        } else null

    val mediaInfoItem = item
    val shownEpisode = mediaInfoEpisode
    if (mediaInfoItem != null && shownEpisode != null) {
        PodcastEpisodeMediaInfoSheet(
            item = mediaInfoItem,
            episode = shownEpisode,
            imageUrl =
                localEpisodeCover
                    ?: config
                        ?.imageBase
                        ?.takeIf { mediaInfoItem.media.coverPath != null }
                        ?.let { mediaInfoItem.coverUrl(it, 200) },
            onDismiss = { mediaInfoEpisode = null },
        )
    }

    val lazyListState = rememberLazyListState()
    val topBarOpacity by rememberTopBarOpacity(lazyListState)

    val resumePositionOf: (PodcastEpisode) -> Double? = { episode ->
        episodeProgressMap[episode.id]?.takeIf { !it.isFinished && it.currentTime > 0 }?.currentTime
    }
    val playEpisode: (PodcastEpisode, Double?, EpisodeSort?, Boolean) -> Unit =
        { episode, startPosition, queueOrder, includePlayed ->
            onNavigateToPlayer(
                viewModel.itemId,
                episode.id,
                startPosition,
                queueOrder?.param,
                includePlayed,
            )
        }
    val isSerial = item.isSerialPodcast()
    val playResume: () -> Unit = {
        upNext.resume?.let { playEpisode(it, resumePositionOf(it), episodeSort, false) }
    }
    val playNextUnplayed: () -> Unit = {
        upNext.nextUnplayed?.let {
            playEpisode(
                it,
                resumePositionOf(it),
                if (isSerial) episodeSort.ascendingOrder() else EpisodeSort.Default,
                false,
            )
        }
    }
    val playLatest: () -> Unit = {
        upNext.latest?.let { playEpisode(it, resumePositionOf(it), EpisodeSort.Default, false) }
    }
    val playFirst: () -> Unit = {
        upNext.first?.let { playEpisode(it, 0.0, episodeSort.ascendingOrder(), true) }
    }

    val findEpisodes: () -> Unit = {
        viewModel.podcast.findEpisodes { onFindEpisodes(viewModel.itemId) }
    }
    val episodeAdminActions =
        if (isPodcast && (rights.canUpdate || rights.canDelete)) {
            EpisodeAdminActions(
                onEdit =
                    if (rights.canUpdate) ({ onEditEpisode(viewModel.itemId, it.id) }) else null,
                onMatch =
                    if (rights.canUpdate) {
                        { episode ->
                            viewModel.podcast.findEpisodes {
                                onMatchEpisode(viewModel.itemId, episode.id)
                            }
                        }
                    } else {
                        null
                    },
                onDelete =
                    if (rights.canDelete) ({ viewModel.podcast.askToDelete(listOf(it)) }) else null,
            )
        } else {
            null
        }
    val episodeSelection =
        if (isTelevision) {
            null
        } else {
            EpisodeSelection(
                selectedIds = selectedEpisodeIds,
                onStart = { episodeId ->
                    showAllEpisodes = true
                    viewModel.podcast.startSelection(episodeId)
                },
                onToggle = viewModel.podcast::toggleSelected,
            )
        }

    CompositionLocalProvider(LocalDetailLayout provides (detailLayout ?: DetailLayout.CLASSIC)) {
        AfinityScreen(
            topBar = { backgroundOpacity ->
                if (selectedEpisodeIds == null) {
                    AfinityTopAppBar(
                        title = {},
                        onBackClick = onBackClick,
                        onHomeClick = onNavigateHome,
                        backgroundOpacity = backgroundOpacity,
                    )
                } else {
                    EpisodeSelectionTopBar(
                        count = selectedEpisodeIds.size,
                        onClose = viewModel.podcast::endSelection,
                        onSelectAll = { viewModel.podcast.select(sortedEpisodes.map { it.id }) },
                    )
                }
            },
            mode = AfinityScreenMode.Hero,
            scrollOpacity = { topBarOpacity },
        ) {
            when {
                uiState.isLoading || detailLayout == null -> {
                    FullScreenLoading()
                }

                item == null -> {
                    FullScreenError(message = uiState.error)
                }

                item != null -> {
                    val currentItem = item!!
                    val metadata = currentItem.media.metadata

                    val onPlay: (() -> Unit)? =
                        if (isPodcast) null
                        else ({ onNavigateToPlayer(viewModel.itemId, null, null, null, false) })

                    val narrators =
                        metadata.narrators?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
                            ?: metadata.narratorName
                                ?.split(",")
                                ?.map { it.trim() }
                                ?.filter { it.isNotEmpty() }
                                .orEmpty()
                    val authorName = metadata.authors?.firstOrNull()?.name ?: metadata.authorName
                    val chaptersTrailing =
                        listOfNotNull(
                                uiState.chapters.size.toString(),
                                currentItem.media.duration?.let { formatRuntimeSeconds(it) },
                            )
                            .joinToString(" · ")
                    val showNetworkSections = !isPodcast && !isOffline

                    val detailBody: LazyListScope.() -> Unit = {
                        if (isPodcast && !podcastState.downloads.isEmpty) {
                            detailItem("server_downloads", DetailGutter) {
                                EpisodeQueueCard(
                                    downloads = podcastState.downloads,
                                    canClear = podcastState.canManage,
                                    onClear = viewModel.podcast::askToClear,
                                )
                            }
                        }

                        if (isPodcast && upNext.latest != null) {
                            detailItem("up_next", DetailGutter) {
                                PodcastUpNextCard(
                                    upNext = upNext,
                                    resumeProgress =
                                        upNext.resume?.let { episodeProgressMap[it.id] },
                                    isSerial = isSerial,
                                    onResume = playResume,
                                    onPlayNext = playNextUnplayed,
                                    onPlayLatest = playLatest,
                                    onPlayFirst = playFirst,
                                )
                            }
                        }

                        metadata.description?.let { description ->
                            detailItem("synopsis", DetailGutter) {
                                OverviewSection(overview = description, isRichText = true)
                            }
                        }

                        if (!isOffline && uiState.seriesDetails.isNotEmpty()) {
                            detailItem("series", DetailGutter) {
                                IncludedInSeriesSection(
                                    seriesList = uiState.seriesDetails,
                                    imageBase = config?.imageBase,
                                    onSeriesClick = { seriesId, seriesName ->
                                        onNavigateToSeries(
                                            seriesId,
                                            currentItem.libraryId,
                                            seriesName,
                                        )
                                    },
                                )
                            }
                        }

                        if (narrators.isNotEmpty()) {
                            detailItem("narrators", DetailGutter) {
                                NarratorsSection(narrators = narrators)
                            }
                        }

                        if (!isPodcast && authorName != null) {
                            detailItem("author", DetailGutter) {
                                LaunchedEffect(Unit) { viewModel.ensureAuthor() }
                                AuthorCard(
                                    authorName = authorName,
                                    details = authorDetails,
                                    imageBase = config?.imageBase,
                                )
                            }
                        }

                        detailItem("details", DetailGutter) {
                            ItemDetailsSection(item = currentItem)
                        }

                        if (!isPodcast && uiState.chapters.isNotEmpty()) {
                            chapterWindowItems(
                                chapters = uiState.chapters,
                                currentPosition = progress?.currentTime,
                                showAll = showAllChapters,
                                onShowAllChange = { showAll ->
                                    showAllChapters = showAll
                                    if (!showAll) showListenedChapters = false
                                },
                                showListened = showListenedChapters,
                                onShowListenedChange = { showListenedChapters = it },
                                onChapterClick = { chapter ->
                                    onNavigateToPlayer(
                                        viewModel.itemId,
                                        null,
                                        chapter.start,
                                        null,
                                        false,
                                    )
                                },
                                headerTrailing = chaptersTrailing,
                            )
                        }

                        if (isPodcast && uiState.episodes.isNotEmpty()) {
                            item(key = "episodes_header") {
                                EpisodesHeader(
                                    count = sortedEpisodes.size,
                                    onSortClick = { showSortDialog = true },
                                ) {
                                    if (podcastState.canManage && selectedEpisodeIds == null) {
                                        PodcastActionsButton(
                                            controller = viewModel.podcast,
                                            onFindEpisodes = findEpisodes,
                                        )
                                    }
                                }
                            }
                            episodeListItems(
                                episodes =
                                    if (showAllEpisodes) sortedEpisodes
                                    else sortedEpisodes.take(EPISODE_PREVIEW_COUNT),
                                onEpisodePlay = { episode ->
                                    playEpisode(
                                        episode,
                                        resumePositionOf(episode),
                                        episodeSort,
                                        false,
                                    )
                                },
                                expandedEpisodeId = expandedEpisodeId,
                                onExpandEpisode = { expandedEpisodeId = it },
                                episodeProgressMap = episodeProgressMap,
                                episodeDownloadMap = episodeDownloadMap,
                                onEpisodeDownload =
                                    if (canDownload) ({ viewModel.startDownload(it) }) else null,
                                onEpisodeDownloadLongClick = onEpisodeDownloadLongClick,
                                onEpisodeCancelDownload = { viewModel.cancelDownload(it) },
                                onEpisodeDeleteDownload = { viewModel.deleteDownload(it) },
                                onEpisodeToggleFinished = { viewModel.toggleEpisodeFinished(it) },
                                onEpisodeMediaInfo = { mediaInfoEpisode = it },
                                adminActions = episodeAdminActions,
                                selection = episodeSelection,
                                nowPlayingEpisodeId = nowPlayingEpisodeId,
                                fadeLastItem =
                                    !showAllEpisodes && sortedEpisodes.size > EPISODE_PREVIEW_COUNT,
                            )
                            if (selectedEpisodeIds != null) {
                                item(key = "selection_space") {
                                    Spacer(modifier = Modifier.height(SelectionBarSpace))
                                }
                            } else if (sortedEpisodes.size > EPISODE_PREVIEW_COUNT) {
                                item(key = "episodes_toggle") {
                                    SeeMoreButton(
                                        expanded = showAllEpisodes,
                                        onToggle = { showAllEpisodes = !showAllEpisodes },
                                    )
                                }
                            }
                        } else if (isPodcast && podcastState.canManage) {
                            item(key = "episodes_header") {
                                EpisodesHeader(count = null, onSortClick = null) {
                                    PodcastActionsButton(
                                        controller = viewModel.podcast,
                                        onFindEpisodes = findEpisodes,
                                    )
                                }
                            }
                            item(key = "episodes_empty") {
                                NoEpisodesMessage(onFindEpisodes = findEpisodes)
                            }
                        }

                        if (showNetworkSections) {
                            detailItem("listening", DetailGutter) {
                                LaunchedEffect(Unit) { viewModel.ensureListening() }
                                listening?.let { summary -> ListeningSection(summary = summary) }
                            }
                            detailItem("recommendations", DetailGutter) {
                                LaunchedEffect(Unit) { viewModel.ensureRecommendations() }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(DetailSectionGap),
                                ) {
                                    recommendationRows.forEach { row ->
                                        RecommendationRowSection(
                                            row = row,
                                            imageBase = config?.imageBase,
                                            cardWidth = widthSizeClass.portraitWidth,
                                            onItemClick = { onNavigateToItem(it.id) },
                                            onSeriesClick = { series ->
                                                onNavigateToSeries(
                                                    series.id,
                                                    currentItem.libraryId,
                                                    series.name,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val coverUrl =
                        if (
                            downloadInfo?.status == AbsDownloadStatus.COMPLETED &&
                                downloadInfo?.localDirPath != null
                        ) {
                            "file://${downloadInfo?.localDirPath}/cover.jpg"
                        } else if (localEpisodeCover != null) {
                            localEpisodeCover
                        } else if (
                            config?.imageBase != null && currentItem.media.coverPath != null
                        ) {
                            currentItem.coverUrl(config?.imageBase ?: "")
                        } else null

                    if (isLandscape) {
                        LandscapeDetailLayout(
                            backdropStyle = BackdropStyle.BlurredCover,
                            backdrop = backdropChainOf(coverUrl?.withAbsWidth(600)),
                            listState = lazyListState,
                            arrangement = LandscapeDetailArrangement.Split,
                            pane = {
                                ItemHeaderContent(
                                    item = currentItem,
                                    progress = progress,
                                    coverUrl = coverUrl,
                                    onPlay = onPlay,
                                    downloadInfo = if (!isPodcast) downloadInfo else null,
                                    onDownload =
                                        if (!isPodcast && canDownload)
                                            ({ viewModel.startDownload() })
                                        else null,
                                    onCancelDownload =
                                        if (!isPodcast) ({ viewModel.cancelDownload() }) else null,
                                    onDeleteDownload =
                                        if (!isPodcast) ({ viewModel.deleteDownload() }) else null,
                                    audibleRating = if (!isPodcast) audibleRating else null,
                                    onToggleFinished =
                                        if (!isPodcast) ({ viewModel.toggleItemFinished() })
                                        else null,
                                    toggleFinishedEnabled = !isThisItemPlaying,
                                    showActions = false,
                                )
                            },
                            items = {
                                val headerOnDownload =
                                    if (!isPodcast && canDownload) ({ viewModel.startDownload() })
                                    else null
                                val headerOnToggleFinished =
                                    if (!isPodcast) ({ viewModel.toggleItemFinished() }) else null
                                if (
                                    hasItemActions(
                                        currentItem,
                                        onPlay,
                                        headerOnToggleFinished,
                                        headerOnDownload,
                                        moreActions,
                                    )
                                ) {
                                    item(key = "actions") {
                                        ItemActionRow(
                                            item = currentItem,
                                            progress = progress,
                                            coverUrl = coverUrl,
                                            onPlay = onPlay,
                                            modifier = Modifier.padding(horizontal = DetailGutter),
                                            downloadInfo = if (!isPodcast) downloadInfo else null,
                                            onDownload = headerOnDownload,
                                            onCancelDownload =
                                                if (!isPodcast) ({ viewModel.cancelDownload() })
                                                else null,
                                            onDeleteDownload =
                                                if (!isPodcast) ({ viewModel.deleteDownload() })
                                                else null,
                                            onToggleFinished = headerOnToggleFinished,
                                            toggleFinishedEnabled = !isThisItemPlaying,
                                            onDownloadLongClick = onDownloadLongClick,
                                            moreActions = moreActions,
                                        )
                                    }
                                }
                                detailBody()
                            },
                        )
                    } else {
                        PortraitDetailLayout(
                            hero = PortraitHero.Cover(backdropChainOf(coverUrl?.withAbsWidth(600))),
                            listState = lazyListState,
                            header = {
                                ItemHeaderContent(
                                    item = currentItem,
                                    progress = progress,
                                    coverUrl = coverUrl,
                                    onPlay = onPlay,
                                    downloadInfo = if (!isPodcast) downloadInfo else null,
                                    onDownload =
                                        if (!isPodcast && canDownload)
                                            ({ viewModel.startDownload() })
                                        else null,
                                    onCancelDownload =
                                        if (!isPodcast) ({ viewModel.cancelDownload() }) else null,
                                    onDeleteDownload =
                                        if (!isPodcast) ({ viewModel.deleteDownload() }) else null,
                                    audibleRating = if (!isPodcast) audibleRating else null,
                                    onToggleFinished =
                                        if (!isPodcast) ({ viewModel.toggleItemFinished() })
                                        else null,
                                    toggleFinishedEnabled = !isThisItemPlaying,
                                    onDownloadLongClick = onDownloadLongClick,
                                    moreActions = moreActions,
                                )
                            },
                        ) {
                            detailBody()
                        }
                    }
                }

                uiState.error != null -> {
                    Text(
                        text = stringResource(R.string.abs_error_load_item),
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            if (selectedEpisodeIds != null) {
                EpisodeSelectionBar(
                    count = selectedEpisodeIds.size,
                    areAllFinished =
                        selectedEpisodeIds.isNotEmpty() &&
                            selectedEpisodeIds.all { episodeProgressMap[it]?.isFinished == true },
                    canSetFinished = selectedEpisodeIds.any { it != nowPlayingEpisodeId },
                    canDelete = rights.canDelete,
                    onSetFinished = viewModel.podcast::setSelectedFinished,
                    onDelete = viewModel.podcast::askToDeleteSelected,
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                            )
                            .fillMaxWidth(if (isLandscape) 0.5f else 1f)
                            .padding(bottom = playerClearance()),
                )
            }

            AnimatedVisibility(
                visible = uiState.error != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                AfinityErrorBanner(
                    message = uiState.error ?: "",
                    onAction = viewModel::refresh,
                    modifier =
                        Modifier.padding(16.dp)
                            .padding(WindowInsets.navigationBars.asPaddingValues()),
                )
            }
        }
    }

    if (showSortDialog) {
        SortOptionsDialog(
            options = EpisodeSortKey.entries,
            current = episodeSort.key,
            currentDescending = !episodeSort.ascending,
            optionLabel = { stringResource(it.labelRes) },
            title = stringResource(R.string.abs_sort_episodes_title),
            onDismiss = { showSortDialog = false },
            onSortSelected = { key, descending ->
                viewModel.setEpisodeSort(EpisodeSort(key, !descending))
                showSortDialog = false
            },
        )
    }
}

@Composable
private fun EpisodeSelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    AfinityTopBar(
        title = { AfinityTopAppBarTitle(stringResource(R.string.downloads_selected_fmt, count)) },
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.cd_downloads_exit_selection),
            )
        },
        actions = {
            TextButton(onClick = onSelectAll) {
                Text(stringResource(R.string.downloads_select_all))
            }
        },
        backgroundOpacity = { 1f },
    )
}

@Composable
private fun EpisodesHeader(
    count: Int?,
    onSortClick: (() -> Unit)?,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AbsSectionTitle(
            text = stringResource(R.string.season_episodes_title),
            trailing = count?.toString(),
            modifier = Modifier.weight(1f),
        )
        if (onSortClick != null) {
            IconButton(onClick = onSortClick) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrows_sort),
                    contentDescription = stringResource(R.string.cd_abs_sort),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        actions()
    }
}
