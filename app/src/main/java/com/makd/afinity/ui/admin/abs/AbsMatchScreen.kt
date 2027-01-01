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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_ITUNES
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsMatchResult
import com.makd.afinity.data.models.audiobookshelf.coverUrl
import com.makd.afinity.data.models.audiobookshelf.isAudibleProvider
import com.makd.afinity.ui.admin.components.AdminArtwork
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminMatchCard
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminResultsHeader
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchButtonSize
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.formatRuntimeMinutes
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.utils.rememberHideKeyboard
import kotlin.math.roundToInt

private const val COVER_WIDTH_PX = 400
private const val HIGH_CONFIDENCE = 0.95
private const val SECONDS_PER_MINUTE = 60

@Composable
fun AbsMatchScreen(onClose: () -> Unit, viewModel: AbsMatchViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val resultsState = rememberLazyListState()
    val choice = state.choice

    LaunchedEffect(state.saved) { if (state.saved) currentOnClose() }

    BackHandler(enabled = choice != null) { viewModel.closeChoice() }

    if (choice == null) {
        SearchPage(
            state = state,
            viewModel = viewModel,
            listState = resultsState,
            onClose = onClose,
        )
    } else {
        AbsMatchChoicePage(state = state, choice = choice, viewModel = viewModel)
    }
}

internal fun matchArtwork(url: String?, isPodcast: Boolean): AdminArtwork =
    AdminArtwork(
        url = url,
        isSquare = true,
        placeholderRes = if (isPodcast) R.drawable.ic_apple_podcast else R.drawable.ic_book_audio,
    )

internal fun AbsEditableItem.matchArtwork(imageBase: String): AdminArtwork =
    matchArtwork(coverUrl(imageBase, COVER_WIDTH_PX), details.isPodcast)

@Composable
private fun SearchPage(
    state: AbsMatchUiState,
    viewModel: AbsMatchViewModel,
    listState: LazyListState,
    onClose: () -> Unit,
) {
    val hideKeyboard = rememberHideKeyboard()
    val runSearch = {
        hideKeyboard()
        viewModel.search()
    }

    AdminScaffold(
        title = stringResource(R.string.abs_match_action),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.item,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { item ->
            val onChoose: (AbsMatchResult) -> Unit = { result ->
                hideKeyboard()
                viewModel.choose(result)
            }
            if (isLandscapeWindow()) {
                AdminSplitLayout(
                    pane = {
                        TargetCard(item = item, imageBase = viewModel.imageBase)
                        SearchFields(state = state, viewModel = viewModel, onSearch = runSearch)
                    },
                    listState = listState,
                ) {
                    searchResults(state, item.durationSeconds, viewModel::search, onChoose)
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
                    item { TargetCard(item = item, imageBase = viewModel.imageBase) }
                    item {
                        SearchFields(state = state, viewModel = viewModel, onSearch = runSearch)
                    }
                    searchResults(state, item.durationSeconds, viewModel::search, onChoose)
                }
            }
        }
    }
}

private fun LazyListScope.searchResults(
    state: AbsMatchUiState,
    durationSeconds: Double,
    onRetry: () -> Unit,
    onChoose: (AbsMatchResult) -> Unit,
) {
    if (state.results.isNotEmpty()) {
        item { AdminResultsHeader(count = state.results.size) }
        items(state.results) { result ->
            ResultCard(
                result = result,
                durationSeconds = durationSeconds,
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
    } else if (state.hasSearched && !state.searching) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_search,
                title = stringResource(R.string.admin_identify_no_results),
                message =
                    stringResource(
                        if (state.isPodcast) R.string.abs_match_no_podcasts_hint
                        else R.string.abs_match_no_books_hint,
                    ),
            )
        }
    }
}

@Composable
private fun TargetCard(item: AbsEditableItem, imageBase: String) {
    val minutes = item.durationMinutes
    AdminTargetCard(
        artwork = item.matchArtwork(imageBase),
        title =
            listOf(item.details.title, item.details.publishedYear)
                .filter { it.isNotBlank() }
                .joinToString(" • "),
        byline = null,
        location =
            listOfNotNull(
                    item.path.ifBlank { null },
                    if (minutes > 0) formatRuntimeMinutes(minutes) else null,
                )
                .joinToString(" • "),
    )
}

