package com.makd.afinity.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R

val LocalSettingsSubtitleMaxLines = staticCompositionLocalOf { Int.MAX_VALUE }

@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    startPadding: Dp = 16.dp,
    endPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(start = startPadding, end = endPadding)) {
        if (title != null) {
            SettingsGroupTitle(title = title)
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) { content() }
        }
    }
}

@Composable
fun SettingsGroupTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

val SETTINGS_TEXT_START_PADDING = 56.dp
val SETTINGS_EXPANDED_START_PADDING = 72.dp

@Composable
fun SettingsDivider(startPadding: Dp = SETTINGS_TEXT_START_PADDING) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startPadding, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
    )
}

@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role = Role.Button,
    subtitleColor: Color? = null,
    subtitleMaxLines: Int = LocalSettingsSubtitleMaxLines.current,
    iconTint: Color? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    belowSubtitle: @Composable (() -> Unit)? = null,
    isOpen: Boolean = false,
    checked: Boolean? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val contentAlpha = if (enabled) 1f else 0.38f
    val openColor = MaterialTheme.colorScheme.secondaryContainer

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { if (isOpen) selected = true }
                .drawBehind {
                    if (isOpen) {
                        val inset = 8.dp.toPx()
                        drawRoundRect(
                            color = openColor,
                            topLeft = Offset(inset, 0f),
                            size = Size(size.width - inset * 2, size.height),
                            cornerRadius = CornerRadius(16.dp.toPx()),
                        )
                    }
                }
                .then(if (onClick != null && enabled) Modifier.tvListRow(title) else Modifier)
                .then(
                    when {
                        checked != null ->
                            Modifier.toggleable(
                                value = checked,
                                enabled = onClick != null && enabled,
                                role = role,
                                interactionSource = interactionSource,
                                onValueChange = { onClick?.invoke() },
                            )

                        onClick != null && enabled ->
                            Modifier.clickable(role = role, onClick = onClick)

                        else -> Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(16.dp))
        } else if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint =
                    (iconTint ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(
                        alpha = contentAlpha,
                    ),
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        (subtitleColor ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(
                            alpha = contentAlpha,
                        ),
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            belowSubtitle?.invoke()
        }

        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SettingsSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    subtitleMaxLines: Int = LocalSettingsSubtitleMaxLines.current,
    action: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    SettingsItem(
        icon = icon,
        title = title,
        subtitle = subtitle,
        subtitleMaxLines = subtitleMaxLines,
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        role = Role.Switch,
        modifier = modifier,
        checked = checked,
        interactionSource = interactionSource,
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (action != null) {
                    action()
                    VerticalDivider(
                        modifier = Modifier.height(24.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                AfinitySwitch(
                    checked = checked,
                    onCheckedChange = null,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    enabled = enabled,
                    interactionSource = interactionSource,
                )
            }
        },
    )
}
