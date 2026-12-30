package com.makd.afinity.ui.admin.identify

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ExternalIdProvider
import com.makd.afinity.data.models.admin.IdentifyResult
import com.makd.afinity.data.models.admin.IdentifyTarget
import com.makd.afinity.ui.admin.components.AdminArtwork
import com.makd.afinity.ui.admin.components.AdminArtworkImage
import com.makd.afinity.ui.admin.components.AdminCardShape
import com.makd.afinity.ui.admin.components.AdminMatchCard
import com.makd.afinity.ui.admin.components.AdminResultsHeader
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchButtonSize
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.AdminTargetCard
import com.makd.afinity.ui.admin.components.ProviderIdFieldGrid
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityModalBottomSheet
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinitySwitchRow
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberAfinitySheetState
import com.makd.afinity.ui.utils.rememberHideKeyboard

private fun artwork(url: String?, square: Boolean): AdminArtwork =
    AdminArtwork(
        url = url,
        isSquare = square,
        placeholderRes = if (square) R.drawable.ic_music else R.drawable.ic_movie,
    )

private fun providerIdLabel(key: String): String =
    when (key.lowercase()) {
        "imdb" -> "IMDb"
        "tmdb" -> "TMDB"
        "tvdb" -> "TVDB"
        "musicbrainzalbum" -> "MusicBrainz"
        else -> key
    }

private const val MUSICBRAINZ_ALBUM = "MusicBrainzAlbum"
private const val MUSICBRAINZ_RELEASE_GROUP = "MusicBrainzReleaseGroup"

private fun pillIds(providerIds: Map<String, String>): Map<String, String> =
    if (MUSICBRAINZ_ALBUM in providerIds) providerIds - MUSICBRAINZ_RELEASE_GROUP else providerIds

private fun matchSubtitle(result: IdentifyResult): String =
    listOfNotNull(result.albumArtist, result.year?.toString(), result.searchProviderName)
        .joinToString(" • ")

private fun fileName(path: String): String =
    path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentifyScreen(
    onNavigateUp: () -> Unit,
    onApplySuccess: () -> Unit = onNavigateUp,
    viewModel: IdentifyViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val hideKeyboard = rememberHideKeyboard()
    val searchButtonFocus = remember { FocusRequester() }
    val currentOnApplySuccess by rememberUpdatedState(onApplySuccess)

    var pendingResult by remember { mutableStateOf<IdentifyResult?>(null) }
    var idsExpanded by rememberSaveable { mutableStateOf(false) }

    val runSearch = {
        hideKeyboard()
        viewModel.search()
    }

    LaunchedEffect(uiState.applied) {
        if (uiState.applied) {
            pendingResult = null
            currentOnApplySuccess()
        }
    }

    val message = uiState.message
    val messageText = message?.let { stringResource(it.textRes) }
    LaunchedEffect(message) {
        if (message != null && messageText != null) {
            pendingResult = null
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    pendingResult?.let { result ->
        MatchSheet(
            result = result,
            square = uiState.squareArt,
            replaceAllImages = uiState.replaceAllImages,
            applying = uiState.applying,
            onToggleReplaceImages = viewModel::toggleReplaceImages,
            onConfirm = { viewModel.applyResult(result) },
            onDismiss = { if (!uiState.applying) pendingResult = null },
        )
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.admin_identify_title)) },
                navigationIcon = {
                    AfinityTopBarButton(
                        onClick = onNavigateUp,
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                },
                backgroundOpacity = backgroundOpacity,
            )
        },
        snackbarHost = { AFinitySnackbarHost(snackbarHostState) },
        preferredFocus = { searchButtonFocus },
    ) { padding ->
        val searchRow: @Composable () -> Unit = {
            SearchRow(
                uiState = uiState,
                onNameChange = viewModel::updateSearchName,
                onYearChange = viewModel::updateYear,
                onAlbumArtistChange = viewModel::updateAlbumArtist,
                onSearch = runSearch,
                searchButtonFocus = searchButtonFocus,
            )
        }
        val providerIds: @Composable () -> Unit = {
            ProviderIdsPanel(
                providers = uiState.providers,
                providerIds = uiState.providerIds,
                expanded = idsExpanded,
                onToggle = { idsExpanded = !idsExpanded },
                onIdChange = viewModel::updateProviderId,
                onSearch = runSearch,
            )
        }
        val results: LazyListScope.() -> Unit = {
            searchResults(
                uiState = uiState,
                onRetry = viewModel::search,
                onSearchWithoutYear = viewModel::searchWithoutYear,
                onPick = { result ->
                    if (!uiState.applying) {
                        hideKeyboard()
                        pendingResult = result
                    }
                },
            )
        }

        if (isLandscapeWindow()) {
            AdminSplitLayout(
                pane = {
                    uiState.target?.let { TargetCard(it, uiState.squareArt) }
                    searchRow()
                    if (uiState.providers.isNotEmpty()) providerIds()
                },
                items = results,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 16.dp + playerClearance(),
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                uiState.target?.let { target -> item { TargetCard(target, uiState.squareArt) } }
                item { searchRow() }
                if (uiState.providers.isNotEmpty()) item { providerIds() }
                results()
            }
        }
    }
}

@Composable
private fun TargetCard(target: IdentifyTarget, square: Boolean) {
    AdminTargetCard(
        artwork = artwork(target.imageUrl, square),
        title = listOfNotNull(target.name, target.year?.toString()).joinToString(" • "),
        byline = target.albumArtist.takeIf { square },
        location = target.path?.let(::fileName),
    )
}

