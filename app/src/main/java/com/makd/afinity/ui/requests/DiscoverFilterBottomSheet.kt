package com.makd.afinity.ui.requests

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.DiscoverFilterOptions
import com.makd.afinity.data.models.jellyseerr.Genre
import com.makd.afinity.data.models.jellyseerr.SeerrLanguage
import com.makd.afinity.data.models.jellyseerr.TmdbCompany
import com.makd.afinity.data.models.jellyseerr.TmdbKeyword
import com.makd.afinity.data.models.jellyseerr.TvStatus
import com.makd.afinity.data.models.jellyseerr.WatchProviderDetails
import com.makd.afinity.data.models.jellyseerr.WatchProviderRegion
import com.makd.afinity.ui.components.AfinityDialogTitle
import com.makd.afinity.ui.components.AfinityRangeSlider
import com.makd.afinity.ui.components.AfinityToggleChip
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.DateFieldPickerDialog
import com.makd.afinity.ui.components.RadioOptionRow
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.components.filter.FilterAccordionSection
import com.makd.afinity.ui.components.filter.FilterDialog
import com.makd.afinity.ui.components.filter.FilterSectionHeader
import com.makd.afinity.ui.components.filter.SearchableChipMultiSelect
import com.makd.afinity.ui.components.filter.noRippleClickable
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun tvStatusLabel(status: TvStatus): String =
    when (status) {
        TvStatus.RETURNING_SERIES -> stringResource(R.string.tv_status_returning_series)
        TvStatus.PLANNED -> stringResource(R.string.tv_status_planned)
        TvStatus.IN_PRODUCTION -> stringResource(R.string.tv_status_in_production)
        TvStatus.ENDED -> stringResource(R.string.tv_status_ended)
        TvStatus.CANCELLED -> stringResource(R.string.tv_status_cancelled)
        TvStatus.PILOT -> stringResource(R.string.tv_status_pilot)
    }

private enum class KeywordField {
    INCLUDE,
    EXCLUDE,
}

private data class LanguageOption(val code: String, val label: String, val englishName: String)

private fun languageLabel(code: String, englishName: String?): String {
    val display = Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault())
    return when {
        display.isNotBlank() && !display.equals(code, ignoreCase = true) -> display
        !englishName.isNullOrBlank() -> englishName
        else -> code
    }
}