@Composable
private fun SearchFields(
    state: AbsMatchUiState,
    viewModel: AbsMatchViewModel,
    onSearch: () -> Unit,
) {
    val keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    val keyboardActions = KeyboardActions(onSearch = { onSearch() })
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.isPodcast) {
            AdminDropdownField(
                label = stringResource(R.string.admin_image_fact_provider),
                valueLabel =
                    state.providers.firstOrNull { it.value == state.provider }?.text
                        ?: state.provider,
                entries = state.providers.map { it.text to it.value },
                isSelected = { it == state.provider },
                onSelect = viewModel::setProvider,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AfinityTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                label =
                    stringResource(
                        when {
                            state.isPodcast -> R.string.admin_field_title
                            state.provider.isAudibleProvider -> R.string.abs_match_title_or_asin
                            state.provider == ABS_PROVIDER_ITUNES -> R.string.abs_match_search_term
                            else -> R.string.admin_field_title
                        },
                    ),
                modifier = Modifier.weight(1f),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )
            AdminSearchButton(
                searching = state.searching,
                enabled = state.canSearch || state.searching,
                onClick = onSearch,
            )
        }
        if (state.showAuthor) {
            AfinityTextField(
                value = state.author,
                onValueChange = viewModel::setAuthor,
                label = stringResource(R.string.abs_author_label),
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(end = AdminSearchButtonSize + AdminSearchFieldGap),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultCard(result: AbsMatchResult, durationSeconds: Double, onClick: () -> Unit) {
    val details = result.details
    val byline =
        if (details.isPodcast) {
            listOf(details.podcastAuthor, details.genres.joinToString(", "))
        } else {
            listOf(
                details.authors.joinToString(", "),
                details.narrators
                    .joinToString(", ")
                    .ifEmpty { null }
                    ?.let { stringResource(R.string.abs_narrated_by_fmt, it) }
                    .orEmpty(),
                details.publishedYear,
            )
        }
    AdminMatchCard(
        artwork = matchArtwork(result.covers.firstOrNull(), details.isPodcast),
        title = details.title,
        subtitle = byline.filter { it.isNotBlank() }.joinToString(" • "),
        onClick = onClick,
        pills = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                result.confidence?.let { confidence ->
                    AdminPill(
                        text =
                            stringResource(
                                R.string.abs_match_confidence_fmt,
                                (confidence * 100).roundToInt(),
                            ),
                        emphasised = confidence > HIGH_CONFIDENCE,
                    )
                }
                result.durationMinutes?.let { minutes ->
                    AdminPill(text = matchLengthText(minutes, durationSeconds))
                }
                result.episodeCount?.let { count ->
                    AdminPill(
                        text = pluralStringResource(R.plurals.meta_episode_count, count, count),
                    )
                }
                if (details.isExplicit) {
                    AdminPill(text = stringResource(R.string.abs_filter_explicit))
                }
                if (details.isAbridged) {
                    AdminPill(text = stringResource(R.string.abs_filter_abridged))
                }
            }
        },
    )
}

private val AbsEditableItem.durationMinutes: Int
    get() = (durationSeconds / SECONDS_PER_MINUTE).toInt()

@Composable
internal fun matchLengthText(minutes: Int, itemSeconds: Double): String {
    val length = formatRuntimeMinutes(minutes)
    if (itemSeconds <= 0) return length
    val difference = minutes - (itemSeconds / SECONDS_PER_MINUTE).toInt()
    return when {
        difference == 0 -> stringResource(R.string.abs_match_same_length_fmt, length)
        difference > 0 ->
            stringResource(
                R.string.abs_match_longer_fmt,
                length,
                formatRuntimeMinutes(difference),
            )

        else ->
            stringResource(
                R.string.abs_match_shorter_fmt,
                length,
                formatRuntimeMinutes(-difference),
            )
    }
}
