@file:androidx.annotation.OptIn(UnstableApi::class)

package com.makd.afinity.ui.tv.search

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.audiobookshelf.libraries.components.AudiobookCard
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.MediaRowSection
import com.makd.afinity.ui.components.SectionRowHeader
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.favorites.FavoriteTrackCard
import com.makd.afinity.ui.music.components.MusicAlbumCard
import com.makd.afinity.ui.music.components.MusicArtistCard
import com.makd.afinity.ui.music.components.MusicPlaylistCard
import com.makd.afinity.ui.music.components.musicArtistRowHeight
import com.makd.afinity.ui.music.components.musicPlaylistRowHeight
import com.makd.afinity.ui.music.library.startMusicService
import com.makd.afinity.ui.music.player.MusicPlayerViewModel
import com.makd.afinity.ui.requests.DiscoverMediaCard
import com.makd.afinity.ui.requests.SeerrImages
import com.makd.afinity.ui.search.SearchActions
import com.makd.afinity.ui.theme.CardDimensions
import java.util.UUID

@Composable
internal fun TvSearchRows(
    results: TvSearchResults,
    listState: LazyListState,
    searchRun: Int,
    otherTitle: String,
    imageBase: String?,
    actions: SearchActions,
    onEpisodeClick: (AfinityEpisode) -> Unit,
    onTrackPlay: () -> Unit,
    onTrackFavorite: (UUID) -> Unit,
    playerViewModel: MusicPlayerViewModel,
) {
    val context = LocalContext.current
    val posterWidth = CardDimensions.posterCardWidth
    val landscapeWidth = CardDimensions.landscapeCardWidth
    val squareRowHeight = CardDimensions.rowHeight(posterWidth, CardDimensions.ASPECT_RATIO_SQUARE)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp + playerClearance()),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowSectionGap),
    ) {
        mediaRow(
            key = "movies_$searchRun",
            titleRes = R.string.section_movies,
            items = results.movies,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "shows_$searchRun",
            titleRes = R.string.section_tv_shows,
            items = results.shows,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "episodes_$searchRun",
            titleRes = R.string.section_episodes,
            items = results.episodes,
            cardWidth = landscapeWidth,
            onItemClick = { item -> if (item is AfinityEpisode) onEpisodeClick(item) },
        )
        mediaRow(
            key = "collections_$searchRun",
            titleRes = R.string.section_boxset,
            items = results.collections,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "audiobooks_$searchRun",
            titleRes = R.string.section_audiobooks,
            items = results.audiobooks,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "videos_$searchRun",
            titleRes = R.string.section_videos,
            items = results.videos,
            cardWidth = landscapeWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "photo_albums_$searchRun",
            titleRes = R.string.filter_format_albums,
            items = results.photoAlbums,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )
        mediaRow(
            key = "photos_$searchRun",
            titleRes = R.string.filter_format_photos,
            items = results.photos,
            cardWidth = posterWidth,
            onItemClick = actions.onItemClick,
        )

        if (results.others.isNotEmpty()) {
            item(key = "others_$searchRun") {
                MediaRowSection(
                    title = otherTitle,
                    items = results.others,
                    onItemClick = actions.onItemClick,
                    cardWidth = posterWidth,
                )
            }
        }

        if (results.albums.isNotEmpty()) {
            item(key = "albums_$searchRun") {
                TvSearchRow(
                    title = stringResource(R.string.music_tab_albums),
                    rowHeight = squareRowHeight,
                ) {
                    items(results.albums, key = { it.id }) { album ->
                        MusicAlbumCard(
                            album = album,
                            onClick = { actions.onMusicAlbumClick(album.id.toString()) },
                            modifier = Modifier.width(posterWidth),
                            coverPlace = "search",
                        )
                    }
                }
            }
        }

        if (results.artists.isNotEmpty()) {
            item(key = "artists_$searchRun") {
                TvSearchRow(
                    title = stringResource(R.string.music_tab_artists),
                    rowHeight = musicArtistRowHeight(posterWidth),
                ) {
                    items(results.artists, key = { it.id }) { artist ->
                        MusicArtistCard(
                            name = artist.name,
                            imageUrl = artist.images.primary?.toString(),
                            blurHash = artist.images.primaryImageBlurHash,
                            onClick = { actions.onMusicArtistClick(artist) },
                            size = posterWidth,
                        )
                    }
                }
            }
        }

        if (results.tracks.isNotEmpty()) {
            item(key = "tracks_$searchRun") {
                TvSearchRow(
                    title = stringResource(R.string.music_tab_tracks),
                    rowHeight = squareRowHeight,
                ) {
                    items(results.tracks, key = { it.id }) { track ->
                        FavoriteTrackCard(
                            track = track,
                            isPlaying = false,
                            onClick = {
                                onTrackPlay()
                                startMusicService(context)
                                playerViewModel.playQueue(
                                    results.tracks,
                                    results.tracks.indexOf(track),
                                )
                            },
                            onInstantMix = {
                                onTrackPlay()
                                startMusicService(context)
                                playerViewModel.playInstantMix(track.id)
                            },
                            onAddNext = { playerViewModel.addNext(listOf(track)) },
                            onAddLast = { playerViewModel.addLast(listOf(track)) },
                            onFavorite = { onTrackFavorite(track.id) },
                        )
                    }
                }
            }
        }

        if (results.playlists.isNotEmpty()) {
            item(key = "playlists_$searchRun") {
                TvSearchRow(
                    title = stringResource(R.string.music_tab_playlists),
                    rowHeight = musicPlaylistRowHeight(posterWidth),
                ) {
                    items(results.playlists, key = { it.id }) { playlist ->
                        MusicPlaylistCard(
                            playlist = playlist,
                            onClick = { actions.onMusicPlaylistClick(playlist.id.toString()) },
                            modifier = Modifier.width(posterWidth),
                        )
                    }
                }
            }
        }

        if (results.requests.isNotEmpty()) {
            item(key = "requests_$searchRun") {
                SeerrImages {
                    TvSearchRow(
                        title = stringResource(R.string.section_discover_request),
                        rowHeight =
                            CardDimensions.rowHeight(
                                posterWidth,
                                CardDimensions.ASPECT_RATIO_PORTRAIT,
                            ),
                    ) {
                        items(results.requests, key = { "${it.mediaType}_${it.id}" }) { item ->
                            DiscoverMediaCard(
                                item = item,
                                onClick = { actions.onSeerrMediaClick(item) },
                                cardWidth = posterWidth,
                            )
                        }
                    }
                }
            }
        }

        if (results.audiobookshelfItems.isNotEmpty()) {
            item(key = "audiobookshelf_$searchRun") {
                TvSearchRow(
                    title = stringResource(R.string.section_audiobooks_podcasts),
                    rowHeight = squareRowHeight,
                ) {
                    items(results.audiobookshelfItems, key = { it.id }) { item ->
                        AudiobookCard(
                            item = item,
                            imageBase = imageBase,
                            onClick = { actions.onAudiobookshelfItemClick(item.id) },
                            modifier = Modifier.width(posterWidth),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.mediaRow(
    key: String,
    @StringRes titleRes: Int,
    items: List<AfinityItem>,
    cardWidth: Dp,
    onItemClick: (AfinityItem) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = key) {
        MediaRowSection(
            title = stringResource(titleRes),
            items = items,
            onItemClick = onItemClick,
            cardWidth = cardWidth,
        )
    }
}

@Composable
private fun TvSearchRow(title: String, rowHeight: Dp, cards: LazyListScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = CardDimensions.RowGutter),
        verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap),
    ) {
        SectionRowHeader(title = title)
        CardRow(modifier = Modifier.height(rowHeight), content = cards)
    }
}
