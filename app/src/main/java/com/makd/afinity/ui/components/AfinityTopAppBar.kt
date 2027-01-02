package com.makd.afinity.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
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
import com.makd.afinity.ui.theme.LocalExtraScreenInset
import com.makd.afinity.ui.tv.apps.LocalIsTvHomeScreen
import com.makd.afinity.ui.tv.apps.TvClock
import com.makd.afinity.ui.tv.apps.TvSystemButton
import com.makd.afinity.ui.tv.audio.LocalTvNowPlaying
import com.makd.afinity.ui.tv.audio.TvNowPlayingButton
import com.makd.afinity.ui.tv.components.tvActionContainerColor
import com.makd.afinity.ui.tv.components.tvActionContentColor
import com.makd.afinity.ui.tv.navigation.LocalTvProfileMenuHost
import com.makd.afinity.ui.tv.navigation.TvProfileMenu
import com.makd.afinity.ui.tv.weather.TvWeather
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.LocalTvTopBarFocus
import com.makd.afinity.ui.utils.tvFocusOuterRing
import com.makd.afinity.ui.utils.tvTopBarReturnTarget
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

    fun reconnect() {
        if (connectivity.value == Connectivity.ForcedOffline) goOnline() else retryConnection()
    }

    private fun retryConnection() {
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

    private fun goOnline() {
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

private val TopBarHeight = 48.dp
private val TvTopBarHeight = 72.dp
private val TvTopBarTitleInset = 16.dp
private val TvTopBarEndInset = 4.dp
private val TopBarEdgeInset = 12.dp
private val TopBarLeadingGap = 16.dp
internal val TvTopBarGap = 12.dp
internal val TvTopBarControlSize = 40.dp
private val TvTopBarIconSize = 20.dp
private val TvTopBarControlColor = Color.Black.copy(alpha = 0.3f)
private val TopBarIconSize = 24.dp

internal val TopBarControlSize = 40.dp
internal val TopBarControlColor = Color.Black.copy(alpha = 0.45f)

internal fun profileControlColor(isTelevision: Boolean): Color =
    if (isTelevision) TvTopBarControlColor else TopBarControlColor

private val PillTouchInset = (48.dp - TopBarControlSize) / 2
private const val PROFILE_BUTTON = "profile"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AfinityTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    onCalendarClick: (() -> Unit)? = null,
    profile: AppBarProfile? = null,
    onMenuClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onHomeClick: (() -> Unit)? = null,
    backgroundOpacity: () -> Float = { 0f },
    actions: @Composable (RowScope.() -> Unit) = {},
    viewModel: AfinityTopAppBarViewModel = hiltViewModel(),
    isTopLevel: Boolean = false,
) {
    val connectionType by viewModel.connectionType.collectAsStateWithLifecycle()
    val connectionPulse = rememberConnectionPulse(connectionType)
    val connectivity by viewModel.connectivity.collectAsStateWithLifecycle()
    val isForcedOffline = connectivity == Connectivity.ForcedOffline
    val isRetrying by viewModel.isRetrying.collectAsStateWithLifecycle()
    val tvTopTabs = if (isTopLevel) LocalTvTopTabs.current else null
    val isTelevision = LocalIsTelevision.current
    val controlSize = if (isTelevision) TvTopBarControlSize else TopBarControlSize
    val controlColor = profileControlColor(isTelevision)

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
            LocalTvNowPlaying.current?.let { nowPlaying ->
                TvNowPlayingButton(nowPlaying, isCompact = tvTopTabs != null)
                Spacer(modifier = Modifier.width(TvTopBarGap))
            }
            LocalTvTopBarActions.current?.content?.let { tvActions -> tvActions() }
            val showsTvControls = isTopLevel && LocalIsTvHomeScreen.current
            if (showsTvControls) {
                TvSystemButton()
                Spacer(modifier = Modifier.width(TvTopBarGap))
            }

            if (connectionType == ConnectionType.OFFLINE) {
                Row(
                    modifier =
                        Modifier.height(controlSize)
                            .clip(RoundedCornerShape(24.dp))
                            .background(controlColor)
                            .clickable(enabled = !isRetrying, role = Role.Button) {
                                viewModel.reconnect()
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

            val isOnline = connectionType != ConnectionType.OFFLINE
            val calendarClick = onCalendarClick.takeIf { isOnline }
            if (isTelevision) {
                if (calendarClick != null) {
                    AfinityTopBarButton(
                        onClick = calendarClick,
                        iconRes = R.drawable.ic_calendar,
                        contentDescription = stringResource(R.string.calendar_title),
                    )
                    Spacer(modifier = Modifier.width(TvTopBarGap))
                }
                if (onSearchClick != null) {
                    AfinityTopBarButton(
                        onClick = onSearchClick,
                        iconRes = R.drawable.ic_search,
                        contentDescription = stringResource(R.string.cd_search_icon),
                    )
                    Spacer(modifier = Modifier.width(TvTopBarGap))
                }
            } else if (onSearchClick != null || calendarClick != null) {
                Row(
                    modifier =
                        Modifier.height(48.dp).drawBehind {
                            val inset = PillTouchInset.toPx()
                            val pillHeight = size.height - 2 * inset
                            drawRoundRect(
                                color = controlColor,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - 2 * inset, pillHeight),
                                cornerRadius = CornerRadius(pillHeight / 2),
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (calendarClick != null) {
                        PillButton(
                            onClick = calendarClick,
                            iconRes = R.drawable.ic_calendar,
                            contentDescription = stringResource(R.string.calendar_title),
                        )
                    }
                    if (onSearchClick != null) {
                        if (calendarClick != null) PillDivider()
                        PillButton(
                            onClick = onSearchClick,
                            iconRes = R.drawable.ic_search,
                            contentDescription = stringResource(R.string.cd_search_icon),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp - PillTouchInset))
            }

            if (profile != null) {
                val switchMotion = LocalAccountSwitchMotion.current
                val profileInteraction = remember { MutableInteractionSource() }
                RingOnDotLanding(
                    motion = switchMotion,
                    pulse = connectionPulse,
                    color = connectionIndicatorColor(connectionType),
                )
                val avatar =
                    @Composable {
                        UserAvatar(
                            imageUrl = profile.imageUrl,
                            name = profile.name,
                            size = 40.dp,
                            modifier = switchMotion?.pictureLanding ?: Modifier,
                            containerColor = controlColor,
                            contentColor = Color.White,
                            contentDescription = stringResource(R.string.cd_profile_icon),
                        )
                    }
                Box(
                    modifier =
                        Modifier.size(40.dp)
                            .tvFocusOuterRing(profileInteraction, CircleShape)
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            },
                ) {
                    if (isTelevision) {
                        val menuHost = LocalTvProfileMenuHost.current
                        val topBarFocus = LocalTvTopBarFocus.current
                        var isMenuOpen by remember { mutableStateOf(false) }
                        Box(
                            modifier =
                                Modifier.tvTopBarReturnTarget(PROFILE_BUTTON)
                                    .clickable(
                                        interactionSource = profileInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = {
                                            topBarFocus?.onRowFocused(PROFILE_BUTTON)
                                            if (menuHost != null) {
                                                menuHost.use()
                                                isMenuOpen = true
                                            } else {
                                                profile.onClick()
                                            }
                                        },
                                    ),
                        ) {
                            avatar()
                        }
                        if (menuHost != null) {
                            TvProfileMenu(
                                host = menuHost,
                                expanded = isMenuOpen,
                                isOffline = connectionType == ConnectionType.OFFLINE,
                                onDismissRequest = { isMenuOpen = false },
                                onSettingsClick = profile.onClick,
                            )
                        }
                    } else {
                        IconButton(onClick = profile.onClick, modifier = Modifier.size(40.dp)) {
                            avatar()
                        }
                    }

                    ConnectionIndicatorBadge(
                        connectionType = connectionType,
                        pulse = connectionPulse,
                        modifier =
                            Modifier.align(Alignment.BottomEnd)
                                .then(switchMotion?.dotLanding ?: Modifier),
                    )
                }
                Spacer(modifier = Modifier.width(TopBarEdgeInset))
            }
            if (showsTvControls) {
                TvWeather(modifier = Modifier.padding(end = 12.dp))
                TvClock()
                Spacer(modifier = Modifier.width(TopBarEdgeInset))
            }
            actions()
        },
        modifier = modifier.connectionPulseHost(connectionPulse),
        backgroundOpacity = backgroundOpacity,
    )
}

@Composable
private fun PillButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(TopBarIconSize),
        )
    }
}

