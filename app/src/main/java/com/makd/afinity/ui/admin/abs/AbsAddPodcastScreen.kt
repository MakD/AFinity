package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsPodcastResult
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.models.audiobookshelf.itemIdOf
import com.makd.afinity.data.models.audiobookshelf.path
import com.makd.afinity.ui.admin.components.AdminChipInput
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminMatchCard
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminResultsHeader
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.utils.rememberHideKeyboard

private const val DESCRIPTION_MIN_LINES = 2
private const val DESCRIPTION_MAX_LINES = 8

@Composable
fun AbsAddPodcastScreen(
    onBackClick: () -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onAdded: (itemId: String) -> Unit,
    viewModel: AbsAddPodcastViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnAdded by rememberUpdatedState(onAdded)
    val resultsState = rememberLazyListState()
    val form = state.form
    val error = state.error
    val errorText = error?.text()

    LaunchedEffect(state.addedItemId) { state.addedItemId?.let(currentOnAdded) }

    LaunchedEffect(error) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            viewModel.consumeError()
        }
    }

    BackHandler(enabled = form != null) { viewModel.closeForm() }

    if (form == null) {
        SearchPage(
            state = state,
            viewModel = viewModel,
            listState = resultsState,
            snackbarHostState = snackbarHostState,
            onBackClick = onBackClick,
            onOpenItem = onOpenItem,
        )
    } else {
        FormPage(
            state = state,
            form = form,
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
        )
    }
}

@Composable
internal fun AbsFolderField(
    folders: List<Folder>,
    selected: Folder?,
    onSelect: (Folder) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    AdminDropdownField(
        label = stringResource(R.string.abs_backup_folder),
        valueLabel = selected?.fullPath.orEmpty(),
        entries = folders.map { it.fullPath to it },
        isSelected = { it.id == selected?.id },
        onSelect = onSelect,
        modifier = modifier.fillMaxWidth(),
        supportingText = supportingText,
    )
}

@Composable
private fun SearchPage(
    state: AbsAddPodcastUiState,
    viewModel: AbsAddPodcastViewModel,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onOpenItem: (itemId: String) -> Unit,
) {
    val hideKeyboard = rememberHideKeyboard()
    val runSearch = {
        hideKeyboard()
        viewModel.search()
    }
    val onChoose: (AbsPodcastResult) -> Unit = { result ->
        hideKeyboard()
        val existingId = viewModel.existingItemId(result)
        if (existingId == null) viewModel.choose(result) else onOpenItem(existingId)
    }

    AdminScaffold(
        title = stringResource(R.string.abs_add_podcast_title),
        onBackClick = onBackClick,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.library,
            failed = state.loadFailed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) {
            if (isLandscapeWindow()) {
                AdminSplitLayout(
                    pane = { SearchFields(state, viewModel, runSearch) },
                    listState = listState,
                ) {
                    podcastResults(state, viewModel::search, onChoose)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(contentPadding),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = adminContentBottomPadding(hasFloatingButton = false),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { SearchFields(state, viewModel, runSearch) }
                    podcastResults(state, viewModel::search, onChoose)
                }
            }
        }
    }
}

@Composable
private fun SearchFields(
    state: AbsAddPodcastUiState,
    viewModel: AbsAddPodcastViewModel,
    onSearch: () -> Unit,
) {
    val isBusy = state.isSearching || state.readingFeed != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AfinityTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                label = stringResource(R.string.abs_add_podcast_query),
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            )
            AdminSearchButton(
                searching = isBusy,
                enabled = state.query.isNotBlank() || isBusy,
                onClick = onSearch,
            )
        }
        Text(
            text =
                when {
                    state.readingFeed != null -> stringResource(R.string.abs_add_podcast_reading)
                    else ->
                        stringResource(
                            R.string.abs_add_podcast_region_fmt,
                            absRegionName(state.region),
                        )
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

private fun LazyListScope.podcastResults(
    state: AbsAddPodcastUiState,
    onRetry: () -> Unit,
    onChoose: (AbsPodcastResult) -> Unit,
) {
    if (state.results.isNotEmpty()) {
        item { AdminResultsHeader(count = state.results.size) }
        items(state.results) { result ->
            PodcastResultCard(
                result = result,
                isInLibrary = state.titles.itemIdOf(result) != null,
                onClick = { onChoose(result) },
            )
        }
    } else if (state.searchFailed) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_cloud_off,
                title = stringResource(R.string.admin_identify_search_failed_title),
                message = stringResource(R.string.admin_identify_search_failed_message),
                actionText = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
    } else if (state.hasSearched && !state.isSearching) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_search,
                title = stringResource(R.string.admin_identify_no_results),
                message = stringResource(R.string.abs_match_no_podcasts_hint),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PodcastResultCard(
    result: AbsPodcastResult,
    isInLibrary: Boolean,
    onClick: () -> Unit,
) {
    AdminMatchCard(
        artwork = matchArtwork(result.coverUrl.ifEmpty { null }, isPodcast = true),
        title = result.title,
        subtitle =
            listOf(result.author, result.genres.joinToString(", "))
                .filter { it.isNotBlank() }
                .joinToString("\n"),
        onClick = onClick,
        pills = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isInLibrary) {
                    AdminPill(
                        text = stringResource(R.string.abs_add_podcast_in_library),
                        emphasised = true,
                    )
                }
                result.episodeCount?.let { count ->
                    AdminPill(
                        text = pluralStringResource(R.plurals.meta_episode_count, count, count),
                    )
                }
                if (result.isExplicit) {
                    AdminPill(text = stringResource(R.string.abs_filter_explicit))
                }
            }
        },
    )
}

