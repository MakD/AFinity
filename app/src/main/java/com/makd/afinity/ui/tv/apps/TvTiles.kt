package com.makd.afinity.ui.tv.apps

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.tvhome.TvApp
import com.makd.afinity.tvhome.TvInput
import com.makd.afinity.tvhome.TvInputKind
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.LocalTvRowFocus
import com.makd.afinity.ui.utils.tvFocusRing

private val TileShape = RoundedCornerShape(12.dp)
private const val LIFTED_SCALE = 1.05f
private const val REFOCUS_ATTEMPTS = 10

@Composable
internal fun rememberOpenOnTv(): (() -> Boolean) -> Unit {
    val context = LocalContext.current
    val failedMessage = stringResource(R.string.tv_apps_open_failed)
    return remember<(() -> Boolean) -> Unit>(context, failedMessage) {
        { open ->
            if (!open()) Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
internal fun RefocusWhenTileIsGone(tiles: Int) {
    val rowFocus = LocalTvRowFocus.current ?: return
    var lastTiles by remember { mutableIntStateOf(tiles) }
    LaunchedEffect(tiles) {
        val isOneGone = tiles < lastTiles
        lastTiles = tiles
        if (!isOneGone || rowFocus.lastRow == null) return@LaunchedEffect
        repeat(REFOCUS_ATTEMPTS) {
            withFrameNanos {}
            if (rowFocus.requestLastRow()) return@LaunchedEffect
        }
    }
}

@Composable
private fun TvTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMenu: (() -> Unit)? = null,
    isLifted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .aspectRatio(CardDimensions.ASPECT_RATIO_LANDSCAPE)
                .graphicsLayer {
                    val scale = if (isLifted) LIFTED_SCALE else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onLongClick = onOpenMenu,
                    onClick = onClick,
                )
                .tvFocusRing(interactionSource, TileShape)
                .clip(TileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun TvIconTile(
    text: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    TvTile(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp).size(28.dp),
            )
            TileName(text)
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TileName(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun TvInputTile(input: TvInput, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvIconTile(
        text = input.shownName(),
        iconRes = input.icon,
        onClick = onClick,
        modifier = modifier,
        supportingText = input.device,
    )
}

@Composable
internal fun TvInput.shownName(): String =
    if (kind == TvInputKind.TUNER) stringResource(R.string.tv_apps_tuner) else name

internal val TvInput.icon: Int
    @DrawableRes
    get() = if (kind == TvInputKind.TUNER) R.drawable.ic_device_tv else R.drawable.ic_hdmi

@Composable
internal fun TvAppTile(
    app: TvApp,
    isOnHome: Boolean,
    viewModel: TvAppsViewModel,
    modifier: Modifier = Modifier,
    showsPin: Boolean = false,
    isLifted: Boolean = false,
    onMove: (() -> Unit)? = null,
) {
    val open = rememberOpenOnTv()
    var isMenuOpen by remember { mutableStateOf(false) }
    val picture by
        produceState(initialValue = viewModel.loadedPicture(app), app) {
            value = viewModel.loadPicture(app)
        }

    Box(modifier = modifier) {
        TvTile(
            onClick = { open { viewModel.open(app) } },
            onOpenMenu = { isMenuOpen = true },
            isLifted = isLifted,
        ) {
            val shown = picture
            if (shown != null && shown.isBanner) {
                Image(
                    bitmap = shown.image,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (shown != null) {
                        Image(
                            bitmap = shown.image,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    TileName(app.name)
                }
            }
            if (showsPin && isOnHome) OnHomePin(modifier = Modifier.fillMaxSize())
        }
        AfinityActionMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
            actions =
                appActions(
                    app = app,
                    isOnHome = isOnHome,
                    onMove = onMove,
                    onSetOnHome = { onHome -> viewModel.setOnHome(app, onHome) },
                    onOpenInfo = { open { viewModel.openInfo(app) } },
                    onUninstall = { open { viewModel.askToUninstall(app) } },
                ),
        )
    }
}

@Composable
private fun OnHomePin(modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(6.dp), contentAlignment = Alignment.TopEnd) {
        Icon(
            painter = painterResource(R.drawable.ic_pin),
            contentDescription = stringResource(R.string.tv_apps_on_home),
            tint = Color.White,
            modifier =
                Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(4.dp)
                    .size(14.dp),
        )
    }
}

@Composable
private fun appActions(
    app: TvApp,
    isOnHome: Boolean,
    onMove: (() -> Unit)?,
    onSetOnHome: (Boolean) -> Unit,
    onOpenInfo: () -> Unit,
    onUninstall: () -> Unit,
): List<DetailMenuAction> =
    listOfNotNull(
        onMove?.let {
            DetailMenuAction(
                label = stringResource(R.string.tv_apps_move),
                iconRes = R.drawable.ic_arrows_move_horizontal,
                onClick = it,
            )
        },
        DetailMenuAction(
            label =
                stringResource(
                    if (isOnHome) R.string.tv_apps_remove_from_home
                    else R.string.tv_apps_add_to_home,
                ),
            iconRes = if (isOnHome) R.drawable.ic_close else R.drawable.ic_pin,
            onClick = { onSetOnHome(!isOnHome) },
        ),
        DetailMenuAction(
            label = stringResource(R.string.tv_apps_info),
            iconRes = R.drawable.ic_info,
            onClick = onOpenInfo,
            dividerBefore = true,
        ),
        if (app.isPartOfTheTv) {
            null
        } else {
            DetailMenuAction(
                label = stringResource(R.string.tv_apps_uninstall),
                iconRes = R.drawable.ic_delete,
                onClick = onUninstall,
                destructive = true,
            )
        },
    )
