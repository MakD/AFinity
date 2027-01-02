package com.makd.afinity.ui.search

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinitySelectableChip
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.iconRes
import com.makd.afinity.ui.theme.CardDimensions

private const val TYPES_WORTH_A_LIST = 3

private val VideoLibraries = CollectionType.gallery + CollectionType.MusicVideos

private val SearchFilter.isFromOtherServer: Boolean
    get() = this == SearchFilter.AUDIOBOOKS || this == SearchFilter.REQUEST

@get:StringRes
private val SearchFilter.labelRes: Int
    get() =
        when (this) {
            SearchFilter.ALL -> R.string.search_type_everything
            SearchFilter.MOVIES -> R.string.section_movies
            SearchFilter.TV_SHOWS -> R.string.section_tv_shows
            SearchFilter.EPISODES -> R.string.section_episodes
            SearchFilter.BOX_SETS -> R.string.section_boxset
            SearchFilter.BOOKS -> R.string.section_books
            SearchFilter.VIDEOS -> R.string.section_videos
            SearchFilter.MUSIC -> R.string.section_music
            SearchFilter.REQUEST -> R.string.filter_request
            SearchFilter.AUDIOBOOKS -> R.string.filter_audiobooks
        }

@get:DrawableRes
private val SearchFilter.iconRes: Int
    get() =
        when (this) {
            SearchFilter.ALL -> R.drawable.ic_layout_grid
            SearchFilter.MOVIES -> R.drawable.ic_movie
            SearchFilter.TV_SHOWS -> R.drawable.ic_tv
            SearchFilter.EPISODES -> R.drawable.ic_episodes_list
            SearchFilter.BOX_SETS -> R.drawable.ic_collection
            SearchFilter.BOOKS -> R.drawable.ic_books
            SearchFilter.VIDEOS -> R.drawable.ic_video_outline
            SearchFilter.MUSIC -> R.drawable.ic_music
            SearchFilter.REQUEST -> R.drawable.ic_plus
            SearchFilter.AUDIOBOOKS -> R.drawable.ic_book_audio
        }

@get:StringRes
private val SearchFilter.summaryRes: Int?
    get() =
        when (this) {
            SearchFilter.AUDIOBOOKS -> R.string.search_type_audiobooks_summary
            SearchFilter.REQUEST -> R.string.search_type_request_summary
            else -> null
        }

@get:DrawableRes
private val AfinityCollection.searchIconRes: Int
    get() = if (type in CollectionType.gallery) R.drawable.ic_video_outline else type.iconRes

@get:DrawableRes
private val Library.searchIconRes: Int
    get() =
        if (mediaType.equals("podcast", ignoreCase = true)) R.drawable.ic_apple_podcast
        else R.drawable.ic_book_audio

private data class LibraryOption(
    val id: String,
    val name: String,
    @param:DrawableRes val iconRes: Int,
)

