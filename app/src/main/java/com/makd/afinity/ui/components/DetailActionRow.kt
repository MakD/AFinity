package com.makd.afinity.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.item.components.shared.CompactButtonIconSize
import com.makd.afinity.ui.item.components.shared.DetailPrimaryButton
import com.makd.afinity.ui.preview.FontScalePreviews
import com.makd.afinity.ui.preview.PreviewHost
import com.makd.afinity.ui.preview.WidthPreviews
import com.makd.afinity.ui.tv.components.TvActionButton
import com.makd.afinity.ui.tv.components.TvActionButtonSize
import com.makd.afinity.ui.tv.components.TvActionRow
import com.makd.afinity.ui.tv.components.TvActionSpacing
import com.makd.afinity.ui.tv.components.TvMoreButton
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.ignoreHeldOkOnTv

private val ActionIconSize = 26.dp

class DetailMenuAction(
    val label: String,
    @DrawableRes val iconRes: Int,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val dividerBefore: Boolean = false,
    val iconTint: Color? = null,
    val trailingText: String? = null,
    val supportingText: String? = null,
    val selected: Boolean = false,
)

@Composable
fun DetailActionRow(
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    onShuffle: (() -> Unit)? = null,
    playbackEnabled: Boolean = true,
    moreActions: List<DetailMenuAction> = emptyList(),
    @DrawableRes playIconRes: Int = R.drawable.ic_player_play_filled,
    playContentDescription: String? = null,
    isPlaying: Boolean = false,
    onPause: (() -> Unit)? = null,
    playFocusRequester: FocusRequester? = null,
    status: (@Composable () -> Unit)? = null,
    leadingActions: @Composable RowScope.() -> Unit,
) {
    val showPause = isPlaying && onPause != null
    if (LocalIsTelevision.current) {
        TvActionRow(
            spacing = TvActionSpacing,
            modifier = modifier,
            mainFocus = playFocusRequester,
        ) {
            DetailPrimaryButton(
                text = stringResource(if (showPause) R.string.cd_pause else R.string.action_play),
                onClick = { if (showPause) onPause.invoke() else onPlay() },
                modifier =
                    if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester)
                    else Modifier,
                iconContent = {
                    PlayPauseIcon(
                        isPlaying = showPause,
                        size = CompactButtonIconSize,
                        playIconRes = playIconRes,
                        playDescription = null,
                        pauseDescription = null,
                    )
                },
                enabled = playbackEnabled,
                compactHeight = TvActionButtonSize,
            )
            if (onShuffle != null) {
                TvActionButton(
                    iconRes = R.drawable.ic_arrows_shuffle,
                    label = stringResource(R.string.cd_music_shuffle),
                    onClick = onShuffle,
                    size = TvActionButtonSize,
                    enabled = playbackEnabled,
                )
            }
            leadingActions()
            TvMoreButton(actions = moreActions, size = TvActionButtonSize)
        }
        return
    }
    Column(modifier = modifier) {
        PhoneActionRow(
            onPlay = { if (showPause) onPause.invoke() else onPlay() },
            onShuffle = onShuffle,
            playbackEnabled = playbackEnabled,
            moreActions = moreActions,
            playIconRes = playIconRes,
            playContentDescription = playContentDescription,
            showPause = showPause,
            modifier = Modifier.fillMaxWidth(),
            leadingActions = leadingActions,
        )
        if (status != null) {
            Box(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) { status() }
        }
    }
}

