package com.makd.afinity.ui.admin.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.makd.afinity.R
import com.makd.afinity.navigation.LocalPlayerOffset
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityBackButton
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.LocalSettingsSubtitleMaxLines
import com.makd.afinity.ui.components.playerClearance

private const val SUBTITLE_MAX_LINES = 3
private val FLOATING_BUTTON_CLEARANCE = 96.dp
private val CONTENT_END_PADDING = 16.dp

fun adminContentBottomPadding(hasFloatingButton: Boolean): Dp =
    if (hasFloatingButton) FLOATING_BUTTON_CLEARANCE else CONTENT_END_PADDING

@Composable
fun AdminScaffold(
    title: String,
    onBackClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    titleContent: (@Composable () -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val playerOffset = LocalPlayerOffset.current

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = {
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        AfinityTopAppBarTitle(title)
                    }
                },
                actions = actions,
                navigationIcon =
                    navigationIcon
                        ?: if (onBackClick != null) {
                            { AfinityBackButton(onClick = onBackClick) }
                        } else {
                            null
                        },
                backgroundOpacity = backgroundOpacity,
            )
        },
        bottomBar = {
            if (bottomBar != null) {
                Box(modifier = Modifier.padding(bottom = playerClearance())) { bottomBar() }
            }
        },
        snackbarHost = {
            if (snackbarHostState != null) {
                AFinitySnackbarHost(snackbarHostState)
            }
        },
        floatingActionButton = {
            Box(modifier = Modifier.padding(bottom = playerClearance())) { floatingActionButton() }
        },
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        CompositionLocalProvider(LocalSettingsSubtitleMaxLines provides SUBTITLE_MAX_LINES) {
            content(
                PaddingValues(
                    top = paddingValues.calculateTopPadding(),
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                    bottom =
                        max(max(paddingValues.calculateBottomPadding(), playerOffset), imeBottom),
                ),
            )
        }
    }
}

@Composable
fun <T : Any> AdminLoadContent(
    data: T?,
    failed: Boolean,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    content: @Composable (T) -> Unit,
) {
    when {
        data != null -> content(data)
        failed ->
            FullScreenError(
                message = stringResource(R.string.error_load_content_generic),
                modifier = Modifier.padding(contentPadding),
                actionText = stringResource(R.string.action_retry),
                onActionClick = onRetry,
            )
        else -> FullScreenLoading(modifier = Modifier.padding(contentPadding))
    }
}

@Composable
fun AdminPill(text: String, modifier: Modifier = Modifier, emphasised: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color =
            if (emphasised) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color =
                if (emphasised) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
