package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsItemDetails
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.data.models.audiobookshelf.text
import com.makd.afinity.data.models.audiobookshelf.withNames
import com.makd.afinity.data.models.audiobookshelf.withText
import com.makd.afinity.ui.admin.components.AdminArtwork
import com.makd.afinity.ui.admin.components.AdminArtworkImage
import com.makd.afinity.ui.admin.components.AdminChipInput
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSplitForm
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.RichTextField

private const val NEW_VALUE_MAX_LINES = 8
private const val CURRENT_VALUE_MAX_LINES = 3
private val CoverWidth = 88.dp
private val CoverOptionWidth = 56.dp
private val FixedFields =
    setOf(AbsDetailField.COVER, AbsDetailField.EXPLICIT, AbsDetailField.ABRIDGED)
private val TallFields = setOf(AbsDetailField.COVER, AbsDetailField.DESCRIPTION)

@Composable
internal fun AbsMatchChoicePage(
    state: AbsMatchUiState,
    choice: AbsMatchChoice,
    viewModel: AbsMatchViewModel,
) {
    val item = state.item ?: return
    val snackbarHostState = remember { SnackbarHostState() }
    val changedFields = remember(state) { state.changedFields }
    val sameFields = remember(state) { state.sameFields }
    val pickedFields = remember(state) { state.pickedFields }

    val message = state.message
    val failedText = stringResource(R.string.admin_identify_apply_failed)
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message.serverText ?: failedText)
            viewModel.consumeMessage()
        }
    }

    choice.draft?.let { draft ->
        ValueDialog(draft = draft, known = state.known, viewModel = viewModel)
    }

    AdminScaffold(
        title = stringResource(R.string.abs_match_choose_title),
        onBackClick = viewModel::closeChoice,
        snackbarHostState = snackbarHostState,
        floatingActionButton = {
            if (pickedFields.isNotEmpty() && !state.saved) {
                AdminSaveButton(
                    saving = state.saving,
                    onSave = viewModel::save,
                    label = stringResource(R.string.admin_identify_use_match),
                )
            }
        },
    ) { contentPadding ->
        val changes: @Composable (List<AbsDetailField>) -> Unit = { fields ->
            ChangesGroup(
                fields = fields,
                pickedFields = pickedFields,
                item = item,
                itemDescription = state.itemDescription,
                choice = choice,
                viewModel = viewModel,
            )
        }
        val selectAll: @Composable () -> Unit = {
            SelectAllRow(
                selected = pickedFields.size == changedFields.size,
                onToggle = viewModel::toggleAll,
            )
        }
        val (tallFields, shortFields) = changedFields.partition { it in TallFields }

        if (isLandscapeWindow() && tallFields.isNotEmpty() && shortFields.isNotEmpty()) {
            AdminSplitForm(
                start = {
                    selectAll()
                    changes(tallFields)
                    SameFieldsText(fields = sameFields)
                },
                end = { changes(shortFields) },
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
                if (changedFields.isNotEmpty()) {
                    selectAll()
                    changes(changedFields)
                }
                SameFieldsText(fields = sameFields)
            }
        }
    }
}

@Composable
private fun ChangesGroup(
    fields: List<AbsDetailField>,
    pickedFields: Collection<AbsDetailField>,
    item: AbsEditableItem,
    itemDescription: RichText,
    choice: AbsMatchChoice,
    viewModel: AbsMatchViewModel,
) {
    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        fields.forEachIndexed { index, field ->
            if (index > 0) SettingsDivider(startPadding = 16.dp)
            val isPicked = field in pickedFields
            if (field == AbsDetailField.COVER) {
                CoverRow(
                    choice = choice,
                    currentArtwork = item.matchArtwork(viewModel.imageBase),
                    selected = isPicked,
                    onToggle = { viewModel.toggle(field) },
                    onPick = viewModel::setCover,
                )
            } else {
                ValueRow(
                    field = field,
                    newValue = choice.details.valueText(field, choice.description),
                    currentValue = item.details.valueText(field, itemDescription),
                    selected = isPicked,
                    onToggle = { viewModel.toggle(field) },
                    onEdit = if (field in FixedFields) null else ({ viewModel.openDraft(field) }),
                )
            }
        }
    }
}

