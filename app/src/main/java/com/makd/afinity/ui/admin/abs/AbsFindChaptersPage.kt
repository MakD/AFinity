package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsChapterBook
import com.makd.afinity.data.models.audiobookshelf.AbsChapterRules
import com.makd.afinity.data.models.audiobookshelf.AbsFoundChapters
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminPill
import com.makd.afinity.ui.admin.components.AdminSaveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.FloatingButtonSpace
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsGroupTitle
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.utils.rememberHideKeyboard
import java.text.NumberFormat

private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1000.0

@Composable
internal fun AbsFindChaptersPage(
    state: AbsFindChaptersState,
    book: AbsChapterBook,
    hasUnsavedChanges: Boolean,
    viewModel: AbsChaptersViewModel,
) {
    val hideKeyboard = rememberHideKeyboard()
    var askReplace by rememberSaveable { mutableStateOf(false) }
    val onSearch = {
        hideKeyboard()
        viewModel.search()
    }

    if (askReplace) {
        ChapterReplaceDialog(
            message = stringResource(R.string.abs_chapters_replace_found_message),
            onConfirm = {
                askReplace = false
                viewModel.useFoundChapters()
            },
            onDismiss = { askReplace = false },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_chapters_find_title),
        onBackClick = viewModel::closeFind,
        floatingActionButton = {
            if (state.preview.isNotEmpty()) {
                AdminSaveButton(
                    saving = false,
                    onSave = {
                        if (hasUnsavedChanges) askReplace = true else viewModel.useFoundChapters()
                    },
                    label = stringResource(R.string.abs_chapters_use),
                )
            }
        },
    ) { contentPadding ->
        val found = state.found?.takeIf { state.preview.isNotEmpty() }
        val fields: @Composable () -> Unit = {
            FindFields(state = state, viewModel = viewModel, onSearch = onSearch)
            if (found != null) {
                FoundSummary(state = state, book = book)
                FoundSwitches(state = state, found = found, book = book, viewModel = viewModel)
            }
        }
        if (isLandscapeWindow()) {
            AdminSplitLayout(
                pane = {
                    fields()
                    FloatingButtonSpace()
                },
                itemSpacing = 0.dp,
            ) {
                findResults(state, book, viewModel::search)
                item { FloatingButtonSpace() }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = adminContentBottomPadding(hasFloatingButton = found != null),
                    ),
            ) {
                item(key = "fields") {
                    Column(
                        modifier = Modifier.padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        fields()
                    }
                }
                findResults(state, book, viewModel::search)
            }
        }
    }
}

@Composable
private fun FindFields(
    state: AbsFindChaptersState,
    viewModel: AbsChaptersViewModel,
    onSearch: () -> Unit,
) {
    val regions = remember {
        AbsChapterRules.regions.map { absRegionName(it) to it }.sortedBy { it.first }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AfinityTextField(
            value = state.asin,
            onValueChange = viewModel::setAsin,
            label = stringResource(R.string.abs_edit_asin),
            modifier = Modifier.weight(1f),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )
        AdminSearchButton(
            searching = state.searching,
            enabled = state.canSearch || state.searching,
            onClick = onSearch,
        )
    }
    AdminDropdownField(
        label = stringResource(R.string.abs_chapters_region),
        valueLabel = absRegionName(state.region),
        entries = regions,
        isSelected = { it == state.region },
        onSelect = viewModel::setRegion,
        modifier = Modifier.fillMaxWidth(),
        supportingText = stringResource(R.string.abs_chapters_region_help),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoundSummary(state: AbsFindChaptersState, book: AbsChapterBook) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AdminPill(
            text =
                if (book.chapters.isEmpty()) {
                    stringResource(R.string.abs_chapters_count_fmt, state.preview.size)
                } else {
                    stringResource(
                        R.string.abs_chapters_found_count_fmt,
                        state.preview.size,
                        book.chapters.size,
                    )
                },
        )
        AdminPill(
            text = matchLengthText((state.runtimeMs / MS_PER_MINUTE).toInt(), book.duration),
        )
    }
}

@Composable
private fun FoundSwitches(
    state: AbsFindChaptersState,
    found: AbsFoundChapters,
    book: AbsChapterBook,
    viewModel: AbsChaptersViewModel,
) {
    val canKeepStarts = book.chapters.isNotEmpty()
    if (!canKeepStarts && !found.hasBranding) return

    SettingsGroup(startPadding = 0.dp, endPadding = 0.dp) {
        if (canKeepStarts) {
            SettingsSwitchItem(
                title = stringResource(R.string.abs_chapters_keep_starts),
                subtitle = stringResource(R.string.abs_chapters_keep_starts_help),
                checked = state.keepStarts,
                onCheckedChange = viewModel::setKeepStarts,
            )
        }
        if (found.hasBranding) {
            if (canKeepStarts) SettingsDivider(startPadding = 16.dp)
            SettingsSwitchItem(
                title = stringResource(R.string.abs_chapters_branding),
                subtitle =
                    stringResource(
                        R.string.abs_chapters_branding_help_fmt,
                        secondsText(found.introMs),
                        secondsText(found.outroMs),
                    ),
                checked = state.withoutBranding,
                onCheckedChange = viewModel::setWithoutBranding,
            )
        }
    }
}

private fun secondsText(ms: Long): String =
    NumberFormat.getInstance().apply { maximumFractionDigits = 1 }.format(ms / MS_PER_SECOND)

private fun LazyListScope.findResults(
    state: AbsFindChaptersState,
    book: AbsChapterBook,
    onRetry: () -> Unit,
) {
    val chapters = state.preview
    if (chapters.isNotEmpty()) {
        item(key = "title") {
            SettingsGroupTitle(title = stringResource(R.string.abs_chapters_found))
        }
        itemsIndexed(items = chapters, key = { _, chapter -> chapter.key }) { index, chapter ->
            ChapterGroupPart(isFirst = index == 0, isLast = index == chapters.lastIndex) {
                FoundChapterRow(
                    index = index,
                    title = chapter.title,
                    times =
                        chapterLengthText(
                            start = chapter.start,
                            end = AbsChapterRules.endOf(chapters, index, book.duration),
                        ),
                )
            }
        }
        return
    }

    val problem = state.problem ?: AbsFindProblem.NOT_FOUND.takeIf { state.found != null }
    when (problem) {
        AbsFindProblem.NOT_FOUND ->
            findMessage(R.string.abs_chapters_not_found, R.string.abs_chapters_not_found_help)
        AbsFindProblem.INVALID_ASIN ->
            findMessage(R.string.abs_chapters_invalid_asin, R.string.abs_chapters_invalid_asin_help)
        AbsFindProblem.FAILED ->
            item(key = "failed") {
                AdminStateMessage(
                    iconRes = R.drawable.ic_cloud_off,
                    title = stringResource(R.string.admin_identify_search_failed_title),
                    message = stringResource(R.string.admin_identify_search_failed_message),
                    actionText = stringResource(R.string.action_retry),
                    onAction = onRetry,
                )
            }
        null -> Unit
    }
}

private fun LazyListScope.findMessage(@StringRes titleRes: Int, @StringRes messageRes: Int) {
    item(key = "message") {
        AdminStateMessage(
            iconRes = R.drawable.ic_search,
            title = stringResource(titleRes),
            message = stringResource(messageRes),
        )
    }
}

@Composable
private fun FoundChapterRow(index: Int, title: String, times: String) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChapterNumber(index)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { stringResource(R.string.abs_chapters_no_title) },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = times,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
