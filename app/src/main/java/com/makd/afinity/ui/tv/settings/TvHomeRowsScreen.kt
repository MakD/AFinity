package com.makd.afinity.ui.tv.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.CustomHomeSection
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.ui.components.AfinitySwitch
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsSwitchItem
import com.makd.afinity.ui.components.tvListRow
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.settings.appearance.AppearanceSettingsLayout
import com.makd.afinity.ui.settings.home.AlwaysShownGroup
import com.makd.afinity.ui.settings.home.CustomSectionsUiState
import com.makd.afinity.ui.settings.home.CustomSectionsViewModel
import com.makd.afinity.ui.settings.home.DECADE_DIALOG_HEIGHT
import com.makd.afinity.ui.settings.home.DecadePickerDialog
import com.makd.afinity.ui.settings.home.DiscoveryGroup
import com.makd.afinity.ui.settings.home.GroupHeader
import com.makd.afinity.ui.settings.home.formatSeasonRange
import com.makd.afinity.ui.settings.home.heroContentSummary
import com.makd.afinity.ui.settings.home.sourceTypeIcon
import com.makd.afinity.ui.utils.skipFocusOnTv
import java.util.Locale

@Composable
fun TvHomeRowsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CustomSectionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editingDecades by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onBackClick)

    AppearanceSettingsLayout(
        onBackClick = onBackClick,
        modifier = modifier,
        showBackButton = false,
        title = stringResource(R.string.custom_sections_title),
    ) {
        item { AlwaysShownGroup() }
        item { BuiltInRowsGroup(uiState = uiState, viewModel = viewModel) }
        item {
            GroupHeader(
                title = stringResource(R.string.custom_sections_group_yours),
                caption = stringResource(R.string.tv_custom_sections_yours_caption),
            )
        }
        if (uiState.sections.isEmpty()) {
            item { NoOwnRows() }
        } else {
            items(uiState.sections, key = { it.id }) { section ->
                OwnRow(
                    section = section,
                    sourceLabels = uiState.sourceLabelsFor(section),
                    locale = locale,
                    onToggle = { viewModel.setEnabled(section.id, it) },
                )
            }
        }
        item {
            DiscoveryGroup(
                discovery = uiState.discovery,
                viewModel = viewModel,
                onEditDecades = { editingDecades = true },
            )
        }
    }

    if (editingDecades) {
        DecadePickerDialog(
            discovery = uiState.discovery,
            viewModel = viewModel,
            height = min(DECADE_DIALOG_HEIGHT, windowHeightDp() * 0.9f),
            onDismiss = { editingDecades = false },
        )
    }
}

@Composable
private fun BuiltInRowsGroup(uiState: CustomSectionsUiState, viewModel: CustomSectionsViewModel) {
    Column {
        GroupHeader(
            title = stringResource(R.string.custom_sections_group_rows),
            caption = stringResource(R.string.custom_sections_rows_caption),
        )
        SettingsGroup {
            HomeRow.configurable
                .filterNot { it in uiState.rowsNotOnThisDevice }
                .forEachIndexed { index, row ->
                    if (index > 0) SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(row.labelRes),
                        subtitle =
                            if (row == HomeRow.HERO_CAROUSEL) {
                                heroContentSummary(
                                    source = uiState.heroSource,
                                    sourceLabels =
                                        uiState.heroSource.toCustomSection()?.let {
                                            uiState.sourceLabelsFor(it)
                                        },
                                )
                            } else {
                                row.summaryRes?.let { stringResource(it) }
                            },
                        checked = row !in uiState.hiddenRows,
                        onCheckedChange = { viewModel.setRowVisible(row, it) },
                    )
                }
        }
    }
}

@Composable
private fun OwnRow(
    section: CustomHomeSection,
    sourceLabels: List<String>?,
    locale: Locale,
    onToggle: (Boolean) -> Unit,
) {
    val contentAlpha = if (section.enabled) 1f else 0.45f

    Surface(
        onClick = { onToggle(!section.enabled) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).tvListRow(section.id),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(40.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = contentAlpha),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = sourceTypeIcon(section.sourceType)),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text =
                        section.title.ifBlank { stringResource(R.string.custom_sections_untitled) },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        listOfNotNull(
                                stringResource(section.sourceType.labelRes),
                                sourceLabels?.takeIf { it.isNotEmpty() }?.joinToString(", "),
                            )
                            .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (section.isSeasonal) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text =
                                formatSeasonRange(
                                    section.seasonStart.orEmpty(),
                                    section.seasonEnd.orEmpty(),
                                    locale,
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                        )
                    }
                }
            }

            AfinitySwitch(
                checked = section.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.skipFocusOnTv(),
            )
        }
    }
}

@Composable
private fun NoOwnRows() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_device_mobile),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.tv_custom_sections_none_title),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.tv_custom_sections_none_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
