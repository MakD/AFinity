package com.makd.afinity.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.media.BookLibraryComposition
import com.makd.afinity.data.models.media.LibraryFeature
import com.makd.afinity.data.models.media.LibraryFilterOptions
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryFormatFilter
import com.makd.afinity.data.models.media.LibraryLanguageOption
import com.makd.afinity.data.models.media.PersonRoleFilter
import com.makd.afinity.data.models.media.SeriesStatusFilter
import com.makd.afinity.data.models.media.VideoTypeFilter
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.filter.FilterAccordionSection
import com.makd.afinity.ui.components.filter.FilterDialog
import com.makd.afinity.ui.components.filter.SearchableChipMultiSelect

data class LibraryFilterCapabilities(
    val genres: Boolean,
    val ratings: Boolean,
    val tags: Boolean,
    val years: Boolean,
    val videoType: Boolean,
    val seriesStatus: Boolean,
    val features: Boolean = true,
    val languages: Boolean = true,
    val studios: Boolean = false,
    val played: Boolean = true,
    val resumable: Boolean = true,
    val favorites: Boolean = true,
    val watchlist: Boolean = true,
    val readingStatus: Boolean = false,
    val listeningStatus: Boolean = false,
    val formats: Boolean = false,
    val galleryFormats: Boolean = false,
    val channelFormats: Boolean = false,
    val playlistFormats: Boolean = false,
    val roles: Boolean = false,
) {
    val hasStatus: Boolean
        get() = played || resumable || favorites || watchlist

    val hasFormats: Boolean
        get() = formats || galleryFormats || channelFormats || playlistFormats
}

@Composable
private fun LanguageFilterSection(
    sectionKey: String,
    title: String,
    hint: String,
    anyLabel: String,
    available: List<LibraryLanguageOption>,
    selectedCodes: Set<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelectionChange: (Set<String>) -> Unit,
    onQueryConsumed: () -> Unit,
) {
    val selected = available.filter { it.code in selectedCodes }
    val suggestions = available.filter {
        it.code !in selectedCodes && (query.isBlank() || it.name.contains(query, ignoreCase = true))
    }

    FilterAccordionSection(
        title = title,
        summary = if (selected.isEmpty()) anyLabel else selected.joinToString(", ") { it.name },
        expanded = expanded,
        onToggle = onToggle,
    ) {
        SearchableChipMultiSelect(
            label = null,
            placeholder = hint,
            query = query,
            onQueryChange = onQueryChange,
            suggestions = suggestions,
            suggestionLabel = { it.name },
            onSuggestionSelected = { option ->
                onSelectionChange(selectedCodes + option.code)
                onQueryConsumed()
            },
            selected = selected,
            selectedLabel = { it.name },
            onRemoveSelected = { option -> onSelectionChange(selectedCodes - option.code) },
            onClearAll = { onSelectionChange(emptySet()) },
            showSuggestionsInitially = true,
        )
    }
}

private val PersonRoleFilter.labelRes: Int
    get() =
        when (this) {
            PersonRoleFilter.ACTOR -> R.string.admin_person_type_actor
            PersonRoleFilter.GUEST_STAR -> R.string.admin_person_type_guest_star
            PersonRoleFilter.DIRECTOR -> R.string.admin_person_type_director
            PersonRoleFilter.WRITER -> R.string.admin_person_type_writer
            PersonRoleFilter.PRODUCER -> R.string.admin_person_type_producer
            PersonRoleFilter.CREATOR -> R.string.admin_person_type_creator
            PersonRoleFilter.COMPOSER -> R.string.admin_person_type_composer
            PersonRoleFilter.CONDUCTOR -> R.string.person_kind_conductor
            PersonRoleFilter.LYRICIST -> R.string.person_kind_lyricist
            PersonRoleFilter.ARRANGER -> R.string.person_kind_arranger
            PersonRoleFilter.ENGINEER -> R.string.person_kind_engineer
            PersonRoleFilter.MIXER -> R.string.person_kind_mixer
            PersonRoleFilter.REMIXER -> R.string.person_kind_remixer
            PersonRoleFilter.ARTIST -> R.string.music_sort_field_artist
            PersonRoleFilter.ALBUM_ARTIST -> R.string.person_kind_album_artist
            PersonRoleFilter.AUTHOR -> R.string.person_kind_author
            PersonRoleFilter.NARRATOR -> R.string.person_kind_narrator
            PersonRoleFilter.ILLUSTRATOR -> R.string.person_kind_illustrator
            PersonRoleFilter.PENCILLER -> R.string.person_kind_penciller
            PersonRoleFilter.INKER -> R.string.person_kind_inker
            PersonRoleFilter.COLORIST -> R.string.person_kind_colorist
            PersonRoleFilter.LETTERER -> R.string.person_kind_letterer
            PersonRoleFilter.COVER_ARTIST -> R.string.person_kind_cover_artist
            PersonRoleFilter.EDITOR -> R.string.person_kind_editor
            PersonRoleFilter.TRANSLATOR -> R.string.person_kind_translator
        }