@Composable
private fun PhoneActionRow(
    onPlay: () -> Unit,
    onShuffle: (() -> Unit)?,
    playbackEnabled: Boolean,
    moreActions: List<DetailMenuAction>,
    @DrawableRes playIconRes: Int,
    playContentDescription: String?,
    showPause: Boolean,
    modifier: Modifier = Modifier,
    leadingActions: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingActions()
            if (moreActions.isNotEmpty()) {
                DetailMoreMenu(moreActions)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 8.dp),
        ) {
            if (onShuffle != null) {
                IconButton(onClick = onShuffle, enabled = playbackEnabled) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrows_shuffle),
                        contentDescription = stringResource(R.string.cd_music_shuffle),
                        tint =
                            if (playbackEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            FloatingActionButton(
                onClick = { if (playbackEnabled) onPlay() },
                containerColor =
                    if (playbackEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor =
                    if (playbackEnabled) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                shape = CircleShape,
                modifier = Modifier.size(56.dp),
            ) {
                PlayPauseIcon(
                    isPlaying = showPause,
                    size = 26.dp,
                    playIconRes = playIconRes,
                    playDescription = playContentDescription ?: stringResource(R.string.cd_play),
                )
            }
        }
    }
}

@Composable
fun DetailActionIcon(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledTint: Color = tint,
    tvFocusedTint: Color = Color.Unspecified,
    tvLabel: String = contentDescription,
    pop: TogglePop? = null,
) {
    if (LocalIsTelevision.current) {
        val isPlainTint = tint == MaterialTheme.colorScheme.onSurfaceVariant
        TvActionButton(
            iconRes = iconRes,
            label = tvLabel,
            onClick = onClick,
            size = TvActionButtonSize,
            description = contentDescription,
            iconTint = if (isPlainTint) MaterialTheme.colorScheme.onSurface else tint,
            enabled = enabled,
            focusedIconTint = tvFocusedTint,
            pop = pop,
        )
        return
    }
    IconButton(
        onClick = {
            pop?.onTap()
            onClick()
        },
        enabled = enabled,
        modifier = pop?.ring(tint, ActionIconSize) ?: Modifier,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (enabled) tint else disabledTint,
            modifier = (pop?.icon() ?: Modifier).size(ActionIconSize),
        )
    }
}

@Composable
fun DetailMoreMenu(
    actions: List<DetailMenuAction>,
    iconSize: Dp = 26.dp,
    contentDescription: String? = null,
) {
    if (LocalIsTelevision.current) {
        TvMoreButton(actions = actions, size = TvActionButtonSize)
        return
    }
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_options),
                contentDescription =
                    contentDescription ?: stringResource(R.string.cd_music_more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }
        AfinityActionMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = actions,
        )
    }
}

@Composable
fun AfinityActionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<DetailMenuAction>,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    header: (@Composable () -> Unit)? = null,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.ignoreHeldOkOnTv(expanded),
        offset = offset,
    ) {
        header?.invoke()
        actions.forEachIndexed { index, action ->
            val startsDestructive =
                index > 0 && action.destructive && !actions[index - 1].destructive
            if (index > 0 && (action.dividerBefore || startsDestructive)) {
                HorizontalDivider()
            }
            AfinityMenuItem(
                text = action.label,
                iconRes = action.iconRes,
                destructive = action.destructive,
                iconTint = action.iconTint,
                enabled = action.enabled,
                trailingText = action.trailingText,
                supportingText = action.supportingText,
                selected = action.selected,
                onClick = {
                    onDismissRequest()
                    action.onClick()
                },
            )
        }
    }
}

@Composable
private fun PreviewActionIcon(iconRes: Int) {
    IconButton(onClick = {}) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun DetailActionRowPreviewContent() {
    PreviewHost {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 4, 3).forEach { count ->
                DetailActionRow(
                    onShuffle = {},
                    onPlay = {},
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    listOf(
                            R.drawable.ic_favorite,
                            R.drawable.ic_compass,
                            R.drawable.ic_download,
                            R.drawable.ic_delete,
                            R.drawable.ic_edit,
                        )
                        .take(count)
                        .forEach { PreviewActionIcon(it) }
                }
            }
        }
    }
}

@WidthPreviews
@Composable
private fun DetailActionRowWidthPreview() {
    DetailActionRowPreviewContent()
}

@FontScalePreviews
@Composable
private fun DetailActionRowFontScalePreview() {
    DetailActionRowPreviewContent()
}
