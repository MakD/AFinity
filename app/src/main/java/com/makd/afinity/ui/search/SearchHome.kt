package com.makd.afinity.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.TvGridCard
import com.makd.afinity.ui.components.TvGridFocus
import com.makd.afinity.ui.components.afinitySectionTitleStyle
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberTvGridFocus
import com.makd.afinity.ui.components.tvGridFocus
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalIsTelevision

private const val RECENT_ROWS = 3

private val TileGap = 8.dp
private val TextButtonInset = 12.dp

internal class RecentSearches(
    val queries: List<String>,
    val onOpen: (String) -> Unit,
    val onRemove: (String) -> Unit,
    val onClear: () -> Unit,
)

@Composable
internal fun SearchHomeContent(
    recentSearches: RecentSearches,
    genres: List<String>,
    onGenreClick: (String) -> Unit,
    isAudiobookshelf: Boolean = false,
    headerAction: (@Composable () -> Unit)? = null,
) {
    val recentCount = recentSearches.queries.size
    val gridState = rememberLazyGridState()
    val tvFocus = rememberTvGridFocus(gridState)
    LazyVerticalGrid(
        columns = CardDimensions.landscapeGridCells(followCardSize = false),
        modifier = Modifier.fillMaxSize().tvGridFocus(tvFocus),
        state = gridState,
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalArrangement = Arrangement.spacedBy(TileGap),
        contentPadding =
            PaddingValues(
                start = CardDimensions.RowGutter,
                top = 8.dp,
                end = CardDimensions.RowGutter,
                bottom = 16.dp + playerClearance(),
            ),
    ) {
        if (recentCount > 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RecentSearchesSection(
                    recentSearches = recentSearches,
                    tvFocus = tvFocus,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }

        if (genres.isNotEmpty() || headerAction != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchSectionHeader(
                    title =
                        if (genres.isEmpty()) {
                            ""
                        } else {
                            stringResource(R.string.library_filter_genres)
                        },
                    modifier = Modifier.padding(bottom = 4.dp),
                    action = headerAction,
                )
            }
        }

        itemsIndexed(genres, key = { _, genre -> genre }) { index, genre ->
            TvGridCard(tvFocus, recentCount + index) {
                GenreTile(
                    genre = genre,
                    iconRes = genreIcon(genre, isAudiobookshelf),
                    onClick = { onGenreClick(genre) },
                )
            }
        }
    }
}

@Composable
internal fun SurpriseMeButton(onClick: () -> Unit) {
    HeaderTextButton(
        text = stringResource(R.string.random_item_surprise),
        onClick = onClick,
        iconRes = R.drawable.ic_dice5,
    )
}

