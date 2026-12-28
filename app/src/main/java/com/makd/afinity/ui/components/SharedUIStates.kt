package com.makd.afinity.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.preview.PreviewHost
import com.makd.afinity.ui.preview.WindowPreviews
import kotlinx.coroutines.delay

private const val SPINNER_DELAY_MILLIS = 500L
private const val SPINNER_FADE_MILLIS = 200

@Composable
fun DetailStateScreen(
    onHomeClick: (() -> Unit)?,
    onBackClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    AfinityScreen(
        topBar = {
            AfinityTopAppBar(title = {}, onHomeClick = onHomeClick, onBackClick = onBackClick)
        },
        modifier = Modifier.loadingPlaceholder(LoadingArea.PAGE),
    ) {
        content()
    }
}

@Composable
fun FullScreenLoading(modifier: Modifier = Modifier) {
    ScreenSpinner(modifier = Modifier.loadingPlaceholder().then(modifier))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScreenSpinner(
    modifier: Modifier = Modifier,
    delayMillis: Long = SPINNER_DELAY_MILLIS,
) {
    val spinnerAlpha = remember { Animatable(0f) }
    LaunchedEffect(spinnerAlpha) {
        delay(delayMillis)
        spinnerAlpha.animateTo(1f, animationSpec = tween(SPINNER_FADE_MILLIS))
    }
    Box(
        modifier = modifier.fillMaxSize().graphicsLayer { alpha = spinnerAlpha.value },
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator()
    }
}

@Composable
fun FullScreenError(
    message: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        ) {
            Text(
                text = title ?: stringResource(R.string.home_error_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message ?: stringResource(R.string.error_unknown),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionText != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onActionClick,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                ) {
                    Text(text = actionText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@WindowPreviews
@Composable
private fun FullScreenErrorWindowPreview() {
    PreviewHost(modifier = Modifier.fillMaxSize()) {
        FullScreenError(
            message = stringResource(R.string.error_load_content_generic),
            actionText = stringResource(R.string.action_retry),
            onActionClick = {},
        )
    }
}

@Composable
fun FullScreenEmpty(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: Painter? = null,
    iconSize: Dp = 48.dp,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    secondaryActionText: String? = null,
    onSecondaryActionClick: (() -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        ) {
            if (icon != null) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(iconSize),
                )
            }
            if (title != null) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionText != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onActionClick,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) {
                        Text(text = actionText, style = MaterialTheme.typography.labelLarge)
                    }
                    if (secondaryActionText != null && onSecondaryActionClick != null) {
                        OutlinedButton(onClick = onSecondaryActionClick) {
                            Text(
                                text = secondaryActionText,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@WindowPreviews
@Composable
private fun FullScreenEmptyWindowPreview() {
    PreviewHost(modifier = Modifier.fillMaxSize()) {
        FullScreenEmpty(
            title = stringResource(R.string.empty_servers_title),
            message = stringResource(R.string.empty_servers_message),
            icon = painterResource(id = R.drawable.ic_server),
            actionText = stringResource(R.string.action_retry),
            onActionClick = {},
        )
    }
}