@Composable
private fun SameFieldsText(fields: List<AbsDetailField>) {
    if (fields.isEmpty()) return
    val names = fields.map { stringResource(it.titleRes) }
    Text(
        text = stringResource(R.string.abs_match_same_fmt, names.joinToString(", ")),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SelectAllRow(selected: Boolean, onToggle: () -> Unit) {
    PickRow(
        selected = selected,
        onToggle = onToggle,
        modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.downloads_select_all),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PickRow(
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .toggleable(
                    value = selected,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                )
                .then(modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SelectionIndicator(selected = selected, unselectedColor = Color.Transparent)
        content()
    }
}

@Composable
private fun ValueRow(
    field: AbsDetailField,
    newValue: String,
    currentValue: String,
    selected: Boolean,
    onToggle: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    val label = stringResource(field.titleRes)
    PickRow(
        selected = selected,
        onToggle = onToggle,
        modifier =
            Modifier.heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = newValue.ifBlank { stringResource(R.string.abs_match_empty) },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = NEW_VALUE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    if (currentValue.isBlank()) stringResource(R.string.abs_match_empty_now)
                    else stringResource(R.string.abs_match_now_fmt, currentValue),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = CURRENT_VALUE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.cd_abs_match_change_fmt, label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CoverRow(
    choice: AbsMatchChoice,
    currentArtwork: AdminArtwork,
    selected: Boolean,
    onToggle: () -> Unit,
    onPick: (String) -> Unit,
) {
    val isPodcast = choice.details.isPodcast
    Column {
        PickRow(
            selected = selected,
            onToggle = onToggle,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(AbsDetailField.COVER.titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            LabelledCover(
                artwork = matchArtwork(choice.coverUrl, isPodcast),
                label = stringResource(R.string.abs_match_cover_new),
                labelColor = MaterialTheme.colorScheme.primary,
            )
            LabelledCover(
                artwork = currentArtwork,
                label = stringResource(R.string.abs_match_cover_now),
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (choice.result.covers.size > 1) {
            CoverOptions(
                covers = choice.result.covers,
                isPodcast = isPodcast,
                selectedUrl = choice.coverUrl,
                onPick = onPick,
            )
        }
    }
}

@Composable
private fun LabelledCover(artwork: AdminArtwork, label: String, labelColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AdminArtworkImage(
            artwork = artwork,
            corner = 12.dp,
            modifier = Modifier.width(CoverWidth),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(CoverWidth),
        )
    }
}

@Composable
private fun CoverOptions(
    covers: List<String>,
    isPodcast: Boolean,
    selectedUrl: String?,
    onPick: (String) -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(covers) { index, url ->
            val isSelected = url == selectedUrl
            val label = stringResource(R.string.cd_abs_match_cover_fmt, index + 1, covers.size)
            AdminArtworkImage(
                artwork = matchArtwork(url, isPodcast),
                corner = 8.dp,
                modifier =
                    Modifier.width(CoverOptionWidth)
                        .clip(shape)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onPick(url) },
                        )
                        .semantics { contentDescription = label }
                        .border(
                            border =
                                BorderStroke(
                                    width = 2.dp,
                                    color =
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else Color.Transparent,
                                ),
                            shape = shape,
                        ),
            )
        }
    }
}

@Composable
private fun ValueDialog(
    draft: AbsMatchDraft,
    known: FilterDataResponse,
    viewModel: AbsMatchViewModel,
) {
    val field = draft.field
    val title = stringResource(field.titleRes)
    AfinityConfirmDialog(
        title = title,
        message = null,
        confirmLabel = stringResource(R.string.action_done),
        destructive = false,
        onConfirm = viewModel::finishDraft,
        onDismiss = viewModel::dismissDraft,
        extra = {
            val names = draft.details.names(field)
            when {
                field == AbsDetailField.DESCRIPTION ->
                    RichTextField(
                        value = draft.description,
                        onValueChange = { text ->
                            viewModel.editDraft { copy(description = text) }
                        },
                        label = title,
                        resetKey = field,
                        modifier = Modifier.fillMaxWidth(),
                    )

                field == AbsDetailField.SERIES ->
                    AbsSeriesInput(
                        series = draft.details.series,
                        knownSeries = remember(known) { known.seriesNames },
                        onChange = { series ->
                            viewModel.editDraft { copy(details = details.copy(series = series)) }
                        },
                    )

                names != null ->
                    AdminChipInput(
                        chips = names,
                        pendingText = draft.pendingName,
                        onPendingChange = { text ->
                            viewModel.editDraft { copy(pendingName = text) }
                        },
                        onAdd = { viewModel.addDraftNames(draft.pendingName) },
                        onRemove = { name ->
                            viewModel.editDraft {
                                copy(
                                    details =
                                        details.withNames(
                                            field,
                                            details.names(field).orEmpty() - name,
                                        ),
                                )
                            }
                        },
                        suggestions = remember(known, field) { known.knownNames(field) },
                        onPickSuggestion = viewModel::addDraftNames,
                    )

                else ->
                    AfinityTextField(
                        value = draft.details.text(field).orEmpty(),
                        onValueChange = { text ->
                            viewModel.editDraft {
                                copy(details = details.withText(field, text))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
            }
        },
    )
}

@Composable
private fun AbsItemDetails.valueText(field: AbsDetailField, description: RichText): String =
    when (field) {
        AbsDetailField.DESCRIPTION -> description.text.trim()
        AbsDetailField.SERIES -> series.joinToString(", ") { it.label }
        AbsDetailField.EXPLICIT -> yesOrNo(isExplicit)
        AbsDetailField.ABRIDGED -> yesOrNo(isAbridged)
        else -> text(field) ?: names(field).orEmpty().joinToString(", ")
    }

@Composable
private fun yesOrNo(value: Boolean): String =
    stringResource(if (value) R.string.media_info_yes else R.string.media_info_no)