@Composable
private fun PillDivider() {
    Box(
        modifier = Modifier.height(20.dp).width(1.dp).background(Color.White.copy(alpha = 0.2f)),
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
    val barModifier =
        modifier
            .drawBehind { drawRect(fillColor.copy(alpha = backgroundOpacity())) }
            .padding(horizontal = LocalExtraScreenInset.current)
    if (LocalIsTelevision.current) {
        TvTopBar(title = title, actions = actions, modifier = barModifier)
        return
    }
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
        modifier = barModifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvTopBar(
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { isTraversalGroup = true }
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .height(TvTopBarHeight)
                .padding(start = TvTopBarTitleInset, end = TvTopBarEndInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f).padding(end = TvTopBarEndInset)) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                ProvideTextStyle(value = MaterialTheme.typography.titleLarge, content = title)
            }
        }
        CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { actions() }
    }
}

@Composable
fun AfinityTopBarButton(
    onClick: () -> Unit,
    @DrawableRes iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val isTelevision = LocalIsTelevision.current
    val icon =
        @Composable { tint: Color ->
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(if (isTelevision) TvTopBarIconSize else TopBarIconSize),
            )
        }
    if (isTelevision) {
        val interactionSource = remember { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        val topBarFocus = LocalTvTopBarFocus.current
        Box(
            modifier =
                modifier
                    .tvTopBarReturnTarget(contentDescription)
                    .size(TvTopBarControlSize)
                    .background(tvActionContainerColor(isFocused), CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            topBarFocus?.onRowFocused(contentDescription)
                            onClick()
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            icon(tvActionContentColor(isFocused))
        }
        return
    }
    IconButton(onClick = onClick, modifier = modifier.size(TopBarControlSize)) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(TopBarControlColor, CircleShape)
                    .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            icon(Color.White)
        }
    }
}

@Composable
fun AfinityBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (LocalIsTelevision.current) return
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

@Composable
@ReadOnlyComposable
fun afinityTopAppBarHeight(): Dp = if (LocalIsTelevision.current) TvTopBarHeight else TopBarHeight

@Composable
private fun afinityTopAppBarTitleStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