fun libraryFilterCapabilities(
    type: CollectionType?,
    composition: BookLibraryComposition? = null,
): LibraryFilterCapabilities {
    val base = typeFilterCapabilities(type)
    return when (composition) {
        BookLibraryComposition.AUDIOBOOKS ->
            base.copy(ratings = false, readingStatus = false, listeningStatus = true)
        BookLibraryComposition.MIXED -> base.copy(readingStatus = false, formats = true)
        else -> base
    }
}

private fun typeFilterCapabilities(type: CollectionType?): LibraryFilterCapabilities =
    when (type) {
        CollectionType.Movies ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = true,
                tags = true,
                years = true,
                videoType = true,
                seriesStatus = false,
            )
        CollectionType.TvShows ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = true,
                tags = true,
                years = true,
                videoType = false,
                seriesStatus = true,
            )
        CollectionType.Books ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = true,
                tags = true,
                years = true,
                videoType = false,
                seriesStatus = false,
                features = false,
                languages = false,
                studios = true,
                watchlist = false,
                readingStatus = true,
            )
        CollectionType.BoxSets ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = false,
                tags = false,
                years = false,
                videoType = true,
                seriesStatus = false,
                languages = false,
            )
        CollectionType.HomeVideos,
        CollectionType.Photos ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = false,
                tags = true,
                years = true,
                videoType = false,
                seriesStatus = false,
                features = false,
                languages = false,
                watchlist = false,
                galleryFormats = true,
            )
        else ->
            LibraryFilterCapabilities(
                genres = true,
                ratings = true,
                tags = true,
                years = true,
                videoType = false,
                seriesStatus = false,
            )
    }

