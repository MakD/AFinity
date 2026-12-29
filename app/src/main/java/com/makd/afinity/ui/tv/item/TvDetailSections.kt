@file:OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.item

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.paging.compose.LazyPagingItems
import com.makd.afinity.R
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.external.ExternalTitles
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.navigation.LocalShowAwards
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.item.ItemDetailActions
import com.makd.afinity.ui.item.ItemDetailUiState
import com.makd.afinity.ui.item.ItemDetailViewModel
import com.makd.afinity.ui.item.MissingSeasons
import com.makd.afinity.ui.item.RelatedRow
import com.makd.afinity.ui.item.components.ChaptersSection
import com.makd.afinity.ui.item.components.MusicVideoCredits
import com.makd.afinity.ui.item.components.PartsSection
import com.makd.afinity.ui.item.components.SeasonsSection
import com.makd.afinity.ui.item.components.boxSetContentItems
import com.makd.afinity.ui.item.components.episodeSkeletonCount
import com.makd.afinity.ui.item.components.episodesItems
import com.makd.afinity.ui.item.components.shared.AwardsHeadlineBar
import com.makd.afinity.ui.item.components.shared.CastSection
import com.makd.afinity.ui.item.components.shared.DetailFactsPanel
import com.makd.afinity.ui.item.components.shared.GuestStarSection
import com.makd.afinity.ui.item.components.shared.InCollectionsSection
import com.makd.afinity.ui.item.components.shared.NextUpSection
import com.makd.afinity.ui.item.components.shared.PlaybackSelection
import com.makd.afinity.ui.item.components.shared.ReviewsSection
import com.makd.afinity.ui.item.components.shared.SimilarItemsSection
import com.makd.afinity.ui.item.components.shared.SpecialFeaturesSection
import com.makd.afinity.ui.item.components.shared.WhereToWatchStrip
import com.makd.afinity.ui.item.components.shared.awardsHeadlineFor
import com.makd.afinity.ui.item.components.shared.detailItem
import com.makd.afinity.ui.item.components.shared.hasDetailFacts
import com.makd.afinity.ui.item.playSpecialFeature
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.components.LocalTvCardActions
import com.makd.afinity.ui.utils.quietScrollStopOnTv
import org.jellyfin.sdk.model.api.MediaStreamType

private val NoPadding = 0.dp
private val FactsSpacing = 12.dp