private val US_MOVIE_CERTIFICATIONS = listOf("NR", "G", "PG", "PG-13", "R", "NC-17")
private val US_TV_CERTIFICATIONS = listOf("NR", "TV-Y", "TV-Y7", "TV-G", "TV-PG", "TV-14", "TV-MA")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverFilterBottomSheet(
    isTv: Boolean,
    showGenrePicker: Boolean,
    genres: List<Genre>,
    filterOptions: DiscoverFilterOptions,
    watchProviderRegions: List<WatchProviderRegion>,
    watchProviders: List<WatchProviderDetails>,
    onRegionSelected: (String) -> Unit,
    initialSelectedKeywords: List<TmdbKeyword>,
    initialSelectedExcludeKeywords: List<TmdbKeyword>,
    keywordSearchResults: List<TmdbKeyword>,
    onKeywordQueryChange: (String) -> Unit,
    studioSearchResults: List<TmdbCompany>,
    onStudioQueryChange: (String) -> Unit,
    languages: List<SeerrLanguage>,
    onApply: (DiscoverFilterOptions, List<TmdbKeyword>, List<TmdbKeyword>) -> Unit,
    onDismiss: () -> Unit,
) {
    var releaseDateGte by remember { mutableStateOf(filterOptions.releaseDateGte) }
    var releaseDateLte by remember { mutableStateOf(filterOptions.releaseDateLte) }
    var runtimeRange by remember {
        mutableStateOf(
            (filterOptions.runtimeGte?.toFloat() ?: 0f)..(filterOptions.runtimeLte?.toFloat()
                    ?: 400f),
        )
    }
    var ratingRange by remember {
        mutableStateOf(
            (filterOptions.voteAverageGte?.toFloat() ?: 0f)..(filterOptions.voteAverageLte
                    ?.toFloat() ?: 10f),
        )
    }
    var voteCountRange by remember {
        mutableStateOf(
            (filterOptions.voteCountGte?.toFloat() ?: 0f)..(filterOptions.voteCountLte?.toFloat()
                    ?: 1000f),
        )
    }
    var tvStatus by remember { mutableStateOf(filterOptions.tvStatus.toSet()) }
    var selectedCertifications by remember { mutableStateOf(filterOptions.certification.toSet()) }
    var selectedGenreIds by remember { mutableStateOf(filterOptions.genreIds.toSet()) }
    var genreQuery by remember { mutableStateOf("") }

    var watchRegion by remember { mutableStateOf(filterOptions.watchRegion) }
    var selectedProviderIds by remember { mutableStateOf(filterOptions.watchProviderIds.toSet()) }
    var selectedKeywords by remember { mutableStateOf(initialSelectedKeywords) }
    var selectedExcludeKeywords by remember { mutableStateOf(initialSelectedExcludeKeywords) }
    var keywordQuery by remember { mutableStateOf("") }
    var excludeKeywordQuery by remember { mutableStateOf("") }
    var activeKeywordField by remember { mutableStateOf<KeywordField?>(null) }
    var selectedStudio by remember {
        mutableStateOf(
            filterOptions.studioId?.let {
                TmdbCompany(it, filterOptions.studioName ?: it.toString())
            },
        )
    }
    var studioQuery by remember { mutableStateOf("") }
    var selectedLanguageCodes by remember { mutableStateOf(filterOptions.originalLanguages) }
    var languageQuery by remember { mutableStateOf("") }
    val languageOptions =
        remember(languages) {
            languages
                .map {
                    LanguageOption(
                        it.isoCode,
                        languageLabel(it.isoCode, it.englishName),
                        it.englishName,
                    )
                }
                .sortedBy { it.label.lowercase() }
        }

    var showRegionPicker by remember { mutableStateOf(false) }
    var showFromDatePicker by remember { mutableStateOf(false) }
    var showToDatePicker by remember { mutableStateOf(false) }

    var expandedSections by remember {
        mutableStateOf(
            buildSet {
                if (filterOptions.genreIds.isNotEmpty()) add("genres")
                if (filterOptions.releaseDateGte != null || filterOptions.releaseDateLte != null) {
                    add("release_date")
                }
                if (
                    filterOptions.runtimeGte != null ||
                        filterOptions.runtimeLte != null ||
                        filterOptions.voteAverageGte != null ||
                        filterOptions.voteAverageLte != null ||
                        filterOptions.voteCountGte != null ||
                        filterOptions.voteCountLte != null
                ) {
                    add("ratings")
                }
                if (filterOptions.studioId != null && !isTv) add("studio")
                if (filterOptions.originalLanguages.isNotEmpty()) add("language")
                if (filterOptions.tvStatus.isNotEmpty()) add("tv_status")
                if (filterOptions.certification.isNotEmpty()) add("certification")
                if (filterOptions.watchRegion != null) add("watch_providers")
                if (
                    filterOptions.keywordIds.isNotEmpty() ||
                        filterOptions.excludeKeywordIds.isNotEmpty()
                ) {
                    add("keywords")
                }
            },
        )
    }
    fun toggleSection(key: String) {
        expandedSections =
            if (expandedSections.contains(key)) expandedSections - key else expandedSections + key
    }

    LaunchedEffect(Unit) { watchRegion?.let { onRegionSelected(it) } }

    FilterDialog(
        onClearAll = {
            releaseDateGte = null
            releaseDateLte = null
            runtimeRange = 0f..400f
            ratingRange = 0f..10f
            voteCountRange = 0f..1000f
            tvStatus = emptySet()
            selectedCertifications = emptySet()
            selectedGenreIds = emptySet()
            watchRegion = null
            selectedProviderIds = emptySet()
            selectedKeywords = emptyList()
            selectedExcludeKeywords = emptyList()
            selectedStudio = null
            selectedLanguageCodes = emptyList()
        },
        onApply = {
            onApply(
                DiscoverFilterOptions(
                    genreIds =
                        if (showGenrePicker) selectedGenreIds.toList() else filterOptions.genreIds,
                    releaseDateGte = releaseDateGte,
                    releaseDateLte = releaseDateLte,
                    runtimeGte = runtimeRange.start.roundToInt().takeIf { it > 0 },
                    runtimeLte = runtimeRange.endInclusive.roundToInt().takeIf { it < 400 },
                    voteAverageGte = ratingRange.start.toDouble().takeIf { it > 0.0 },
                    voteAverageLte = ratingRange.endInclusive.toDouble().takeIf { it < 10.0 },
                    voteCountGte = voteCountRange.start.roundToInt().takeIf { it > 0 },
                    voteCountLte = voteCountRange.endInclusive.roundToInt().takeIf { it < 1000 },
                    tvStatus = tvStatus.toList(),
                    certification = selectedCertifications.toList(),
                    watchProviderIds = selectedProviderIds.toList(),
                    watchRegion = watchRegion,
                    keywordIds = selectedKeywords.map { it.id },
                    excludeKeywordIds = selectedExcludeKeywords.map { it.id },
                    studioId = if (isTv) null else selectedStudio?.id,
                    studioName = if (isTv) null else selectedStudio?.name,
                    originalLanguages = selectedLanguageCodes,
                ),
                selectedKeywords,
                selectedExcludeKeywords,
            )
            onDismiss()
        },
        bodyBottomPadding = 8.dp,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        val anyLabel = stringResource(R.string.discover_filter_any)

        if (showGenrePicker && genres.isNotEmpty()) {
            val selectedGenres = genres.filter { selectedGenreIds.contains(it.id) }
            val genreSuggestions = genres.filter {
                !selectedGenreIds.contains(it.id) &&
                    (genreQuery.isBlank() || it.name.contains(genreQuery, ignoreCase = true))
            }

            FilterAccordionSection(
                title = stringResource(R.string.discover_filter_genres),
                summary =
                    if (selectedGenres.isEmpty()) anyLabel
                    else selectedGenres.joinToString(", ") { it.name },
                expanded = expandedSections.contains("genres"),
                onToggle = { toggleSection("genres") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.discover_filter_genres_hint),
                    query = genreQuery,
                    onQueryChange = { genreQuery = it },
                    suggestions = genreSuggestions,
                    suggestionLabel = { it.name },
                    onSuggestionSelected = { genre ->
                        selectedGenreIds = selectedGenreIds + genre.id
                        genreQuery = ""
                    },
                    selected = selectedGenres,
                    selectedLabel = { it.name },
                    onRemoveSelected = { genre -> selectedGenreIds = selectedGenreIds - genre.id },
                    onClearAll = { selectedGenreIds = emptySet() },
                )
            }
        }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_release_date),
            summary =
                if (releaseDateGte == null && releaseDateLte == null) anyLabel
                else "${releaseDateGte ?: anyLabel} – ${releaseDateLte ?: anyLabel}",
            expanded = expandedSections.contains("release_date"),
            onToggle = { toggleSection("release_date") },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DateFieldButton(
                    label = stringResource(R.string.discover_filter_release_date_from),
                    value = releaseDateGte,
                    onClick = { showFromDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                DateFieldButton(
                    label = stringResource(R.string.discover_filter_release_date_to),
                    value = releaseDateLte,
                    onClick = { showToDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (!isTv) {
            val studio = selectedStudio
            FilterAccordionSection(
                title = stringResource(R.string.discover_filter_studio),
                summary = studio?.name ?: anyLabel,
                expanded = expandedSections.contains("studio"),
                onToggle = { toggleSection("studio") },
            ) {
                SearchableChipMultiSelect(
                    label = null,
                    placeholder = stringResource(R.string.discover_filter_studio_hint),
                    query = studioQuery,
                    onQueryChange = {
                        studioQuery = it
                        onStudioQueryChange(it)
                    },
                    suggestions = studioSearchResults.filter { it.id != studio?.id },
                    suggestionLabel = { it.name },
                    onSuggestionSelected = { company ->
                        selectedStudio = company
                        studioQuery = ""
                        onStudioQueryChange("")
                    },
                    selected = listOfNotNull(studio),
                    selectedLabel = { it.name },
                    onRemoveSelected = { selectedStudio = null },
                    onClearAll = { selectedStudio = null },
                    collapseOnSelect = true,
                )
            }
        }

        val ratingsSummary = buildList {
            if (runtimeRange != 0f..400f) {
                add(
                    "${runtimeRange.start.roundToInt()}–${runtimeRange.endInclusive.roundToInt()} min",
                )
            }
            if (ratingRange != 0f..10f) {
                add(
                    "${"%.1f".format(ratingRange.start)}–${"%.1f".format(ratingRange.endInclusive)}★",
                )
            }
            if (voteCountRange != 0f..1000f) {
                add(
                    "${voteCountRange.start.roundToInt()}–${voteCountRange.endInclusive.roundToInt()} votes",
                )
            }
        }
            .let { if (it.isEmpty()) anyLabel else it.joinToString(" · ") }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_ratings_runtime),
            summary = ratingsSummary,
            expanded = expandedSections.contains("ratings"),
            onToggle = { toggleSection("ratings") },
        ) {
            FilterSectionHeader(
                "${stringResource(R.string.discover_filter_runtime)}  ${runtimeRange.start.roundToInt()}–${runtimeRange.endInclusive.roundToInt()} min",
            )
            AfinityRangeSlider(
                value = runtimeRange,
                onValueChange = { runtimeRange = it },
                valueRange = 0f..400f,
                modifier = Modifier.fillMaxWidth().height(24.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))

            FilterSectionHeader(
                "${stringResource(R.string.discover_filter_rating)}  ${"%.1f".format(ratingRange.start)}–${"%.1f".format(ratingRange.endInclusive)}",
            )
            AfinityRangeSlider(
                value = ratingRange,
                onValueChange = { ratingRange = it },
                valueRange = 0f..10f,
                modifier = Modifier.fillMaxWidth().height(24.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))

            FilterSectionHeader(
                "${stringResource(R.string.discover_filter_vote_count)}  ${voteCountRange.start.roundToInt()}–${voteCountRange.endInclusive.roundToInt()}",
            )
            AfinityRangeSlider(
                value = voteCountRange,
                onValueChange = { voteCountRange = it },
                valueRange = 0f..1000f,
                modifier = Modifier.fillMaxWidth().height(24.dp),
            )
        }

        if (isTv) {
            val tvStatusSummary =
                if (tvStatus.isEmpty()) anyLabel
                else
                    TvStatus.entries
                        .filter { tvStatus.contains(it.value) }
                        .map { tvStatusLabel(it) }
                        .joinToString(", ")

            FilterAccordionSection(
                title = stringResource(R.string.discover_filter_tv_status),
                summary = tvStatusSummary,
                expanded = expandedSections.contains("tv_status"),
                onToggle = { toggleSection("tv_status") },
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvStatus.entries.forEach { status ->
                        AfinityToggleChip(
                            label = tvStatusLabel(status),
                            selected = tvStatus.contains(status.value),
                            onSelectedChange = { selected ->
                                tvStatus =
                                    if (selected) tvStatus + status.value
                                    else tvStatus - status.value
                            },
                        )
                    }
                }
            }
        }

        val selectedLanguages = selectedLanguageCodes.map { code ->
            languageOptions.find { it.code == code }
                ?: LanguageOption(code, languageLabel(code, null), "")
        }
        val languageSuggestions = languageOptions.filter { option ->
            option.code !in selectedLanguageCodes &&
                (languageQuery.isBlank() ||
                    option.label.contains(languageQuery, ignoreCase = true) ||
                    option.englishName.contains(languageQuery, ignoreCase = true))
        }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_original_language),
            summary =
                if (selectedLanguages.isEmpty()) anyLabel
                else selectedLanguages.joinToString(", ") { it.label },
            expanded = expandedSections.contains("language"),
            onToggle = { toggleSection("language") },
        ) {
            SearchableChipMultiSelect(
                label = null,
                placeholder = stringResource(R.string.discover_filter_language_hint),
                query = languageQuery,
                onQueryChange = { languageQuery = it },
                suggestions = languageSuggestions,
                suggestionLabel = { it.label },
                onSuggestionSelected = { option ->
                    selectedLanguageCodes = selectedLanguageCodes + option.code
                    languageQuery = ""
                },
                selected = selectedLanguages,
                selectedLabel = { it.label },
                onRemoveSelected = { option ->
                    selectedLanguageCodes = selectedLanguageCodes - option.code
                },
                onClearAll = { selectedLanguageCodes = emptyList() },
            )
        }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_certification),
            summary =
                if (selectedCertifications.isEmpty()) anyLabel
                else selectedCertifications.joinToString(", "),
            expanded = expandedSections.contains("certification"),
            onToggle = { toggleSection("certification") },
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val certificationOptions =
                    if (isTv) US_TV_CERTIFICATIONS else US_MOVIE_CERTIFICATIONS
                certificationOptions.forEach { cert ->
                    AfinityToggleChip(
                        label = cert,
                        selected = selectedCertifications.contains(cert),
                        onSelectedChange = { selected ->
                            selectedCertifications =
                                if (selected) selectedCertifications + cert
                                else selectedCertifications - cert
                        },
                    )
                }
            }
        }

        val currentWatchRegion = watchRegion
        val watchProvidersSummary =
            if (currentWatchRegion == null) anyLabel
            else {
                val regionName =
                    watchProviderRegions.find { it.isoCode == currentWatchRegion }?.englishName
                        ?: currentWatchRegion
                if (selectedProviderIds.isEmpty()) regionName
                else "$regionName · ${selectedProviderIds.size} selected"
            }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_watch_providers),
            summary = watchProvidersSummary,
            expanded = expandedSections.contains("watch_providers"),
            onToggle = { toggleSection("watch_providers") },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().noRippleClickable { showRegionPicker = true },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.discover_filter_watch_region),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                )
                Text(
                    text =
                        watchProviderRegions.find { it.isoCode == watchRegion }?.englishName
                            ?: anyLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            if (watchProviders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val targetTileSize = 44.dp
                    val gap = 12.dp
                    val providerColumns =
                        (((maxWidth + gap) / (targetTileSize + gap)).toInt()).coerceAtLeast(1)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        watchProviders.chunked(providerColumns).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                rowItems.forEach { provider ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        WatchProviderTile(
                                            provider = provider,
                                            selected = selectedProviderIds.contains(provider.id),
                                            onClick = {
                                                selectedProviderIds =
                                                    if (selectedProviderIds.contains(provider.id))
                                                        selectedProviderIds - provider.id
                                                    else selectedProviderIds + provider.id
                                            },
                                        )
                                    }
                                }

                                repeat(providerColumns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        val keywordsSummary = buildList {
            if (selectedKeywords.isNotEmpty()) {
                add(
                    pluralStringResource(
                        R.plurals.discover_filter_keywords_included_fmt,
                        selectedKeywords.size,
                        selectedKeywords.size,
                    ),
                )
            }
            if (selectedExcludeKeywords.isNotEmpty()) {
                add(
                    pluralStringResource(
                        R.plurals.discover_filter_keywords_excluded_fmt,
                        selectedExcludeKeywords.size,
                        selectedExcludeKeywords.size,
                    ),
                )
            }
        }
            .let { if (it.isEmpty()) anyLabel else it.joinToString(" · ") }

        FilterAccordionSection(
            title = stringResource(R.string.discover_filter_keywords),
            summary = keywordsSummary,
            expanded = expandedSections.contains("keywords"),
            onToggle = { toggleSection("keywords") },
        ) {
            SearchableChipMultiSelect(
                label = stringResource(R.string.discover_filter_keyword_include),
                placeholder = stringResource(R.string.discover_filter_keyword_search_hint),
                query = keywordQuery,
                onQueryChange = {
                    keywordQuery = it
                    activeKeywordField = KeywordField.INCLUDE
                    onKeywordQueryChange(it)
                },
                suggestions =
                    if (activeKeywordField == KeywordField.INCLUDE) keywordSearchResults
                    else emptyList(),
                suggestionLabel = { it.name },
                onSuggestionSelected = { keyword ->
                    selectedKeywords = selectedKeywords + keyword
                    keywordQuery = ""
                    onKeywordQueryChange("")
                },
                selected = selectedKeywords,
                selectedLabel = { it.name },
                onRemoveSelected = { keyword -> selectedKeywords = selectedKeywords - keyword },
                onClearAll = { selectedKeywords = emptyList() },
            )

            Spacer(modifier = Modifier.height(16.dp))

            SearchableChipMultiSelect(
                label = stringResource(R.string.discover_filter_keyword_exclude),
                placeholder = stringResource(R.string.discover_filter_keyword_search_hint),
                query = excludeKeywordQuery,
                onQueryChange = {
                    excludeKeywordQuery = it
                    activeKeywordField = KeywordField.EXCLUDE
                    onKeywordQueryChange(it)
                },
                suggestions =
                    if (activeKeywordField == KeywordField.EXCLUDE) keywordSearchResults
                    else emptyList(),
                suggestionLabel = { it.name },
                onSuggestionSelected = { keyword ->
                    selectedExcludeKeywords = selectedExcludeKeywords + keyword
                    excludeKeywordQuery = ""
                    onKeywordQueryChange("")
                },
                selected = selectedExcludeKeywords,
                selectedLabel = { it.name },
                onRemoveSelected = { keyword ->
                    selectedExcludeKeywords = selectedExcludeKeywords - keyword
                },
                onClearAll = { selectedExcludeKeywords = emptyList() },
            )
        }
    }

    if (showRegionPicker) {
        RegionPickerDialog(
            regions = watchProviderRegions,
            selected = watchRegion,
            onSelect = {
                watchRegion = it
                selectedProviderIds = emptySet()
                showRegionPicker = false
                if (it != null) onRegionSelected(it)
            },
            onDismiss = { showRegionPicker = false },
        )
    }

    if (showFromDatePicker) {
        DateFieldPickerDialog(
            initialDate = releaseDateGte,
            onConfirm = {
                releaseDateGte = it
                showFromDatePicker = false
            },
            onDismiss = { showFromDatePicker = false },
        )
    }

    if (showToDatePicker) {
        DateFieldPickerDialog(
            initialDate = releaseDateLte,
            onConfirm = {
                releaseDateLte = it
                showToDatePicker = false
            },
            onDismiss = { showToDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchProviderTile(
    provider: WatchProviderDetails,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider =
            TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(provider.name) } },
        state = rememberTooltipState(),
    ) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                        } else Modifier,
                    )
                    .noRippleClickable(focusShape = shape, onClick = onClick),
        ) {
            provider.logoUrl()?.let { url ->
                AsyncImage(
                    imageUrl = url,
                    contentDescription = null,
                    targetWidth = 52.dp,
                    targetHeight = 52.dp,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(shape),
                )
            }

            if (selected) {
                Box(
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DateFieldButton(
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .noRippleClickable(focusShape = MaterialTheme.shapes.medium, onClick = onClick)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.shapes.medium,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value ?: stringResource(R.string.discover_filter_any),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun RegionPickerDialog(
    regions: List<WatchProviderRegion>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        title = {
            AfinityDialogTitle(text = stringResource(R.string.discover_filter_select_region))
        },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                item {
                    RadioOptionRow(
                        label = stringResource(R.string.discover_filter_any),
                        selected = selected == null,
                        onClick = { onSelect(null) },
                    )
                }
                items(regions, key = { it.isoCode }) { region ->
                    RadioOptionRow(
                        label = region.englishName,
                        selected = selected == region.isoCode,
                        onClick = { onSelect(region.isoCode) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