@Composable
fun LibraryFilterBottomSheet(
    filters: LibraryFilters,
    options: LibraryFilterOptions,
    capabilities: LibraryFilterCapabilities,
    isLoadingOptions: Boolean,
    onApply: (LibraryFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var working by remember { mutableStateOf(filters) }
    var genreQuery by remember { mutableStateOf("") }
    var tagQuery by remember { mutableStateOf("") }
    var ratingQuery by remember { mutableStateOf("") }
    var yearQuery by remember { mutableStateOf("") }
    var audioLanguageQuery by remember { mutableStateOf("") }
    var subtitleLanguageQuery by remember { mutableStateOf("") }
    var studioQuery by remember { mutableStateOf("") }
    val resumableLabel =
        stringResource(
            when {
                capabilities.readingStatus -> R.string.filter_continue_reading
                capabilities.listeningStatus -> R.string.filter_continue_listening
                else -> R.string.filter_resumable
            },
        )

    var expandedSections by remember {
        mutableStateOf(
            buildSet {
                add("status")
                if (working.formats.isNotEmpty()) add("formats")
                if (working.roles.isNotEmpty() || capabilities.roles) add("roles")
                if (working.seriesStatuses.isNotEmpty()) add("series_status")
                if (working.features.isNotEmpty()) add("features")
                if (working.genres.isNotEmpty()) add("genres")
                if (working.officialRatings.isNotEmpty()) add("ratings")
                if (working.tags.isNotEmpty()) add("tags")
                if (working.videoTypes.isNotEmpty()) add("video_type")
                if (working.years.isNotEmpty()) add("years")
                if (working.studios.isNotEmpty()) add("studios")
            },
        )
    }
    fun toggleSection(key: String) {
        expandedSections =
            if (expandedSections.contains(key)) expandedSections - key else expandedSections + key
    }

    val anyLabel = stringResource(R.string.discover_filter_any)

    FilterDialog(
        onClearAll = { working = LibraryFilters() },
        onApply = {
            onApply(working)
            onDismiss()
        },
        clearAllEnabled = !working.isEmpty,
    ) {
        if (isLoadingOptions) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (capabilities.hasStatus) {
            val statusSummary = buildList {
                if (working.played) add(stringResource(R.string.filter_played))
                if (working.unplayed) add(stringResource(R.string.filter_unplayed))
                if (working.resumable) add(resumableLabel)
                if (working.favorites) add(stringResource(R.string.filter_favorites))
                if (working.watchlist) add(stringResource(R.string.filter_watchlist))
            }
                .let { if (it.isEmpty()) anyLabel else it.joinToString(", ") }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_status),
                summary = statusSummary,
                expanded = expandedSections.contains("status"),
                onToggle = { toggleSection("status") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (capabilities.played) {
                        AfinityToggleChip(
                            label = stringResource(R.string.filter_played),
                            selected = working.played,
                            onSelectedChange = {
                                working = working.copy(played = it, unplayed = false)
                            },
                        )
                        AfinityToggleChip(
                            label = stringResource(R.string.filter_unplayed),
                            selected = working.unplayed,
                            onSelectedChange = {
                                working = working.copy(unplayed = it, played = false)
                            },
                        )
                    }
                    if (capabilities.resumable) {
                        AfinityToggleChip(
                            label = resumableLabel,
                            selected = working.resumable,
                            onSelectedChange = { working = working.copy(resumable = it) },
                        )
                    }
                    if (capabilities.favorites) {
                        AfinityToggleChip(
                            label = stringResource(R.string.filter_favorites),
                            selected = working.favorites,
                            onSelectedChange = { working = working.copy(favorites = it) },
                        )
                    }
                    if (capabilities.watchlist) {
                        AfinityToggleChip(
                            label = stringResource(R.string.filter_watchlist),
                            selected = working.watchlist,
                            onSelectedChange = { working = working.copy(watchlist = it) },
                        )
                    }
                }
            }
        }

        if (capabilities.hasFormats && options.formats.isNotEmpty()) {
            val allFormatLabels =
                if (capabilities.channelFormats) {
                    listOf(
                        LibraryFormatFilter.TV to stringResource(R.string.media_type_tv),
                        LibraryFormatFilter.RADIO to stringResource(R.string.filter_format_radio),
                    )
                } else if (capabilities.playlistFormats) {
                    listOf(
                        LibraryFormatFilter.MUSIC to stringResource(R.string.section_music),
                        LibraryFormatFilter.VIDEOS to stringResource(R.string.filter_format_videos),
                    )
                } else if (capabilities.galleryFormats) {
                    listOf(
                        LibraryFormatFilter.PHOTOS to stringResource(R.string.filter_format_photos),
                        LibraryFormatFilter.PHOTO_ALBUMS to
                            stringResource(R.string.filter_format_albums),
                        LibraryFormatFilter.VIDEOS to stringResource(R.string.filter_format_videos),
                    )
                } else {
                    listOf(
                        LibraryFormatFilter.BOOKS to stringResource(R.string.filter_format_books),
                        LibraryFormatFilter.AUDIOBOOKS to
                            stringResource(R.string.filter_format_audiobooks),
                    )
                }
            val formatLabels = allFormatLabels.filter { it.first in options.formats }
            val formatSummary =
                formatLabels
                    .filter { working.formats.contains(it.first) }
                    .joinToString(", ") { it.second }
                    .ifEmpty { anyLabel }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_format),
                summary = formatSummary,
                expanded = expandedSections.contains("formats"),
                onToggle = { toggleSection("formats") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    formatLabels.forEach { (format, label) ->
                        AfinityToggleChip(
                            label = label,
                            selected = working.formats.contains(format),
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        formats = if (selected) setOf(format) else emptySet(),
                                    )
                            },
                        )
                    }
                }
            }
        }

        if (capabilities.roles && options.roles.isNotEmpty()) {
            val roleLabels =
                PersonRoleFilter.entries
                    .filter { it in options.roles }
                    .map { it to stringResource(it.labelRes) }

            FilterAccordionSection(
                title = stringResource(R.string.label_role),
                summary =
                    roleLabels
                        .filter { it.first in working.roles }
                        .joinToString(", ") { it.second }
                        .ifEmpty { anyLabel },
                expanded = expandedSections.contains("roles"),
                onToggle = { toggleSection("roles") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    roleLabels.forEach { (role, label) ->
                        AfinityToggleChip(
                            label = label,
                            selected = role in working.roles,
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        roles =
                                            if (selected) working.roles + role
                                            else working.roles - role,
                                    )
                            },
                        )
                    }
                }
            }
        }

        if (capabilities.seriesStatus && options.seriesStatuses.isNotEmpty()) {
            val seriesStatusLabels =
                listOf(
                        SeriesStatusFilter.CONTINUING to
                            stringResource(R.string.series_status_continuing),
                        SeriesStatusFilter.ENDED to stringResource(R.string.series_status_ended),
                        SeriesStatusFilter.UNRELEASED to
                            stringResource(R.string.series_status_unreleased),
                    )
                    .filter { it.first in options.seriesStatuses }
            val seriesStatusSummary =
                seriesStatusLabels
                    .filter { working.seriesStatuses.contains(it.first) }
                    .joinToString(", ") { it.second }
                    .ifEmpty { anyLabel }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_series_status),
                summary = seriesStatusSummary,
                expanded = expandedSections.contains("series_status"),
                onToggle = { toggleSection("series_status") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    seriesStatusLabels.forEach { (status, label) ->
                        AfinityToggleChip(
                            label = label,
                            selected = working.seriesStatuses.contains(status),
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        seriesStatuses =
                                            if (selected) working.seriesStatuses + status
                                            else working.seriesStatuses - status,
                                    )
                            },
                        )
                    }
                }
            }
        }

        if (capabilities.features && options.features.isNotEmpty()) {
            val featureLabels =
                listOf(
                        LibraryFeature.SUBTITLES to stringResource(R.string.feature_subtitles),
                        LibraryFeature.TRAILER to stringResource(R.string.feature_trailer),
                        LibraryFeature.SPECIAL_FEATURE to stringResource(R.string.feature_special),
                        LibraryFeature.THEME_SONG to stringResource(R.string.feature_theme_song),
                        LibraryFeature.THEME_VIDEO to stringResource(R.string.feature_theme_video),
                    )
                    .filter { it.first in options.features }
            val featuresSummary =
                featureLabels
                    .filter { working.features.contains(it.first) }
                    .joinToString(", ") { it.second }
                    .ifEmpty { anyLabel }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_features),
                summary = featuresSummary,
                expanded = expandedSections.contains("features"),
                onToggle = { toggleSection("features") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    featureLabels.forEach { (feature, label) ->
                        AfinityToggleChip(
                            label = label,
                            selected = working.features.contains(feature),
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        features =
                                            if (selected) working.features + feature
                                            else working.features - feature,
                                    )
                            },
                        )
                    }
                }
            }
        }

        if (capabilities.genres && options.genres.isNotEmpty()) {
            val selectedGenres = working.genres.toList()
            val genreSuggestions =
                options.genres.filter {
                    !working.genres.contains(it) &&
                        (genreQuery.isBlank() || it.contains(genreQuery, ignoreCase = true))
                }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_genres),
                summary =
                    if (selectedGenres.isEmpty()) anyLabel else selectedGenres.joinToString(", "),
                expanded = expandedSections.contains("genres"),
                onToggle = { toggleSection("genres") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_genres_hint),
                    query = genreQuery,
                    onQueryChange = { genreQuery = it },
                    suggestions = genreSuggestions,
                    suggestionLabel = { it },
                    onSuggestionSelected = { genre ->
                        working = working.copy(genres = working.genres + genre)
                        genreQuery = ""
                    },
                    selected = selectedGenres,
                    selectedLabel = { it },
                    onRemoveSelected = { genre ->
                        working = working.copy(genres = working.genres - genre)
                    },
                    onClearAll = { working = working.copy(genres = emptySet()) },
                    showSuggestionsInitially = true,
                )
            }
        }

        if (capabilities.studios && options.studios.isNotEmpty()) {
            val selectedStudios = working.studios.toList()
            val studioSuggestions =
                options.studios.filter {
                    !working.studios.contains(it) &&
                        (studioQuery.isBlank() || it.contains(studioQuery, ignoreCase = true))
                }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_publishers),
                summary =
                    if (selectedStudios.isEmpty()) anyLabel else selectedStudios.joinToString(", "),
                expanded = expandedSections.contains("studios"),
                onToggle = { toggleSection("studios") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_publishers_hint),
                    query = studioQuery,
                    onQueryChange = { studioQuery = it },
                    suggestions = studioSuggestions,
                    suggestionLabel = { it },
                    onSuggestionSelected = { studio ->
                        working = working.copy(studios = working.studios + studio)
                        studioQuery = ""
                    },
                    selected = selectedStudios,
                    selectedLabel = { it },
                    onRemoveSelected = { studio ->
                        working = working.copy(studios = working.studios - studio)
                    },
                    onClearAll = { working = working.copy(studios = emptySet()) },
                    showSuggestionsInitially = true,
                )
            }
        }

        if (capabilities.ratings && options.officialRatings.isNotEmpty()) {
            val selectedRatings = working.officialRatings.toList()
            val ratingSuggestions =
                options.officialRatings.filter {
                    !working.officialRatings.contains(it) &&
                        (ratingQuery.isBlank() || it.contains(ratingQuery, ignoreCase = true))
                }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_ratings),
                summary =
                    if (selectedRatings.isEmpty()) anyLabel else selectedRatings.joinToString(", "),
                expanded = expandedSections.contains("ratings"),
                onToggle = { toggleSection("ratings") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_ratings_hint),
                    query = ratingQuery,
                    onQueryChange = { ratingQuery = it },
                    suggestions = ratingSuggestions,
                    suggestionLabel = { it },
                    onSuggestionSelected = { rating ->
                        working = working.copy(officialRatings = working.officialRatings + rating)
                        ratingQuery = ""
                    },
                    selected = selectedRatings,
                    selectedLabel = { it },
                    onRemoveSelected = { rating ->
                        working = working.copy(officialRatings = working.officialRatings - rating)
                    },
                    onClearAll = { working = working.copy(officialRatings = emptySet()) },
                    showSuggestionsInitially = true,
                )
            }
        }

        if (capabilities.tags && options.tags.isNotEmpty()) {
            val selectedTags = working.tags.toList()
            val tagSuggestions =
                options.tags.filter {
                    !working.tags.contains(it) &&
                        (tagQuery.isBlank() || it.contains(tagQuery, ignoreCase = true))
                }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_tags),
                summary = if (selectedTags.isEmpty()) anyLabel else selectedTags.joinToString(", "),
                expanded = expandedSections.contains("tags"),
                onToggle = { toggleSection("tags") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_tags_hint),
                    query = tagQuery,
                    onQueryChange = { tagQuery = it },
                    suggestions = tagSuggestions,
                    suggestionLabel = { it },
                    onSuggestionSelected = { tag ->
                        working = working.copy(tags = working.tags + tag)
                        tagQuery = ""
                    },
                    selected = selectedTags,
                    selectedLabel = { it },
                    onRemoveSelected = { tag -> working = working.copy(tags = working.tags - tag) },
                    onClearAll = { working = working.copy(tags = emptySet()) },
                    showSuggestionsInitially = true,
                )
            }
        }

        if (capabilities.languages && options.audioLanguages.isNotEmpty()) {
            LanguageFilterSection(
                sectionKey = "audioLanguages",
                title = stringResource(R.string.library_filter_audio_language),
                hint = stringResource(R.string.library_filter_language_hint),
                anyLabel = anyLabel,
                available = options.audioLanguages,
                selectedCodes = working.audioLanguages,
                query = audioLanguageQuery,
                onQueryChange = { audioLanguageQuery = it },
                expanded = expandedSections.contains("audioLanguages"),
                onToggle = { toggleSection("audioLanguages") },
                onSelectionChange = { working = working.copy(audioLanguages = it) },
                onQueryConsumed = { audioLanguageQuery = "" },
            )
        }

        if (capabilities.languages && options.subtitleLanguages.isNotEmpty()) {
            LanguageFilterSection(
                sectionKey = "subtitleLanguages",
                title = stringResource(R.string.library_filter_subtitle_language),
                hint = stringResource(R.string.library_filter_language_hint),
                anyLabel = anyLabel,
                available = options.subtitleLanguages,
                selectedCodes = working.subtitleLanguages,
                query = subtitleLanguageQuery,
                onQueryChange = { subtitleLanguageQuery = it },
                expanded = expandedSections.contains("subtitleLanguages"),
                onToggle = { toggleSection("subtitleLanguages") },
                onSelectionChange = { working = working.copy(subtitleLanguages = it) },
                onQueryConsumed = { subtitleLanguageQuery = "" },
            )
        }

        if (capabilities.videoType && options.videoTypes.isNotEmpty()) {
            val videoTypeLabels =
                listOf(
                        VideoTypeFilter.BLU_RAY to stringResource(R.string.video_type_bluray),
                        VideoTypeFilter.DVD to stringResource(R.string.video_type_dvd),
                        VideoTypeFilter.HD to stringResource(R.string.video_type_hd),
                        VideoTypeFilter.UHD_4K to stringResource(R.string.video_type_4k),
                        VideoTypeFilter.SD to stringResource(R.string.video_type_sd),
                        VideoTypeFilter.THREE_D to stringResource(R.string.video_type_3d),
                    )
                    .filter { it.first in options.videoTypes }
            val videoTypeSummary =
                videoTypeLabels
                    .filter { working.videoTypes.contains(it.first) }
                    .joinToString(", ") { it.second }
                    .ifEmpty { anyLabel }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_video_type),
                summary = videoTypeSummary,
                expanded = expandedSections.contains("video_type"),
                onToggle = { toggleSection("video_type") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    videoTypeLabels.forEach { (type, label) ->
                        AfinityToggleChip(
                            label = label,
                            selected = working.videoTypes.contains(type),
                            onSelectedChange = { selected ->
                                working =
                                    working.copy(
                                        videoTypes =
                                            if (selected) working.videoTypes + type
                                            else working.videoTypes - type,
                                    )
                            },
                        )
                    }
                }
            }
        }

        if (capabilities.years && options.years.isNotEmpty()) {
            val selectedYears = working.years.sortedDescending()
            val yearSuggestions =
                options.years.filter {
                    !working.years.contains(it) &&
                        (yearQuery.isBlank() || it.toString().contains(yearQuery))
                }

            FilterAccordionSection(
                title = stringResource(R.string.library_filter_years),
                summary =
                    if (selectedYears.isEmpty()) anyLabel else selectedYears.joinToString(", "),
                expanded = expandedSections.contains("years"),
                onToggle = { toggleSection("years") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.library_filter_years_hint),
                    query = yearQuery,
                    onQueryChange = { yearQuery = it },
                    suggestions = yearSuggestions,
                    suggestionLabel = { it.toString() },
                    onSuggestionSelected = { year ->
                        working = working.copy(years = working.years + year)
                        yearQuery = ""
                    },
                    selected = selectedYears,
                    selectedLabel = { it.toString() },
                    onRemoveSelected = { year ->
                        working = working.copy(years = working.years - year)
                    },
                    onClearAll = { working = working.copy(years = emptySet()) },
                    showSuggestionsInitially = true,
                )
            }
        }
    }
}
