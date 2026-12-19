package com.makd.afinity.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.Connectivity
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.server.ConnectionType
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.ui.theme.CardDimensions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AfinityTopAppBarViewModel
@Inject
constructor(
    offlineModeManager: OfflineModeManager,
    private val serverRepository: ServerRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {
    val connectionType = offlineModeManager.connectionType
    val connectivity = offlineModeManager.connectivity

    private val _isRetrying = MutableStateFlow(false)
    val isRetrying: StateFlow<Boolean> = _isRetrying.asStateFlow()

    fun retryConnection() {
        if (_isRetrying.value) return
        viewModelScope.launch {
            _isRetrying.value = true
            try {
                serverRepository.forceReconnect()
            } finally {
                _isRetrying.value = false
            }
        }
    }

    fun goOnline() {
        if (_isRetrying.value) return
        viewModelScope.launch {
            _isRetrying.value = true
            try {
                preferencesRepository.setOfflineMode(false)
                serverRepository.forceReconnect()
            } finally {
                _isRetrying.value = false
            }
        }
    }
}

data class AppBarProfile(val onClick: () -> Unit, val name: String?, val imageUrl: String?)

private val TopBarEdgeInset = CardDimensions.RowGutter - 4.dp
private val TopBarLeadingGap = 16.dp
private val TopBarControlSize = 32.dp

private val PillTouchInset = (48.dp - TopBarControlSize) / 2
private val PillColor = Color.Black.copy(alpha = 0.3f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfinityTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    onRandomClick: (() -> Unit)? = null,
    profile: AppBarProfile? = null,
    onMenuClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onHomeClick: (() -> Unit)? = null,
    backgroundOpacity: () -> Float = { 0f },
    actions: @Composable (RowScope.() -> Unit) = {},
    viewModel: AfinityTopAppBarViewModel = hiltViewModel(),
    isFetchingRandom: Boolean = false,
    isTopLevel: Boolean = false,
) {
    val connectionType by viewModel.connectionType.collectAsStateWithLifecycle()
    val connectivity by viewModel.connectivity.collectAsStateWithLifecycle()
    val isForcedOffline = connectivity == Connectivity.ForcedOffline
    val isRetrying by viewModel.isRetrying.collectAsStateWithLifecycle()
    val tvTopTabs = if (isTopLevel) LocalTvTopTabs.current else null

    AfinityTopBar(
        title = { if (tvTopTabs != null) TvTopTabsRow(tvTopTabs) else title() },
        navigationIcon =
            when {
                onMenuClick != null -> {
                    {
                        AfinityTopBarButton(
                            onClick = onMenuClick,
                            iconRes = R.drawable.ic_menu,
                            contentDescription = stringResource(R.string.cd_open_navigation_menu),
                        )
                    }
                }
                onBackClick != null || onHomeClick != null -> {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(TopBarLeadingGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onBackClick != null) {
                                AfinityBackButton(onClick = onBackClick)
                            }
                            if (onHomeClick != null) {
                                AfinityTopBarButton(
                                    onClick = onHomeClick,
                                    iconRes = R.drawable.ic_home,
                                    contentDescription = stringResource(R.string.cd_go_to_home),
                                )
                            }
                        }
                    }
                }
                else -> null
            },
        actions = {
            if (connectionType == ConnectionType.OFFLINE) {
                Row(
                    modifier =
                        Modifier.height(TopBarControlSize)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.3f))
                            .clickable(enabled = !isRetrying, role = Role.Button) {
                                if (isForcedOffline) viewModel.goOnline()
                                else viewModel.retryConnection()
                            }
                            .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_cloud_off),
                            contentDescription =
                                stringResource(
                                    if (isForcedOffline) R.string.cd_go_online
                                    else R.string.cd_retry_connection,
                                ),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text =
                            stringResource(
                                when {
                                    isRetrying -> R.string.connection_retrying
                                    isForcedOffline -> R.string.connection_go_online
                                    else -> R.string.connection_retry
                                },
                            ),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            val showDice = onRandomClick != null && connectionType != ConnectionType.OFFLINE
            if (onSearchClick != null || showDice) {
                Row(
                    modifier =
                        Modifier.height(48.dp).drawBehind {
                            val inset = PillTouchInset.toPx()
                            val pillHeight = size.height - 2 * inset
                            drawRoundRect(
                                color = PillColor,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - 2 * inset, pillHeight),
                                cornerRadius = CornerRadius(pillHeight / 2),
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onRandomClick != null && connectionType != ConnectionType.OFFLINE) {
                        IconButton(
                            onClick = onRandomClick,
                            enabled = !isFetchingRandom,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_dice5),
                                contentDescription = stringResource(R.string.cd_random_item),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (showDice && onSearchClick != null) {
                        Box(
                            modifier =
                                Modifier.height(20.dp)
                                    .width(1.dp)
                                    .background(Color.White.copy(alpha = 0.2f)),
                        )
                    }
                    if (onSearchClick != null) {
                        IconButton(onClick = onSearchClick, modifier = Modifier.size(48.dp)) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = stringResource(R.string.cd_search_icon),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp - PillTouchInset))
            }

            if (profile != null) {
                Box(
                    modifier =
                        Modifier.size(40.dp).graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        },
                ) {
                    IconButton(onClick = profile.onClick, modifier = Modifier.size(40.dp)) {
                        UserAvatar(
                            imageUrl = profile.imageUrl,
                            name = profile.name,
                            size = 40.dp,
                            containerColor = Color.Black.copy(alpha = 0.3f),
                            contentColor = Color.White,
                            contentDescription = stringResource(R.string.cd_profile_icon),
                        )
                    }

                    ConnectionIndicatorBadge(
                        connectionType = connectionType,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
                Spacer(modifier = Modifier.width(TopBarEdgeInset))
            }
            actions()
        },
        modifier = modifier,
        backgroundOpacity = backgroundOpacity,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfinityTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable (RowScope.() -> Unit) = {},
    backgroundOpacity: () -> Float = { 0f },
) {
    val fillColor = MaterialTheme.colorScheme.surface
    TopAppBar(
        title = title,
        navigationIcon = {
            if (navigationIcon != null) {
                Box(modifier = Modifier.padding(start = TopBarEdgeInset)) { navigationIcon() }
            }
        },
        actions = actions,
        expandedHeight = afinityTopAppBarHeight(),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = modifier.drawBehind { drawRect(fillColor.copy(alpha = backgroundOpacity())) },
    )
}

@Composable
fun AfinityTopBarButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier.size(TopBarControlSize)) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f), CircleShape)
                    .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun AfinityBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    AfinityTopBarButton(
        onClick = onClick,
        iconRes = R.drawable.ic_back,
        contentDescription = stringResource(R.string.cd_back),
        modifier = modifier,
    )
}

@Composable
fun AfinityTopAppBarTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    Text(
        text = text,
        modifier = modifier,
        style = afinityTopAppBarTitleStyle(),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

fun afinityTopAppBarHeight(): Dp = 48.dp

@Composable
private fun afinityTopAppBarTitleStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
