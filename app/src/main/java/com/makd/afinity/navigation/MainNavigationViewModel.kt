package com.makd.afinity.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.cast.CastManager
import com.makd.afinity.data.manager.AccountSwitch
import com.makd.afinity.data.manager.AccountSwitchManager
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.PendingNavigationManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.manager.accountKey
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.JellyfinRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.livetv.LiveTvRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.watchlist.WatchlistRepository
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.player.music.MusicPlaybackManager
import com.makd.afinity.player.theme.ThemeMusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class MainNavigationViewModel
@Inject
constructor(
    private val appDataRepository: AppDataRepository,
    private val authRepository: AuthRepository,
    private val jellyfinRepository: JellyfinRepository,
    private val mediaRepository: MediaRepository,
    private val watchlistRepository: WatchlistRepository,
    private val jellyseerrRepository: JellyseerrRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    val audiobookshelfPlayer: AudiobookshelfPlayer,
    val audiobookshelfPlaybackManager: AudiobookshelfPlaybackManager,
    val musicPlaybackManager: MusicPlaybackManager,
    val themeMusicPlayer: ThemeMusicPlayer,
    val castManager: CastManager,
    private val liveTvRepository: LiveTvRepository,
    private val offlineModeManager: OfflineModeManager,
    private val sessionManager: SessionManager,
    private val preferencesRepository: PreferencesRepository,
    private val pendingNavigationManager: PendingNavigationManager,
    private val accountSwitchManager: AccountSwitchManager,
    serverRepository: ServerRepository,
) : ViewModel() {

    val accountSwitch = accountSwitchManager.current

    fun finishAccountSwitch(switch: AccountSwitch) = accountSwitchManager.finish(switch)

    val lastAccountKey =
        sessionManager.currentSession
            .filterNotNull()
            .map { accountKey(it.serverId, it.userId) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue =
                    sessionManager.currentSession.value?.let { accountKey(it.serverId, it.userId) },
            )

    val unsupportedServerVersion = serverRepository.unsupportedServerVersion

    val hasLiveTvAccess =
        liveTvRepository.hasLiveTvAccessFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false,
        )

    val pendingNavigationRoute = pendingNavigationManager.pendingRoute

    val sessionCleared = appDataRepository.sessionCleared

    suspend fun isOnboardingFirstRunDone(): Boolean =
        preferencesRepository.getOnboardingFirstRunDone()

    fun consumePendingNavigation() {
        pendingNavigationManager.consume()
    }

    val showRatings =
        preferencesRepository
            .getShowRatingsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showEpisodeCounts =
        preferencesRepository
            .getShowEpisodeCountsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showChapters =
        preferencesRepository
            .getShowChaptersFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val blurUnwatchedEpisodes =
        preferencesRepository
            .getBlurUnwatchedEpisodesFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val showAwards =
        preferencesRepository
            .getShowAwardsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val originalImages =
        preferencesRepository
            .getOriginalImagesFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val cardSize =
        preferencesRepository
            .getCardSizeFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = CardSize.DEFAULT,
            )

    val heroStyle =
        preferencesRepository
            .getHeroStyleFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = HeroStyle.FULL_BLEED,
            )

    val sideSheetEnabled =
        preferencesRepository
            .getSideSheetEnabledFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val navigationDrawerEnabled =
        preferencesRepository
            .getNavigationDrawerEnabledFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val drawerLibrariesMode =
        preferencesRepository
            .getDrawerLibrariesModeFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DrawerLibrariesMode.OFF,
            )

    val libraries = appDataRepository.libraries

    val serverName =
        sessionManager.currentSession
            .map { it?.server?.name }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null,
            )

    val isAdmin =
        sessionManager.currentSession
            .map { it?.isAdmin == true }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val appLoadingState =
        combine(
                appDataRepository.isInitialDataLoaded,
                appDataRepository.loadingProgress,
                appDataRepository.loadingPhase,
            ) { isLoaded, progress, phase ->
                AppLoadingState(
                    isLoading = !isLoaded,
                    loadingProgress = progress,
                    loadingPhase = phase,
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue =
                    AppLoadingState(
                        isLoading = !appDataRepository.isInitialDataLoaded.value,
                        loadingProgress = appDataRepository.loadingProgress.value,
                        loadingPhase = appDataRepository.loadingPhase.value,
                    ),
            )

    val favoritesCount =
        appDataRepository.favoritesCountFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0,
        )

    val watchlistCount =
        watchlistRepository.watchlistCountFlow
            .map { it ?: 0 }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0,
            )

    val isJellyseerrAuthenticated = jellyseerrRepository.isAuthenticated

    val isAudiobookshelfAuthenticated = audiobookshelfRepository.isAuthenticated

    init {
        observeAuthAndLoadData()
        refreshServerInfo()
    }

    private fun observeAuthAndLoadData() {
        viewModelScope.launch {
            val initialAuthState = authRepository.isAuthenticated.value

            if (initialAuthState) {
                loadAppData(skipOfflineCheck = false)
            }

            var previousAuthState = initialAuthState

            authRepository.isAuthenticated.collect { isAuthenticated ->
                if (isAuthenticated && !previousAuthState) {
                    Timber.d("Fresh login detected")
                    loadAppData(skipOfflineCheck = true)
                }

                previousAuthState = isAuthenticated
            }
        }
    }

    private fun refreshServerInfo() {
        viewModelScope.launch {
            sessionManager.currentSession.first { it != null }
            try {
                val isOffline = offlineModeManager.isCurrentlyOffline()
                if (isOffline || !sessionManager.isServerReachable.value) {
                    Timber.d(
                        "Device is offline or server unreachable, skipping server info refresh",
                    )
                    return@launch
                }

                jellyfinRepository.refreshServerInfo()
                Timber.d("Server info refreshed on app start")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh server info on app start")
            }
        }
    }

    private fun loadAppData(skipOfflineCheck: Boolean = false) {
        viewModelScope.launch {
            if (!sessionManager.isServerReachable.value) {
                Timber.d("Server unreachable (address resolution failed), starting in offline mode")
                appDataRepository.skipInitialDataLoad()
                return@launch
            }

            if (!skipOfflineCheck && offlineModeManager.isCurrentlyOffline()) {
                Timber.d("Device is offline, skipping initial data load")
                appDataRepository.skipInitialDataLoad()
                return@launch
            }

            val maxRetries = 3
            var currentAttempt = 0
            var success = false

            while (currentAttempt < maxRetries && !success) {
                try {
                    currentAttempt++
                    Timber.d(
                        "Attempting to load initial data (Attempt $currentAttempt/$maxRetries)",
                    )

                    appDataRepository.loadInitialData()
                    success = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to load app data on attempt $currentAttempt")

                    if (currentAttempt < maxRetries) {
                        kotlinx.coroutines.delay(currentAttempt.seconds)
                    }
                }
            }
            if (!success) {
                Timber.e("All $maxRetries attempts failed. Falling back to cached data.")
                appDataRepository.giveUpInitialDataLoad()
            }
        }
    }

    fun retry() {
        loadAppData()
    }

    suspend fun resolvePlayableItem(item: AfinityItem): AfinityItem? {
        return try {
            if (item is AfinityShow) {
                val episode = mediaRepository.getEpisodeToPlay(item.id)
                if (episode == null) {
                    Timber.w("No episode found to play for series: ${item.name}")
                }
                episode
            } else {
                item
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to resolve playable item for: ${item.name}")
            null
        }
    }
}

data class AppLoadingState(
    val isLoading: Boolean = false,
    val loadingProgress: Float = 0f,
    val loadingPhase: String = "",
    val error: String? = null,
)