@Composable
private fun HeaderTextButton(text: String, onClick: () -> Unit, @DrawableRes iconRes: Int? = null) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.wrapContentHeight(unbounded = true).offset(x = TextButtonInset),
        contentPadding = PaddingValues(horizontal = TextButtonInset, vertical = 8.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text = text, maxLines = 1)
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val titleStyle = afinitySectionTitleStyle()
    val titleHeight = with(LocalDensity.current) { titleStyle.lineHeight.toDp() }
    Row(
        modifier = modifier.fillMaxWidth().height(titleHeight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = titleStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

@Composable
private fun GenreTile(genre: String, @DrawableRes iconRes: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = genre,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentSearchesSection(
    recentSearches: RecentSearches,
    tvFocus: TvGridFocus?,
    modifier: Modifier = Modifier,
) {
    val isOneLine = LocalIsTelevision.current || isLandscapeWindow()
    Column(modifier = modifier) {
        SearchSectionHeader(title = stringResource(R.string.search_recent)) {
            HeaderTextButton(
                text = stringResource(R.string.action_clear),
                onClick = recentSearches.onClear,
            )
        }
        if (isOneLine) {
            RecentSearchLine(recentSearches = recentSearches, tvFocus = tvFocus)
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            recentSearches.queries.take(RECENT_ROWS).forEach { query ->
                key(query) {
                    RecentSearchRow(
                        query = query,
                        onOpen = { recentSearches.onOpen(query) },
                        onRemove = { recentSearches.onRemove(query) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSearchRow(query: String, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onOpen),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecentIcon(modifier = Modifier.size(20.dp))
        Text(
            text = query,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove, modifier = Modifier.offset(x = 16.dp)) { RemoveIcon() }
    }
}

@Composable
private fun RecentSearchLine(recentSearches: RecentSearches, tvFocus: TvGridFocus?) {
    val isTelevision = LocalIsTelevision.current
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(top = CardDimensions.RowTitleGap)
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        recentSearches.queries.forEachIndexed { index, query ->
            key(query) {
                TvGridCard(tvFocus, index) {
                    RecentSearchPill(
                        query = query,
                        onOpen = { recentSearches.onOpen(query) },
                        onRemove = if (isTelevision) null else ({ recentSearches.onRemove(query) }),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSearchPill(query: String, onOpen: () -> Unit, onRemove: (() -> Unit)?) {
    Surface(
        onClick = onOpen,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier =
                Modifier.heightIn(min = 36.dp)
                    .padding(start = 14.dp, end = if (onRemove == null) 14.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecentIcon(modifier = Modifier.size(16.dp))
            Text(
                text = query,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) { RemoveIcon() }
            }
        }
    }
}

@Composable
private fun RecentIcon(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(id = R.drawable.ic_tabler_history),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun RemoveIcon() {
    Icon(
        painter = painterResource(id = R.drawable.ic_close),
        contentDescription = stringResource(R.string.action_remove),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}

@DrawableRes
private fun genreIcon(genre: String, isAudiobookshelf: Boolean): Int {
    val normalizedGenre = genre.lowercase().replace("science-fiction", "science fiction")
    return when {
        normalizedGenre == "action" || normalizedGenre.startsWith("action") -> R.drawable.ic_boom
        normalizedGenre == "comedy" || normalizedGenre.contains("humor") -> R.drawable.ic_comedy
        normalizedGenre == "drama" -> R.drawable.ic_theater
        normalizedGenre == "horror" -> R.drawable.ic_horror
        normalizedGenre == "thriller" -> R.drawable.ic_bolt
        normalizedGenre == "romance" || normalizedGenre.contains("romance") ->
            R.drawable.ic_favorite
        normalizedGenre == "sci-fi" ||
            normalizedGenre.contains("science fiction") ||
            normalizedGenre.contains("sci-fi") -> R.drawable.ic_alien
        normalizedGenre == "fantasy" || normalizedGenre.startsWith("fantasy") ->
            R.drawable.ic_auto_awesome
        normalizedGenre == "documentary" -> R.drawable.ic_article
        normalizedGenre == "animation" -> R.drawable.ic_animation
        normalizedGenre == "family" || normalizedGenre.contains("family") ->
            R.drawable.ic_users_group
        normalizedGenre == "adventure" || normalizedGenre.contains("adventure") ->
            R.drawable.ic_adventure
        normalizedGenre == "crime" -> R.drawable.ic_security
        normalizedGenre == "mystery" || normalizedGenre.contains("mystery") -> R.drawable.ic_mystery
        normalizedGenre == "western" -> R.drawable.ic_cactus
        normalizedGenre == "war" || normalizedGenre.contains("military") -> R.drawable.ic_war
        normalizedGenre == "music" -> R.drawable.ic_music_heart
        normalizedGenre == "sport" || normalizedGenre == "sports" -> R.drawable.ic_sports
        normalizedGenre == "biography" ||
            normalizedGenre.contains("biograph") ||
            normalizedGenre.contains("memoir") -> R.drawable.ic_person_heart
        normalizedGenre == "history" || normalizedGenre.startsWith("history") ->
            R.drawable.ic_history
        normalizedGenre.contains("fiction") || normalizedGenre.contains("literary") ->
            R.drawable.ic_book_audio
        normalizedGenre.contains("children") || normalizedGenre.contains("young adult") ->
            R.drawable.ic_users_group
        normalizedGenre.contains("erotica") -> R.drawable.ic_favorite
        normalizedGenre.contains("art") -> R.drawable.ic_auto_awesome
        normalizedGenre.contains("entertainment") -> R.drawable.ic_theater
        else -> if (isAudiobookshelf) R.drawable.ic_book_audio else R.drawable.ic_movie
    }
}