private fun LazyListScope.searchResults(
    uiState: IdentifyUiState,
    onRetry: () -> Unit,
    onSearchWithoutYear: () -> Unit,
    onPick: (IdentifyResult) -> Unit,
) {
    if (uiState.results.isNotEmpty()) {
        item { AdminResultsHeader(count = uiState.results.size) }

        items(uiState.results) { result ->
            AdminMatchCard(
                artwork = artwork(result.imageUrl, uiState.squareArt),
                title = result.name,
                subtitle = matchSubtitle(result),
                overview = result.overview,
                onClick = { onPick(result) },
                pills = {
                    ProviderIdPills(
                        providerIds = result.providerIds,
                        pillColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                },
            )
        }
    } else if (uiState.searchFailed) {
        item {
            AdminStateMessage(
                iconRes = R.drawable.ic_cloud_off,
                title = stringResource(R.string.admin_identify_search_failed_title),
                message = stringResource(R.string.admin_identify_search_failed_message),
                actionText = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
    } else if (uiState.hasSearched && !uiState.searching) {
        item {
            val hasYear = uiState.showYear && uiState.year.isNotBlank()
            AdminStateMessage(
                iconRes = R.drawable.ic_search,
                title = stringResource(R.string.admin_identify_no_results),
                message = stringResource(R.string.admin_identify_no_results_hint),
                actionText =
                    if (hasYear) {
                        stringResource(R.string.admin_identify_search_without_year)
                    } else null,
                onAction = if (hasYear) onSearchWithoutYear else null,
            )
        }
    }
}

@Composable
private fun SearchRow(
    uiState: IdentifyUiState,
    onNameChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    onAlbumArtistChange: (String) -> Unit,
    onSearch: () -> Unit,
    searchButtonFocus: FocusRequester,
) {
    val searchActions = KeyboardActions(onSearch = { onSearch() })
    Column(verticalArrangement = Arrangement.spacedBy(AdminSearchFieldGap)) {
        SearchFieldsRow(
            uiState = uiState,
            onNameChange = onNameChange,
            onYearChange = onYearChange,
            onSearch = onSearch,
            searchButtonFocus = searchButtonFocus,
        )
        if (uiState.showAlbumArtist) {
            AfinityTextField(
                value = uiState.albumArtist,
                onValueChange = onAlbumArtistChange,
                label = stringResource(R.string.admin_identify_field_album_artist),
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(end = AdminSearchButtonSize + AdminSearchFieldGap),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = searchActions,
            )
        }
    }
}

@Composable
private fun SearchFieldsRow(
    uiState: IdentifyUiState,
    onNameChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    onSearch: () -> Unit,
    searchButtonFocus: FocusRequester,
) {
    val searchActions = KeyboardActions(onSearch = { onSearch() })
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AfinityTextField(
            value = uiState.searchName,
            onValueChange = onNameChange,
            label = stringResource(R.string.admin_identify_field_name),
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = searchActions,
        )
        if (uiState.showYear) {
            AfinityTextField(
                value = uiState.year,
                onValueChange = onYearChange,
                label = stringResource(R.string.admin_identify_field_year),
                modifier = Modifier.width(88.dp),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Search,
                    ),
                keyboardActions = searchActions,
            )
        }
        AdminSearchButton(
            searching = uiState.searching,
            enabled = (uiState.canSearch || uiState.searching) && !uiState.applying,
            onClick = onSearch,
            modifier = Modifier.focusRequester(searchButtonFocus),
        )
    }
}

@Composable
private fun ProviderIdsPanel(
    providers: List<ExternalIdProvider>,
    providerIds: Map<String, String>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onIdChange: (String, String) -> Unit,
    onSearch: () -> Unit,
) {
    val summary = remember(providers) { providers.map { it.name }.distinct().joinToString(", ") }
    val searchActions = KeyboardActions(onSearch = { onSearch() })

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AdminCardShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .heightIn(min = 48.dp)
                    .padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.admin_identify_provider_ids),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (expanded) "" else summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(
                    if (expanded) R.drawable.ic_keyboard_arrow_up
                    else R.drawable.ic_keyboard_arrow_down,
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.admin_identify_provider_ids_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                ProviderIdFieldGrid(
                    providers = providers,
                    providerIds = providerIds,
                    onIdChange = onIdChange,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = searchActions,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderIdPills(providerIds: Map<String, String>, pillColor: Color) {
    if (providerIds.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        pillIds(providerIds).entries.take(4).forEach { (key, value) ->
            Text(
                text = "${providerIdLabel(key)} $value",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.clip(RoundedCornerShape(4.dp))
                        .background(pillColor)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchSheet(
    result: IdentifyResult,
    square: Boolean,
    replaceAllImages: Boolean,
    applying: Boolean,
    onToggleReplaceImages: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val currentApplying by rememberUpdatedState(applying)
    val sheetState = rememberAfinitySheetState(confirmValueChange = { !currentApplying })

    AfinityModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AdminArtworkImage(
                    artwork = artwork(result.imageUrl, square),
                    corner = 12.dp,
                    modifier = Modifier.width(100.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = result.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = matchSubtitle(result),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProviderIdPills(
                        providerIds = result.providerIds,
                        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    if (!result.overview.isNullOrBlank()) {
                        Text(
                            text = result.overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            AfinitySwitchRow(
                checked = replaceAllImages,
                onCheckedChange = { onToggleReplaceImages() },
                modifier =
                    Modifier.clip(AdminCardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .heightIn(min = 72.dp),
                enabled = !applying,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.admin_identify_replace_images),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.admin_identify_replace_images_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = stringResource(R.string.admin_identify_confirm_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onConfirm,
                enabled = !applying,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                if (applying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(stringResource(R.string.admin_identify_applying))
                } else {
                    Text(stringResource(R.string.admin_identify_use_match))
                }
            }
        }
    }
}
