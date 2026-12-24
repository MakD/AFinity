package com.makd.afinity.ui.tv.apps

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.tvhome.TvApp
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.home.components.HomeSectionHeader
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.OkKeys

@Composable
fun TvAppsRow(
    onAllAppsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TvAppsViewModel = hiltViewModel(),
) {
    val loadedApps by viewModel.homeApps.collectAsStateWithLifecycle()
    val apps = loadedApps.orEmpty()
    val tileWidth = CardDimensions.landscapeCardWidth
    val rowHeight =
        CardDimensions.pictureRowHeight(tileWidth, CardDimensions.ASPECT_RATIO_LANDSCAPE)
    val listState = rememberLazyListState()
    val move = remember(apps) { TvAppMove(apps) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val finishMove = {
        move.finish()
        viewModel.saveHomeOrder(move.order)
    }
    BackHandler(enabled = move.isMoving, onBack = finishMove)

    LaunchedEffect(move, move.order, move.isMoving) {
        if (move.isMoving) listState.showWholeItem(move.movingIndex)
    }

    RefocusWhenTileIsGone(apps.size)

    Column(
        modifier =
            modifier.padding(horizontal = CardDimensions.RowGutter).onPreviewKeyEvent { event ->
                move.onKey(
                    event = event,
                    isRtl = isRtl,
                    onBeforeStep = { listState.keepScrollPosition() },
                    onFinish = finishMove,
                )
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HomeSectionHeader(
                title = stringResource(R.string.tv_apps_title),
                modifier = Modifier.alignByBaseline(),
            )
            if (move.isMoving) {
                Text(
                    text = stringResource(R.string.tv_apps_move_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        CardRow(state = listState, modifier = Modifier.height(rowHeight)) {
            items(items = move.order, key = { it.packageName }) { app ->
                TvAppTile(
                    app = app,
                    isOnHome = true,
                    viewModel = viewModel,
                    modifier = Modifier.width(tileWidth),
                    isLifted = move.isMoving(app),
                    onMove = if (move.order.size > 1) ({ move.start(app) }) else null,
                )
            }
            if (loadedApps != null) {
                item(key = "all_apps") {
                    TvIconTile(
                        text = stringResource(R.string.tv_apps_all),
                        iconRes = R.drawable.ic_layout_grid,
                        onClick = onAllAppsClick,
                        modifier = Modifier.width(tileWidth),
                    )
                }
            }
        }
    }
}

@Stable
private class TvAppMove(apps: List<TvApp>) {
    var order by mutableStateOf(apps)
        private set

    private var moving by mutableStateOf<TvApp?>(null)
    private var isOkPressed = false

    val isMoving: Boolean
        get() = moving != null

    val movingIndex: Int
        get() = order.indexOf(moving)

    fun isMoving(app: TvApp): Boolean = moving == app

    fun start(app: TvApp) {
        isOkPressed = false
        moving = app
    }

    fun finish() {
        moving = null
    }

    fun onKey(
        event: KeyEvent,
        isRtl: Boolean,
        onBeforeStep: () -> Unit,
        onFinish: () -> Unit,
    ): Boolean {
        if (!isMoving) return false
        val isDown = event.type == KeyEventType.KeyDown
        when (event.key) {
            Key.DirectionLeft,
            Key.DirectionRight ->
                if (isDown) {
                    onBeforeStep()
                    step(if ((event.key == Key.DirectionRight) != isRtl) 1 else -1)
                }
            Key.DirectionUp,
            Key.DirectionDown -> Unit
            in OkKeys ->
                if (isDown) {
                    isOkPressed = true
                } else if (isOkPressed) {
                    onFinish()
                }
            else -> return false
        }
        return true
    }

    private fun step(by: Int) {
        val from = movingIndex
        val to = from + by
        if (from < 0 || to !in order.indices) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
}

private fun LazyListState.keepScrollPosition() =
    requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)

private suspend fun LazyListState.showWholeItem(index: Int) {
    if (index < 0) return
    val viewport = layoutInfo
    val item = viewport.visibleItemsInfo.find { it.index == index }
    val isWhole =
        item != null &&
            item.offset >= viewport.viewportStartOffset &&
            item.offset + item.size <= viewport.viewportEndOffset
    if (!isWhole) animateScrollToItem((index - 1).coerceAtLeast(0))
}