internal fun LazyListScope.tvDetailSections(
    item: AfinityItem,
    uiState: ItemDetailUiState,
    selectedSourceId: String?,
    episodes: LazyPagingItems<AfinityEpisode>?,
    relatedRows: List<RelatedRow>,
    missingCollectionParts: ExternalTitles?,
    missingSeasons: MissingSeasons?,
    isOffline: Boolean,
    actions: ItemDetailActions,
    onPlayClick: (AfinityItem, PlaybackSelection?) -> Unit,
    viewModel: ItemDetailViewModel,
    context: Context,
    widthSizeClass: WindowWidthSizeClass,
    onEpisodeFocusChange: (AfinityEpisode?) -> Unit,
) {
    val openPerson = if (isOffline) null else actions.onPersonClick
    val openArtist = if (isOffline) null else actions.onMusicArtistClick
    val openAlbum = if (isOffline) null else actions.onMusicAlbumClick

    when (item) {
        is AfinityShow -> {
            uiState.nextEpisode?.let { episode ->
                detailItem("next_up", NoPadding) {
                    val cardActions = LocalTvCardActions.current
                    val seriesPageActions = remember(cardActions) { cardActions?.withoutSeries() }
                    CompositionLocalProvider(LocalTvCardActions provides seriesPageActions) {
                        NextUpSection(
                            episode = episode,
                            onEpisodeClick = { playSpecialFeature(it, context) },
                            widthSizeClass = widthSizeClass,
                            onEpisodeMoreClick = { viewModel.selectEpisode(it) },
                        )
                    }
                }
            }
            if (uiState.seasons.isNotEmpty()) {
                detailItem("seasons", NoPadding) {
                    SeasonsSection(
                        seasons = uiState.seasons,
                        missingSeasons = missingSeasons,
                        onSeasonClick = actions.onSeasonClick,
                        widthSizeClass = widthSizeClass,
                    )
                }
            }
        }
        is AfinitySeason ->
            if (episodes != null) {
                episodesItems(
                    lazyEpisodeItems = episodes,
                    skeletonCount = item.episodeSkeletonCount(),
                    onEpisodeClick = { viewModel.selectEpisode(it) },
                    layout = EpisodeLayout.HORIZONTAL,
                    widthSizeClass = widthSizeClass,
                    horizontalPadding = NoPadding,
                    startEpisodeId = uiState.nextEpisode?.id,
                    onEpisodeFocusChange = onEpisodeFocusChange,
                )
            }
        is AfinityBoxSet ->
            boxSetContentItems(
                boxSetItems = uiState.boxSetItems,
                albums = uiState.boxSetAlbums,
                artists = uiState.boxSetArtists,
                tracks = uiState.boxSetTracks,
                load = uiState.boxSetLoad,
                onItemClick = { child ->
                    if (child is AfinityEpisode) viewModel.selectEpisode(child)
                    else actions.onItemClick(child)
                },
                onAlbumClick = openAlbum,
                onArtistClick = openArtist,
                onTrackFavorite = { track -> viewModel.toggleBoxSetTrackFavorite(track.id) },
                onRetry = { viewModel.retryBoxSetItems() },
                missingParts = missingCollectionParts,
                onMissingPartClick = actions.onNavigateToSeerrMedia,
                widthSizeClass = widthSizeClass,
                horizontalPadding = NoPadding,
            )
        is AfinityMusicVideo ->
            if (item.artists.isNotEmpty() || item.album != null) {
                detailItem("music_video_credits", NoPadding) {
                    MusicVideoCredits(
                        video = item,
                        onArtistClick = openArtist,
                        onAlbumClick = openAlbum,
                    )
                }
            }
        else -> Unit
    }

    if (uiState.movieParts.isNotEmpty()) {
        detailItem("parts", NoPadding) {
            PartsSection(
                parts = uiState.movieParts,
                onPartClick = { part -> onPlayClick(part, null) },
                widthSizeClass = widthSizeClass,
            )
        }
    }

    detailItem("cast", NoPadding) {
        CastSection(
            item = item,
            onPersonClick = openPerson,
            widthSizeClass = widthSizeClass,
            cardWidth = CardDimensions.tvPeopleCardWidth,
        )
    }

    detailItem("guest_stars", NoPadding) {
        GuestStarSection(
            item = item,
            onPersonClick = openPerson,
            widthSizeClass = widthSizeClass,
            cardWidth = CardDimensions.tvPeopleCardWidth,
        )
    }

    val chapters = uiState.chaptersFor(item, selectedSourceId)
    if (chapters.isNotEmpty()) {
        detailItem("chapters", NoPadding) {
            ChaptersSection(
                chapters = chapters,
                itemId = item.id,
                imageBase = viewModel.getImageBase(),
                onChapterClick = { startPositionMs ->
                    onPlayClick(item, item.chapterSelection(selectedSourceId, startPositionMs))
                },
                widthSizeClass = widthSizeClass,
            )
        }
    }

    detailItem("special_features", NoPadding) {
        SpecialFeaturesSection(
            specialFeatures = uiState.extras,
            onItemClick = { playSpecialFeature(it, context) },
            widthSizeClass = widthSizeClass,
        )
    }

    detailItem("facts", NoPadding) {
        TvFacts(item = item, uiState = uiState, selectedSourceId = selectedSourceId)
    }

    detailItem("in_collections", NoPadding) {
        InCollectionsSection(
            boxSets = uiState.containingBoxSets,
            onBoxSetClick = { actions.onItemClick(it) },
            curatedLists = if (isOffline) emptyList() else uiState.curatedLists,
            onCuratedListClick = actions.onCuratedListClick,
            widthSizeClass = widthSizeClass,
        )
    }

    if (
        item !is AfinityBoxSet && item !is AfinityVideoPlaylist && uiState.similarItems.isNotEmpty()
    ) {
        detailItem("similar", NoPadding) {
            SimilarItemsSection(
                items = uiState.similarItems,
                onItemClick = actions.onItemClick,
                widthSizeClass = widthSizeClass,
            )
        }
    }

    relatedRows.forEach { row ->
        detailItem("related_${row.kind.name}", NoPadding) {
            SimilarItemsSection(
                items = row.items,
                onItemClick = actions.onItemClick,
                widthSizeClass = widthSizeClass,
                title =
                    stringResource(
                        when (row.kind) {
                            RelatedRow.Kind.STARRING -> R.string.related_starring_fmt
                            RelatedRow.Kind.GENRE -> R.string.related_more_in_genre_fmt
                        },
                        row.subject,
                    ),
            )
        }
    }

    detailItem("reviews", NoPadding) {
        if (LocalShowRatings.current) ReviewsSection(reviews = uiState.tmdbReviews)
    }
}

@Composable
private fun TvFacts(item: AfinityItem, uiState: ItemDetailUiState, selectedSourceId: String?) {
    val hasFacts = remember(item, selectedSourceId) { hasDetailFacts(item, selectedSourceId) }
    val awards = uiState.wikidataAwards
    val headline = awardsHeadlineFor(uiState.omdbAwards, awards)
    val hasAwards = LocalShowAwards.current && (headline != null || awards?.found == true)
    val providers = uiState.watchProviders?.takeIf { it.hasAny }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FactsSpacing),
    ) {
        if (hasFacts) {
            Box(modifier = Modifier.weight(1f)) {
                DetailFactsPanel(
                    item = item,
                    selectedSourceId = selectedSourceId,
                    modifier = Modifier.quietScrollStopOnTv(),
                    showExternalLinks = false,
                )
            }
        }
        if (hasAwards || providers != null) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FactsSpacing),
            ) {
                if (hasAwards) AwardsHeadlineBar(headline = headline, awards = awards)
                if (providers != null) WhereToWatchStrip(providers = providers)
            }
        }
    }
}

private fun AfinityItem.chapterSelection(
    selectedSourceId: String?,
    startPositionMs: Long,
): PlaybackSelection {
    val source = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()
    return PlaybackSelection(
        mediaSourceId = source?.id ?: "",
        audioStreamIndex = null,
        subtitleStreamIndex = null,
        videoStreamIndex =
            source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.VIDEO }?.index ?: 0,
        startPositionMs = startPositionMs,
        explicitStart = true,
    )
}