@Composable
internal fun SearchFilterRow(
    libraries: List<AfinityCollection>,
    selectedLibrary: AfinityCollection?,
    selectedFilter: SearchFilter,
    audiobookshelfLibraries: List<Library>,
    selectedAudiobookshelfLibraryId: String?,
    isJellyseerrAuthenticated: Boolean,
    isAudiobookshelfAuthenticated: Boolean,
    onLibrarySelected: (AfinityCollection?) -> Unit,
    onAudiobookshelfLibrarySelected: (String?) -> Unit,
    onFilterSelected: (SearchFilter) -> Unit,
) {
    val isAudiobooks = selectedFilter == SearchFilter.AUDIOBOOKS
    val types =
        remember(
            libraries,
            selectedLibrary,
            isJellyseerrAuthenticated,
            isAudiobookshelfAuthenticated,
        ) {
            searchTypes(
                libraries = libraries,
                selectedLibrary = selectedLibrary,
                hasAudiobooks = isAudiobookshelfAuthenticated,
                hasRequests = isJellyseerrAuthenticated,
            )
        }
    val libraryOptions =
        remember(libraries, audiobookshelfLibraries, selectedFilter) {
            when (selectedFilter) {
                SearchFilter.REQUEST -> emptyList()
                SearchFilter.AUDIOBOOKS ->
                    audiobookshelfLibraries.map { LibraryOption(it.id, it.name, it.searchIconRes) }
                else -> libraries.map { LibraryOption(it.id.toString(), it.name, it.searchIconRes) }
            }
        }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = CardDimensions.RowGutter)
                .padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (types.size >= TYPES_WORTH_A_LIST) {
            TypeChip(types = types, selected = selectedFilter, onSelect = onFilterSelected)
        }
        if (libraryOptions.size > 1) {
            LibraryChip(
                allLabel =
                    stringResource(
                        if (isAudiobooks) R.string.filter_all_audiobooks
                        else R.string.filter_all_libraries,
                    ),
                options = libraryOptions,
                selectedId =
                    if (isAudiobooks) selectedAudiobookshelfLibraryId
                    else selectedLibrary?.id?.toString(),
                onSelect = { id ->
                    if (isAudiobooks) {
                        onAudiobookshelfLibrarySelected(id)
                    } else {
                        onLibrarySelected(libraries.firstOrNull { it.id.toString() == id })
                    }
                },
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

private fun searchTypes(
    libraries: List<AfinityCollection>,
    selectedLibrary: AfinityCollection?,
    hasAudiobooks: Boolean,
    hasRequests: Boolean,
): List<SearchFilter> = buildList {
    add(SearchFilter.ALL)
    when (selectedLibrary?.type) {
        CollectionType.Movies -> {
            add(SearchFilter.MOVIES)
            add(SearchFilter.BOX_SETS)
        }
        CollectionType.TvShows -> {
            add(SearchFilter.TV_SHOWS)
            add(SearchFilter.EPISODES)
        }
        CollectionType.BoxSets -> add(SearchFilter.BOX_SETS)
        CollectionType.Books -> add(SearchFilter.BOOKS)
        CollectionType.MusicVideos,
        CollectionType.HomeVideos,
        CollectionType.Photos -> add(SearchFilter.VIDEOS)
        CollectionType.Music -> add(SearchFilter.MUSIC)
        CollectionType.Mixed -> {
            add(SearchFilter.MOVIES)
            add(SearchFilter.TV_SHOWS)
            add(SearchFilter.EPISODES)
        }
        else -> {
            add(SearchFilter.MOVIES)
            add(SearchFilter.TV_SHOWS)
            add(SearchFilter.EPISODES)
            add(SearchFilter.BOX_SETS)
            if (libraries.any { it.type == CollectionType.Music }) add(SearchFilter.MUSIC)
            if (libraries.any { it.type == CollectionType.Books }) add(SearchFilter.BOOKS)
            if (libraries.any { it.type in VideoLibraries }) add(SearchFilter.VIDEOS)
            if (hasAudiobooks) add(SearchFilter.AUDIOBOOKS)
            if (hasRequests) add(SearchFilter.REQUEST)
        }
    }
}

@Composable
private fun TypeChip(
    types: List<SearchFilter>,
    selected: SearchFilter,
    onSelect: (SearchFilter) -> Unit,
) {
    val firstFromOtherServer = types.firstOrNull { it.isFromOtherServer }
    MenuChip(
        text = stringResource(selected.labelRes),
        isSelected = selected != SearchFilter.ALL,
        actions =
            types.map { type ->
                DetailMenuAction(
                    label = stringResource(type.labelRes),
                    iconRes = type.iconRes,
                    onClick = { onSelect(type) },
                    dividerBefore = type == firstFromOtherServer,
                    supportingText = type.summaryRes?.let { stringResource(it) },
                    selected = type == selected,
                )
            },
    )
}

@Composable
private fun LibraryChip(
    allLabel: String,
    options: List<LibraryOption>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = options.firstOrNull { it.id == selectedId }
    val all =
        DetailMenuAction(
            label = allLabel,
            iconRes = R.drawable.ic_layout_grid,
            onClick = { onSelect(null) },
            selected = selected == null,
        )
    MenuChip(
        text = selected?.name ?: allLabel,
        isSelected = selected != null,
        actions =
            listOf(all) +
                options.mapIndexed { index, option ->
                    DetailMenuAction(
                        label = option.name,
                        iconRes = option.iconRes,
                        onClick = { onSelect(option.id) },
                        dividerBefore = index == 0,
                        selected = option == selected,
                    )
                },
        modifier = modifier,
    )
}

@Composable
private fun MenuChip(
    text: String,
    isSelected: Boolean,
    actions: List<DetailMenuAction>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        AfinitySelectableChip(
            text = text,
            isSelected = isSelected,
            onClick = { expanded = true },
            trailingIconRes = R.drawable.ic_keyboard_arrow_down,
        )
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}
