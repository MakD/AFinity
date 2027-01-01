package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsItemDetails
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.ui.admin.components.AdminChipInput
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichTextField

@Composable
fun AbsEditMetadataScreen(onClose: () -> Unit, viewModel: AbsEditMetadataViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val canLeave = !state.isDirty || state.saved
    val requestClose: () -> Unit = { if (canLeave) onClose() else showDiscardDialog = true }

    BackHandler(enabled = !canLeave) { showDiscardDialog = true }

    LaunchedEffect(state.saved) { if (state.saved) currentOnClose() }

    val message = state.message
    val failedText = stringResource(R.string.admin_metadata_save_failed)
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message.serverText ?: failedText)
            viewModel.consumeMessage()
        }
    }

    if (showDiscardDialog) {
        AdminDiscardDialog(
            message = stringResource(R.string.admin_metadata_discard_message),
            onDiscard = {
                showDiscardDialog = false
                onClose()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.admin_edit_metadata_title),
        onBackClick = null,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = requestClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (state.isDirty && !state.saved) {
                AdminSaveButton(saving = state.saving, onSave = viewModel::save)
            }
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.edited,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { details ->
            if (isLandscapeWindow()) {
                AdminSplitForm(
                    start = {
                        if (details.isPodcast) {
                            PodcastNameFields(details, viewModel)
                            PodcastReleaseFields(details, viewModel)
                        } else {
                            BookNameFields(details, state, viewModel)
                            BookPublishingFields(details, viewModel)
                        }
                    },
                    end = {
                        DescriptionField(state, viewModel)
                        GenresAndTags(details, state, viewModel)
                        if (!details.isPodcast) BookIdFields(details, viewModel)
                        SwitchesGroup(details, viewModel)
                    },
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
                                top = 16.dp,
                                bottom = adminContentBottomPadding(hasFloatingButton = true),
                            ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (details.isPodcast) {
                        PodcastNameFields(details, viewModel)
                        DescriptionField(state, viewModel)
                        GenresAndTags(details, state, viewModel)
                        PodcastReleaseFields(details, viewModel)
                    } else {
                        BookNameFields(details, state, viewModel)
                        DescriptionField(state, viewModel)
                        BookPublishingFields(details, viewModel)
                        GenresAndTags(details, state, viewModel)
                        BookIdFields(details, viewModel)
                    }
                    SwitchesGroup(details, viewModel)
                }
            }
        }
    }
}

@Composable
private fun BookNameFields(
    details: AbsItemDetails,
    state: AbsEditMetadataUiState,
    viewModel: AbsEditMetadataViewModel,
) {
    DetailField(R.string.admin_field_title, details.title) {
        viewModel.edit { copy(title = it) }
    }
    DetailField(R.string.abs_edit_subtitle, details.subtitle) {
        viewModel.edit { copy(subtitle = it) }
    }
    NamesSection(AbsDetailField.AUTHORS, details, state, viewModel)
    NamesSection(AbsDetailField.NARRATORS, details, state, viewModel)
    SeriesSection(details, state, viewModel)
}

@Composable
private fun BookPublishingFields(details: AbsItemDetails, viewModel: AbsEditMetadataViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailField(
            labelRes = R.string.admin_field_year,
            value = details.publishedYear,
            modifier = Modifier.weight(1f),
            keyboardType = KeyboardType.Number,
        ) {
            viewModel.edit { copy(publishedYear = it) }
        }
        DetailField(
            labelRes = R.string.media_info_label_language,
            value = details.language,
            modifier = Modifier.weight(1f),
        ) {
            viewModel.edit { copy(language = it) }
        }
    }
    DetailField(R.string.abs_publisher, details.publisher) {
        viewModel.edit { copy(publisher = it) }
    }
}

@Composable
private fun GenresAndTags(
    details: AbsItemDetails,
    state: AbsEditMetadataUiState,
    viewModel: AbsEditMetadataViewModel,
) {
    NamesSection(AbsDetailField.GENRES, details, state, viewModel)
    NamesSection(AbsDetailField.TAGS, details, state, viewModel)
}

