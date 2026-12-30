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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDetails
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeType
import com.makd.afinity.ui.admin.components.AdminDateTimeFields
import com.makd.afinity.ui.admin.components.AdminDiscardDialog
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichTextField

@Composable
fun AbsEditEpisodeScreen(onClose: () -> Unit, viewModel: AbsEditEpisodeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val canLeave = !state.isDirty || state.saved
    val requestClose: () -> Unit = { if (canLeave) onClose() else showDiscardDialog = true }

    BackHandler(enabled = !canLeave) { showDiscardDialog = true }

    LaunchedEffect(state.saved) { if (state.saved) currentOnClose() }

    val message = state.message
    val messageText = message?.text()
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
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
        title = stringResource(R.string.abs_edit_episode_title),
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
                    start = { EpisodeNameFields(details, viewModel) },
                    end = {
                        EpisodeDescription(state, viewModel)
                        FeedAddress(state.feedAddress)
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
                    EpisodeNameFields(details, viewModel)
                    EpisodeDescription(state, viewModel)
                    FeedAddress(state.feedAddress)
                }
            }
        }
    }
}

@Composable
private fun EpisodeNameFields(details: AbsEpisodeDetails, viewModel: AbsEditEpisodeViewModel) {
    EpisodeField(R.string.admin_field_title, details.title) { viewModel.edit { copy(title = it) } }
    EpisodeField(R.string.abs_edit_subtitle, details.subtitle) {
        viewModel.edit { copy(subtitle = it) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EpisodeField(R.string.abs_sort_season, details.season, Modifier.weight(1f)) {
            viewModel.edit { copy(season = it) }
        }
        EpisodeField(R.string.abs_sort_episode, details.episode, Modifier.weight(1f)) {
            viewModel.edit { copy(episode = it) }
        }
    }
    AdminDropdownField(
        label = stringResource(R.string.abs_edit_type),
        valueLabel = stringResource(details.type.labelRes),
        entries = AbsEpisodeType.entries.map { stringResource(it.labelRes) to it },
        isSelected = { it == details.type },
        onSelect = { viewModel.edit { copy(type = it) } },
        modifier = Modifier.fillMaxWidth(),
    )
    AdminDateTimeFields(
        dateLabel = stringResource(R.string.media_info_label_published),
        value = details.publishedAt,
        onChange = { viewModel.edit { copy(publishedAt = it) } },
    )
}

@Composable
private fun EpisodeField(
    @StringRes labelRes: Int,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    AfinityTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = stringResource(labelRes),
    )
}

@Composable
private fun EpisodeDescription(state: AbsEditEpisodeUiState, viewModel: AbsEditEpisodeViewModel) {
    RichTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        label = stringResource(R.string.abs_edit_description),
        resetKey = state.loadCount,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FeedAddress(address: String?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(R.string.abs_edit_episode_address),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(
                text = address ?: stringResource(R.string.abs_edit_episode_not_linked),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
