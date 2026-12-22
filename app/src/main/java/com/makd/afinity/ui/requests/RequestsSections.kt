package com.makd.afinity.ui.requests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.R.drawable
import com.makd.afinity.data.models.jellyseerr.GenreSliderItem
import com.makd.afinity.data.models.jellyseerr.JellyseerrRequest
import com.makd.afinity.data.models.jellyseerr.MediaDownloads
import com.makd.afinity.data.models.jellyseerr.Network
import com.makd.afinity.data.models.jellyseerr.SearchResultItem
import com.makd.afinity.data.models.jellyseerr.SeerrMediaKey
import com.makd.afinity.data.models.jellyseerr.Studio
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.afinitySectionChevronSize
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.home.components.MediaRowSkeleton
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.landscapeWidth
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import com.makd.afinity.ui.utils.tvFocusUnderline

@Composable
fun MyRequestsSection(
    requests: List<JellyseerrRequest>,
    baseUrl: String?,
    isAdmin: Boolean,
    onRequestClick: (JellyseerrRequest) -> Unit,
    onApprove: (Int) -> Unit,
    onDecline: (Int) -> Unit,
    onRequestVisible: (JellyseerrRequest) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    downloads: Map<SeerrMediaKey, MediaDownloads> = emptyMap(),
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_recent_requests))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(items = requests, key = { request -> "request_${request.id}" }) { request ->
                LaunchedEffect(request.id) { onRequestVisible(request) }
                val download = remember(request, downloads) { request.downloadSummary(downloads) }
                RequestCard(
                    request = request,
                    baseUrl = baseUrl,
                    isAdmin = isAdmin,
                    onClick = { onRequestClick(request) },
                    onApprove = { onApprove(request.id) },
                    onDecline = { onDecline(request.id) },
                    cardWidth = cardWidth,
                    download = download,
                )
            }
        }
    }
}

@Composable
fun AvailableRequestsSection(
    requests: List<DisplayRequest>,
    onRequestClick: (JellyseerrRequest) -> Unit,
    onRequestVisible: (JellyseerrRequest) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val cardWidth = widthSizeClass.portraitWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_PORTRAIT)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_available_requests))

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(
                items = requests,
                key = { displayItem -> "available_request_${displayItem.request.id}" },
            ) { displayItem ->
                LaunchedEffect(displayItem.request.id) { onRequestVisible(displayItem.request) }

                AvailableRequestCard(
                    request = displayItem,
                    onClick = { onRequestClick(displayItem.request) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
fun DiscoverSection(
    title: String,
    items: List<SearchResultItem>,
    onItemClick: (SearchResultItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    onViewAllClick: (() -> Unit)? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = CardDimensions.RowGutter,
    onItemVisible: ((SearchResultItem) -> Unit)? = null,
) {
    val cardWidth = widthSizeClass.portraitWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_PORTRAIT)

    Column(modifier = modifier.padding(horizontal = horizontalPadding)) {
        DiscoverSectionHeader(
            title = title,
            onViewAllClick = onViewAllClick,
            reserveViewAll = onViewAllClick != null,
        )

        CardRow(modifier = Modifier.height(fixedRowHeight)) {
            items(
                items = items,
                key = { item -> "${title.replace(" ", "_")}_${item.mediaType}_${item.id}" },
            ) { item ->
                if (onItemVisible != null) {
                    LaunchedEffect(item.mediaType, item.id) { onItemVisible(item) }
                }
                DiscoverMediaCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
private fun DiscoverSectionHeader(
    title: String,
    onViewAllClick: (() -> Unit)?,
    reserveViewAll: Boolean,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = if (reserveViewAll) 4.dp else 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = afinitySectionTitleStyle(),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).tvFocusUnderline(interactionSource),
        )

        if (reserveViewAll) {
            Box(
                modifier =
                    Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                        .then(
                            if (onViewAllClick != null) {
                                Modifier.clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = onViewAllClick,
                                )
                            } else {
                                Modifier
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                if (onViewAllClick != null) {
                    Icon(
                        painter = painterResource(id = drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.cd_view_all),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(afinitySectionChevronSize()),
                    )
                }
            }
        }
    }
}

@Composable
fun DiscoverSectionSkeleton(
    title: String,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val cardWidth = widthSizeClass.portraitWidth
    val fixedRowHeight = CardDimensions.rowHeight(cardWidth, CardDimensions.ASPECT_RATIO_PORTRAIT)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        DiscoverSectionHeader(title = title, onViewAllClick = null, reserveViewAll = true)
        MediaRowSkeleton(cardWidth = cardWidth, height = fixedRowHeight)
    }
}

@Composable
fun GenresSectionSkeleton(
    title: String,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val cardHeight =
        CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = title)
        MediaRowSkeleton(
            cardWidth = cardWidth,
            height = cardHeight,
            aspectRatio = CardDimensions.ASPECT_RATIO_LANDSCAPE,
            showText = false,
        )
    }
}

@Composable
fun StudiosSection(
    studios: List<Studio>,
    onStudioClick: (Studio) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val cardHeight =
        CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_studios))

        CardRow(modifier = Modifier.height(cardHeight)) {
            items(items = studios, key = { studio -> "studio_${studio.id}" }) { studio ->
                StudioCard(
                    studio = studio,
                    onClick = { onStudioClick(studio) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
fun NetworksSection(
    networks: List<Network>,
    onNetworkClick: (Network) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val cardHeight =
        CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_networks))

        CardRow(modifier = Modifier.height(cardHeight)) {
            items(items = networks, key = { network -> "network_${network.id}" }) { network ->
                NetworkCard(
                    network = network,
                    onClick = { onNetworkClick(network) },
                    cardWidth = cardWidth,
                )
            }
        }
    }
}

@Composable
fun MovieGenresSection(
    genres: List<GenreSliderItem>,
    onGenreClick: (GenreSliderItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    genreBackdrops: Map<Int, String> = emptyMap(),
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val cardHeight =
        CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    val labelStyle = rememberGenreLabelStyle(genres, cardWidth)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_movie_genres))

        CardRow(modifier = Modifier.height(cardHeight)) {
            items(items = genres, key = { genre -> "movie_genre_${genre.id}" }) { genre ->
                GenreCard(
                    genre = genre,
                    onClick = { onGenreClick(genre) },
                    backdropUrl = genreBackdrops[genre.id],
                    cardWidth = cardWidth,
                    labelStyle = labelStyle,
                )
            }
        }
    }
}

@Composable
fun TvGenresSection(
    genres: List<GenreSliderItem>,
    onGenreClick: (GenreSliderItem) -> Unit,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
    genreBackdrops: Map<Int, String> = emptyMap(),
) {
    val cardWidth = widthSizeClass.landscapeWidth
    val cardHeight =
        CardDimensions.calculateHeight(cardWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)

    val labelStyle = rememberGenreLabelStyle(genres, cardWidth)

    Column(modifier = modifier.padding(horizontal = CardDimensions.RowGutter)) {
        HomeSectionHeader(title = stringResource(R.string.section_tv_genres))

        CardRow(modifier = Modifier.height(cardHeight)) {
            items(items = genres, key = { genre -> "tv_genre_${genre.id}" }) { genre ->
                GenreCard(
                    genre = genre,
                    onClick = { onGenreClick(genre) },
                    backdropUrl = genreBackdrops[genre.id],
                    cardWidth = cardWidth,
                    labelStyle = labelStyle,
                )
            }
        }
    }
}