@Composable
private fun BookIdFields(details: AbsItemDetails, viewModel: AbsEditMetadataViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailField(
            labelRes = R.string.abs_edit_asin,
            value = details.asin,
            modifier = Modifier.weight(1f),
        ) {
            viewModel.edit { copy(asin = it) }
        }
        DetailField(
            labelRes = R.string.abs_edit_isbn,
            value = details.isbn,
            modifier = Modifier.weight(1f),
        ) {
            viewModel.edit { copy(isbn = it) }
        }
    }
}

@Composable
private fun SwitchesGroup(details: AbsItemDetails, viewModel: AbsEditMetadataViewModel) {
    SettingsGroup(
        modifier = Modifier.padding(top = 8.dp),
        startPadding = 0.dp,
        endPadding = 0.dp,
    ) {
        SettingsSwitchItem(
            title = stringResource(R.string.abs_filter_explicit),
            checked = details.isExplicit,
            onCheckedChange = { viewModel.edit { copy(isExplicit = it) } },
        )
        if (!details.isPodcast) {
            SettingsDivider(startPadding = 16.dp)
            SettingsSwitchItem(
                title = stringResource(R.string.abs_filter_abridged),
                checked = details.isAbridged,
                onCheckedChange = { viewModel.edit { copy(isAbridged = it) } },
            )
        }
    }
}

@Composable
private fun PodcastNameFields(details: AbsItemDetails, viewModel: AbsEditMetadataViewModel) {
    DetailField(R.string.admin_field_title, details.title) {
        viewModel.edit { copy(title = it) }
    }
    DetailField(R.string.abs_author_label, details.podcastAuthor) {
        viewModel.edit { copy(podcastAuthor = it) }
    }
    DetailField(
        labelRes = R.string.abs_edit_feed,
        value = details.feedUrl,
        keyboardType = KeyboardType.Uri,
    ) {
        viewModel.edit { copy(feedUrl = it) }
    }
}

@Composable
private fun PodcastReleaseFields(details: AbsItemDetails, viewModel: AbsEditMetadataViewModel) {
    DetailField(R.string.admin_field_release_date, details.releaseDate) {
        viewModel.edit { copy(releaseDate = it) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailField(
            labelRes = R.string.media_info_label_language,
            value = details.language,
            modifier = Modifier.weight(1f),
        ) {
            viewModel.edit { copy(language = it) }
        }
        DetailField(
            labelRes = R.string.abs_edit_itunes_id,
            value = details.itunesId,
            modifier = Modifier.weight(1f),
        ) {
            viewModel.edit { copy(itunesId = it) }
        }
    }
    val episodic = stringResource(R.string.abs_edit_type_episodic)
    val serial = stringResource(R.string.abs_edit_type_serial)
    AdminDropdownField(
        label = stringResource(R.string.abs_edit_type),
        valueLabel = if (details.isSerial) serial else episodic,
        entries = listOf(episodic to false, serial to true),
        isSelected = { it == details.isSerial },
        onSelect = { viewModel.edit { copy(isSerial = it) } },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DetailField(
    @StringRes labelRes: Int,
    value: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Unspecified,
    onChange: (String) -> Unit,
) {
    AfinityTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = stringResource(labelRes),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun DescriptionField(state: AbsEditMetadataUiState, viewModel: AbsEditMetadataViewModel) {
    RichTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        label = stringResource(R.string.abs_edit_description),
        resetKey = state.loadCount,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NamesSection(
    field: AbsDetailField,
    details: AbsItemDetails,
    state: AbsEditMetadataUiState,
    viewModel: AbsEditMetadataViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AdminFieldHeader(stringResource(field.titleRes))
        AdminChipInput(
            chips = details.names(field).orEmpty(),
            pendingText = state.pendingNames[field].orEmpty(),
            onPendingChange = { viewModel.setPendingName(field, it) },
            onAdd = { viewModel.addPendingName(field) },
            onRemove = { viewModel.removeName(field, it) },
            suggestions = remember(state.known, field) { state.known.knownNames(field) },
            onPickSuggestion = { viewModel.addName(field, it) },
        )
    }
}

@Composable
private fun SeriesSection(
    details: AbsItemDetails,
    state: AbsEditMetadataUiState,
    viewModel: AbsEditMetadataViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AdminFieldHeader(stringResource(AbsDetailField.SERIES.titleRes))
        AbsSeriesInput(
            series = details.series,
            knownSeries = remember(state.known) { state.known.seriesNames },
            onChange = viewModel::setSeries,
        )
    }
}