@Composable
private fun FormPage(
    state: AbsAddPodcastUiState,
    form: AbsPodcastForm,
    viewModel: AbsAddPodcastViewModel,
    snackbarHostState: SnackbarHostState,
) {
    AdminScaffold(
        title = stringResource(R.string.abs_add_podcast_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = viewModel::closeForm,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            AdminSaveButton(
                saving = state.isAdding,
                onSave = viewModel::add,
                enabled = state.canAdd,
                label = stringResource(R.string.abs_add_podcast_title),
                savingLabel = stringResource(R.string.abs_add_podcast_adding),
            )
        },
    ) { contentPadding ->
        if (isLandscapeWindow()) {
            AdminSplitForm(
                start = { PodcastFields(form, state.knownGenres, viewModel) },
                end = { PodcastTargetFields(state, form, viewModel) },
            )
        } else {
            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .padding(contentPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = adminContentBottomPadding(hasFloatingButton = true),
                        ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PodcastFields(form, state.knownGenres, viewModel)
                PodcastTargetFields(state, form, viewModel)
            }
        }
    }
}

@Composable
private fun PodcastFields(
    form: AbsPodcastForm,
    knownGenres: List<String>,
    viewModel: AbsAddPodcastViewModel,
) {
    val podcast = form.podcast
    AdminTargetCard(
        artwork = matchArtwork(podcast.imageUrl.ifEmpty { null }, isPodcast = true),
        title = podcast.title.ifBlank { stringResource(R.string.unknown_title) },
        byline = null,
        location =
            stringResource(
                R.string.abs_add_podcast_in_feed_fmt,
                pluralStringResource(
                    R.plurals.meta_episode_count,
                    form.episodeCount,
                    form.episodeCount,
                ),
            ),
        label = stringResource(R.string.abs_add_podcast_new),
    )
    AfinityTextField(
        value = podcast.title,
        onValueChange = { viewModel.edit { copy(title = it) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.admin_field_title),
    )
    AfinityTextField(
        value = podcast.author,
        onValueChange = { viewModel.edit { copy(author = it) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_author_label),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val episodic = stringResource(R.string.abs_edit_type_episodic)
        val serial = stringResource(R.string.abs_edit_type_serial)
        AdminDropdownField(
            label = stringResource(R.string.abs_edit_type),
            valueLabel = if (podcast.isSerial) serial else episodic,
            entries = listOf(episodic to false, serial to true),
            isSelected = { it == podcast.isSerial },
            onSelect = { viewModel.edit { copy(isSerial = it) } },
            modifier = Modifier.weight(1f),
        )
        AfinityTextField(
            value = podcast.language,
            onValueChange = { viewModel.edit { copy(language = it) } },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.media_info_label_language),
        )
    }
    AfinityTextField(
        value = podcast.description,
        onValueChange = { viewModel.edit { copy(description = it) } },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.abs_edit_description),
        singleLine = false,
        minLines = DESCRIPTION_MIN_LINES,
        maxLines = DESCRIPTION_MAX_LINES,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AdminFieldHeader(stringResource(R.string.admin_section_genres))
        AdminChipInput(
            chips = podcast.genres,
            pendingText = form.pendingGenre,
            onPendingChange = viewModel::setPendingGenre,
            onAdd = viewModel::addPendingGenre,
            onRemove = viewModel::removeGenre,
            suggestions = knownGenres,
            onPickSuggestion = viewModel::addGenre,
        )
    }
}

@Composable
private fun PodcastTargetFields(
    state: AbsAddPodcastUiState,
    form: AbsPodcastForm,
    viewModel: AbsAddPodcastViewModel,
) {
    AbsFolderField(
        folders = state.folders,
        selected = state.folder,
        onSelect = viewModel::setFolder,
        supportingText =
            state.folder
                ?.takeIf { state.canAdd }
                ?.let { stringResource(R.string.abs_goes_in_fmt, form.podcast.path(it)) },
    )
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_podcast_automatic),
            subtitle = stringResource(R.string.abs_add_podcast_automatic_summary),
            checked = form.podcast.downloadsEpisodes,
            onCheckedChange = { viewModel.edit { copy(downloadsEpisodes = it) } },
        )
        SettingsDivider(startPadding = 16.dp)
        SettingsSwitchItem(
            title = stringResource(R.string.abs_filter_explicit),
            checked = form.podcast.isExplicit,
            onCheckedChange = { viewModel.edit { copy(isExplicit = it) } },
        )
    }
}
