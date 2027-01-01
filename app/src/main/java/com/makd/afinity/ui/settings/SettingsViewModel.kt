package com.makd.afinity.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.history.PlayHistoryRecorder
import com.makd.afinity.data.history.sync.PlayHistorySync
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.HomeRow
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.auth.QuickConnectAuthorization
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.mdblist.MdbListUsage
import com.makd.afinity.data.models.media.AfinitySegmentType
import com.makd.afinity.data.models.player.AssRenderMode
import com.makd.afinity.data.models.player.MpvAudioOutput
import com.makd.afinity.data.models.player.MpvHdrOutput
import com.makd.afinity.data.models.player.MpvHwDec
import com.makd.afinity.data.models.player.MpvToneMapping
import com.makd.afinity.data.models.player.MpvVideoOutput
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.data.models.player.SkipMode
import com.makd.afinity.data.models.player.SurroundPassthrough
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.data.models.subtitles.DeviceSubtitleStats
import com.makd.afinity.data.models.user.User
import com.makd.afinity.data.network.LastFmApiService
import com.makd.afinity.data.network.ListenBrainzApiService
import com.makd.afinity.data.network.MdbListApiService
import com.makd.afinity.data.network.OmdbApiService
import com.makd.afinity.data.network.TmdbApiService
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.DeletedItemsRepository
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.repository.admin.ServerAdminRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsDownloadRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.home.HomeLayoutPreferencesRepository
import com.makd.afinity.data.repository.lastfm.LastFmRepository
import com.makd.afinity.data.repository.lastfm.PopularitySource
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.subtitles.DeviceSubtitleStore
import com.makd.afinity.data.repository.subtitles.SubtitleScope
import com.makd.afinity.player.audiobookshelf.AudiobookPlayerSettings
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import com.makd.afinity.player.audiobookshelf.BedtimeTimerSettings
import com.makd.afinity.player.common.TrackSelection
import com.makd.afinity.ui.settings.servers.ServerWithUserCount
import com.makd.afinity.util.NetworkConnectivityMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.PluginStatus
import org.jellyfin.sdk.model.api.TaskState
import retrofit2.HttpException
import timber.log.Timber

@HiltViewModel
class SettingsViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val appDataRepository: AppDataRepository,
    private val homeLayoutPreferencesRepository: HomeLayoutPreferencesRepository,
    private val serverRepository: ServerRepository,
    private val sessionManager: SessionManager,
    private val offlineModeManager: OfflineModeManager,
    private val networkConnectivityMonitor: NetworkConnectivityMonitor,
    private val jellyseerrRepository: JellyseerrRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    private val tmdbApiService: TmdbApiService,
    private val mdbListApiService: MdbListApiService,
    private val omdbApiService: OmdbApiService,
    private val lastFmApiService: LastFmApiService,
    private val listenBrainzApiService: ListenBrainzApiService,
    private val lastFmRepository: LastFmRepository,
    private val downloadRepository: DownloadRepository,
    private val absDownloadRepository: AbsDownloadRepository,
    private val adminRepository: ServerAdminRepository,
    private val absAdminRepository: AbsAdminRepository,
    private val deviceSubtitleStore: DeviceSubtitleStore,
    private val deletedItemsRepository: DeletedItemsRepository,
    private val audiobookPlayerSettings: AudiobookPlayerSettings,
    private val playHistoryRecorder: PlayHistoryRecorder,
    private val playHistorySync: PlayHistorySync,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val bedtimeTimer: StateFlow<BedtimeTimerSettings> = audiobookPlayerSettings.bedtime

    val controlPanelStatus: StateFlow<ControlPanelStatus> =
        combine(
                adminRepository.systemInfo,
                adminRepository.plugins,
                adminRepository.scheduledTasks,
            ) { systemInfo, plugins, tasks ->
                val restartingPlugins =
                    (plugins
                            ?.getOrNull()
                            .orEmpty()
                            .filter { it.status == PluginStatus.RESTART }
                            .map { it.name } +
                            systemInfo?.getOrNull()?.completedInstallations.orEmpty().mapNotNull {
                                it.name
                            })
                        .distinct()
                val hasConfigRestart = systemInfo?.getOrNull()?.hasPendingRestart == true
                ControlPanelStatus(
                    restartRequired = hasConfigRestart || restartingPlugins.isNotEmpty(),
                    restartingPluginNames = restartingPlugins,
                    hasPendingConfigRestart = hasConfigRestart,
                    runningTask =
                        tasks
                            ?.getOrNull()
                            .orEmpty()
                            .firstOrNull { it.state != TaskState.IDLE }
                            ?.name,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ControlPanelStatus())

    val hasOfflineMedia: StateFlow<Boolean> =
        combine(
                downloadRepository.getCompletedDownloadsFlow(),
                absDownloadRepository.getCompletedDownloadsFlow(),
            ) { jellyfinDownloads, absDownloads ->
                jellyfinDownloads.isNotEmpty() || absDownloads.isNotEmpty()
            }
            .catch { e ->
                Timber.e(e, "Failed to observe offline media availability")
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _combineLibrarySections = MutableStateFlow(false)
    val combineLibrarySections: StateFlow<Boolean> = _combineLibrarySections.asStateFlow()

    private val _homeSortByDateAdded = MutableStateFlow(true)
    val homeSortByDateAdded: StateFlow<Boolean> = _homeSortByDateAdded.asStateFlow()

    val latestRowsVisible: StateFlow<Boolean> =
        homeLayoutPreferencesRepository.hiddenRows
            .map { hidden -> HomeRow.LATEST_MOVIES !in hidden || HomeRow.LATEST_TV !in hidden }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val nextUpRowVisible: StateFlow<Boolean> =
        homeLayoutPreferencesRepository.hiddenRows
            .map { hidden -> HomeRow.NEXT_UP !in hidden }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val mergeContinueWatchingNextUp: StateFlow<Boolean> =
        preferencesRepository
            .getMergeContinueWatchingNextUpFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val nextUpMaxDays: StateFlow<Int> =
        preferencesRepository
            .getNextUpMaxDaysFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0,
            )

    val navigationDrawerEnabled: StateFlow<Boolean> =
        preferencesRepository
            .getNavigationDrawerEnabledFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val sideSheetEnabled: StateFlow<Boolean> =
        preferencesRepository
            .getSideSheetEnabledFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val drawerLibrariesMode: StateFlow<DrawerLibrariesMode> =
        preferencesRepository
            .getDrawerLibrariesModeFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DrawerLibrariesMode.OFF,
            )

    val episodeLayout: StateFlow<EpisodeLayout> =
        preferencesRepository
            .getEpisodeLayoutFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = EpisodeLayout.HORIZONTAL,
            )

    val detailLayout: StateFlow<DetailLayout> =
        preferencesRepository
            .getDetailLayoutFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DetailLayout.CLASSIC,
            )

    val favoritesLayout: StateFlow<FavoritesLayout> =
        preferencesRepository
            .getFavoritesLayoutFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = FavoritesLayout.ROWS,
            )

    val cardSize: StateFlow<CardSize> =
        preferencesRepository
            .getCardSizeFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = CardSize.DEFAULT,
            )

    val heroStyle: StateFlow<HeroStyle> =
        preferencesRepository
            .getHeroStyleFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = HeroStyle.FULL_BLEED,
            )

    private val _manualOfflineMode = MutableStateFlow(false)
    val manualOfflineMode: StateFlow<Boolean> = _manualOfflineMode.asStateFlow()

    private val _isNetworkAvailable = MutableStateFlow(true)
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    val effectiveOfflineMode: StateFlow<Boolean> =
        combine(_manualOfflineMode, _isNetworkAvailable) { manual, networkAvailable ->
                manual || !networkAvailable
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isAudiobookshelfAdmin: StateFlow<Boolean> =
        combine(
                audiobookshelfRepository.isAuthenticated,
                audiobookshelfRepository.currentAccount,
            ) { authenticated, account ->
                authenticated && account?.isAdmin == true
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _audiobookshelfCheckFailed = MutableStateFlow(false)

    val canOpenAudiobookshelfPanel: StateFlow<Boolean> =
        combine(
                audiobookshelfRepository.isReachable,
                _audiobookshelfCheckFailed,
                _manualOfflineMode,
                _isNetworkAvailable,
            ) { reachable, checkFailed, manualOffline, networkAvailable ->
                reachable && !checkFailed && !manualOffline && networkAvailable
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val audiobookshelfRunningTask: StateFlow<AbsTask?> =
        absAdminRepository.tasks
            .map { tasks ->
                tasks
                    ?.getOrNull()
                    .orEmpty()
                    .filter { !it.isFinished }
                    .maxByOrNull {
                        it.startedAt ?: 0L
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var audiobookshelfAccountJob: Job? = null

    fun refreshAudiobookshelfAccount() {
        audiobookshelfAccountJob?.cancel()
        if (!audiobookshelfRepository.isAuthenticated.value) return
        audiobookshelfAccountJob = viewModelScope.launch {
            _audiobookshelfCheckFailed.value =
                audiobookshelfRepository.refreshCurrentAccount().isFailure
        }
    }

    val connectionType = offlineModeManager.connectionType

    val connectivity = offlineModeManager.connectivity

    val isJellyseerrAuthenticated: StateFlow<Boolean> =
        jellyseerrRepository.isAuthenticated.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            false,
        )

    val isAudiobookshelfAuthenticated: StateFlow<Boolean> =
        audiobookshelfRepository.isAuthenticated.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            false,
        )

    private val _tmdbApiKey = MutableStateFlow("")
    val tmdbApiKey: StateFlow<String> = _tmdbApiKey.asStateFlow()

    private val _mdbListApiKey = MutableStateFlow("")
    val mdbListApiKey = _mdbListApiKey.asStateFlow()

    private val _omdbApiKey = MutableStateFlow("")
    val omdbApiKey: StateFlow<String> = _omdbApiKey.asStateFlow()

    private val _lastFmApiKey = MutableStateFlow("")
    val lastFmApiKey: StateFlow<String> = _lastFmApiKey.asStateFlow()

    private val _listenBrainzToken = MutableStateFlow("")
    val listenBrainzToken: StateFlow<String> = _listenBrainzToken.asStateFlow()

    private val _refusedPopularityKeys = MutableStateFlow<Set<PopularitySource>>(emptySet())
    val refusedPopularityKeys: StateFlow<Set<PopularitySource>> =
        _refusedPopularityKeys.asStateFlow()

    val appFont: StateFlow<String> =
        preferencesRepository
            .getAppFontFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = "DEFAULT",
            )

    val showRatings: StateFlow<Boolean> =
        preferencesRepository
            .getShowRatingsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showEpisodeCounts: StateFlow<Boolean> =
        preferencesRepository
            .getShowEpisodeCountsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showChapters: StateFlow<Boolean> =
        preferencesRepository
            .getShowChaptersFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val blurUnwatchedEpisodes: StateFlow<Boolean> =
        preferencesRepository
            .getBlurUnwatchedEpisodesFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val lastFmPopularSort: StateFlow<Boolean> =
        preferencesRepository
            .getLastFmPopularSortFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showCuratedLists: StateFlow<Boolean> =
        preferencesRepository
            .getShowCuratedListsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val showAwards: StateFlow<Boolean> =
        preferencesRepository
            .getShowAwardsFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    val originalImages: StateFlow<Boolean> =
        preferencesRepository
            .getOriginalImagesFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val themeMusicEnabled: StateFlow<Boolean> =
        preferencesRepository
            .getThemeMusicEnabledFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    val themeMusicVolume: StateFlow<Int> =
        preferencesRepository
            .getThemeMusicVolumeFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 50,
            )

    val themeMusicOnMobileData: StateFlow<Boolean> =
        preferencesRepository
            .getThemeMusicOnMobileDataFlow()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val wikidataEnabled: StateFlow<Boolean> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) flowOf(false)
                else
                    preferencesRepository.getWikidataEnabledFlow(
                        session.serverId,
                        session.userId.toString(),
                    )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val subtitleDbEnabled: StateFlow<Boolean> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) flowOf(false)
                else
                    preferencesRepository.getSubtitleDbEnabledFlow(
                        session.serverId,
                        session.userId.toString(),
                    )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false,
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val deviceSubtitleStats: StateFlow<DeviceSubtitleStats> =
        combine(sessionManager.currentSession, deviceSubtitleStore.changes) { session, _ ->
                session?.let { SubtitleScope(it.serverId, it.userId) }
            }
            .mapLatest { scope ->
                if (scope == null) return@mapLatest DeviceSubtitleStats(0, 0L)
                try {
                    deviceSubtitleStore.prune(scope, deletedItemsRepository.deletedIds())
                    deviceSubtitleStore.stats(scope)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to read device subtitle stats")
                    DeviceSubtitleStats(0, 0L)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = DeviceSubtitleStats(0, 0L),
            )

    fun setSubtitleDbEnabled(enabled: Boolean) {
        val session = sessionManager.currentSession.value ?: return
        viewModelScope.launch {
            preferencesRepository.setSubtitleDbEnabled(
                session.serverId,
                session.userId.toString(),
                enabled,
            )
        }
    }

    fun removeAllDeviceSubtitles() {
        val session = sessionManager.currentSession.value ?: return
        viewModelScope.launch {
            try {
                deviceSubtitleStore.removeAll(SubtitleScope(session.serverId, session.userId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to remove device subtitles")
            }
        }
    }

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            combine(
                    authRepository.currentUser,
                    appDataRepository.userProfileImageUrl,
                    serverRepository.currentServer,
                ) { user, profileImageUrl, server ->
                    Triple(user, profileImageUrl, server)
                }
                .collect { (user, profileImageUrl, server) ->
                    val tmdbKey =
                        if (user != null && server != null) {
                            securePreferencesRepository.getTmdbApiKey(server.id, user.id.toString())
                                ?: ""
                        } else ""

                    val mdbListKey =
                        if (user != null && server != null) {
                            securePreferencesRepository.getMdbListApiKey(
                                server.id,
                                user.id.toString(),
                            ) ?: ""
                        } else ""

                    val omdbKey =
                        if (user != null && server != null) {
                            securePreferencesRepository.getOmdbApiKey(
                                server.id,
                                user.id.toString(),
                            ) ?: ""
                        } else ""

                    val lastFmKey =
                        if (user != null && server != null) {
                            securePreferencesRepository.getLastFmApiKey(
                                server.id,
                                user.id.toString(),
                            ) ?: ""
                        } else ""

                    val listenBrainzToken =
                        if (user != null && server != null) {
                            securePreferencesRepository.getListenBrainzToken(
                                server.id,
                                user.id.toString(),
                            ) ?: ""
                        } else ""

                    _uiState.value =
                        _uiState.value.copy(
                            currentUser = user,
                            userProfileImageUrl = profileImageUrl,
                            serverName = server?.name,
                            serverId = server?.id,
                            serverVersion = server?.version,
                            serverUrl = serverRepository.getBaseUrl().ifEmpty { null },
                            activeServer =
                                server?.let { s ->
                                    ServerWithUserCount(
                                        server = s,
                                        userCount = 0,
                                        isActiveServer = true,
                                    )
                                },
                            isAdmin = user?.isAdmin == true,
                            isLoading = false,
                        )
                    _tmdbApiKey.value = tmdbKey
                    _mdbListApiKey.value = mdbListKey
                    _omdbApiKey.value = omdbKey
                    _lastFmApiKey.value = lastFmKey
                    _listenBrainzToken.value = listenBrainzToken
                    reloadRefusedPopularityKeys()

                    Timber.d(
                        "SettingsViewModel - Updated uiState: user=${user?.name}, server=${server?.name}",
                    )
                }
        }

        viewModelScope.launch {
            lastFmRepository.keyStatusVersion.collect { _ -> reloadRefusedPopularityKeys() }
        }

        viewModelScope.launch {
            preferencesRepository.getCombineLibrarySectionsFlow().collect { combine ->
                _combineLibrarySections.value = combine
            }
        }

        viewModelScope.launch {
            preferencesRepository.getHomeSortByDateAddedFlow().collect { sortByDateAdded ->
                _homeSortByDateAdded.value = sortByDateAdded
            }
        }

        viewModelScope.launch {
            preferencesRepository.getThemeModeFlow().collect {
                _uiState.value = _uiState.value.copy(themeMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getDynamicColorsFlow().collect {
                _uiState.value = _uiState.value.copy(dynamicColors = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getAutoPlayFlow().collect {
                _uiState.value = _uiState.value.copy(autoPlay = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSkipIntroModeFlow().collect {
                _uiState.value = _uiState.value.copy(skipIntroMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSkipOutroModeFlow().collect {
                _uiState.value = _uiState.value.copy(skipOutroMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSegmentSkipModeFlow(AfinitySegmentType.RECAP).collect {
                _uiState.value = _uiState.value.copy(skipRecapMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSegmentSkipModeFlow(AfinitySegmentType.PREVIEW).collect {
                _uiState.value = _uiState.value.copy(skipPreviewMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSegmentSkipModeFlow(AfinitySegmentType.COMMERCIAL).collect {
                _uiState.value = _uiState.value.copy(skipCommercialMode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.useExoPlayer.collect {
                _uiState.value = _uiState.value.copy(useExoPlayer = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPipGestureEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(pipGestureEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPipBackgroundPlayFlow().collect {
                _uiState.value = _uiState.value.copy(pipBackgroundPlay = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getOfflineModeFlow().collect { _manualOfflineMode.value = it }
        }

        viewModelScope.launch {
            networkConnectivityMonitor.isNetworkAvailable.collect { isAvailable ->
                _isNetworkAvailable.value = isAvailable
                Timber.d("Network availability changed: $isAvailable")
            }
        }

        viewModelScope.launch {
            preferencesRepository.getLogoAutoHideFlow().collect {
                _uiState.value = _uiState.value.copy(logoAutoHide = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPauseScreenEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(pauseScreenEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPauseScreenDelaySecondsFlow().collect {
                _uiState.value = _uiState.value.copy(pauseScreenDelaySeconds = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSeekBackStepFlow().collect {
                _uiState.value = _uiState.value.copy(seekBackStep = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSeekForwardStepFlow().collect {
                _uiState.value = _uiState.value.copy(seekForwardStep = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getChapterSkipGestureFlow().collect {
                _uiState.value = _uiState.value.copy(chapterSkipGesture = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSwapGestureIndicatorsFlow().collect {
                _uiState.value = _uiState.value.copy(swapGestureIndicators = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSeekGestureEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(seekGestureEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getBrightnessGestureEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(brightnessGestureEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getVolumeGestureEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(volumeGestureEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getHoldSpeedGestureEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(holdSpeedGestureEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getDefaultVideoZoomModeFlow().collect { mode ->
                _uiState.value = _uiState.value.copy(defaultVideoZoomMode = mode)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvHwDecFlow().collect { hwDec ->
                _uiState.value = _uiState.value.copy(mpvHwDec = hwDec)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvVideoOutputFlow().collect { vo ->
                _uiState.value = _uiState.value.copy(mpvVideoOutput = vo)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvAudioOutputFlow().collect { ao ->
                _uiState.value = _uiState.value.copy(mpvAudioOutput = ao)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvHdrOutputFlow().collect { hdrOutput ->
                _uiState.value = _uiState.value.copy(mpvHdrOutput = hdrOutput)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getAssRenderModeFlow().collect { mode ->
                _uiState.value = _uiState.value.copy(assRenderMode = mode)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSurroundPassthroughFlow().collect { mode ->
                _uiState.value = _uiState.value.copy(surroundPassthrough = mode)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvToneMappingFlow().collect { toneMapping ->
                _uiState.value = _uiState.value.copy(mpvToneMapping = toneMapping)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMpvHdrPeakDetectionFlow().collect { enabled ->
                _uiState.value = _uiState.value.copy(mpvHdrPeakDetection = enabled)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPreferredAudioLanguageFlow().collect { lang ->
                _uiState.value = _uiState.value.copy(preferredAudioLanguage = lang)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getPreferredSubtitleLanguageFlow().collect { lang ->
                _uiState.value = _uiState.value.copy(preferredSubtitleLanguage = lang)
            }
        }

        viewModelScope.launch {
            combine(
                    preferencesRepository.getSubtitleModeOverrideFlow(),
                    sessionManager.currentSession,
                ) { override, session ->
                    override to
                        TrackSelection.resolveSubtitleMode(
                            override = override,
                            serverMode = session?.userConfiguration?.subtitleMode,
                        )
                }
                .collect { (override, effectiveMode) ->
                    _uiState.value =
                        _uiState.value.copy(
                            subtitleModeOverride = override,
                            sdhPreferenceApplies =
                                TrackSelection.usesHearingImpairedPreference(effectiveMode),
                        )
                }
        }

        viewModelScope.launch {
            preferencesRepository.getPreferSdhSubtitlesFlow().collect { enabled ->
                _uiState.value = _uiState.value.copy(preferSdhSubtitles = enabled)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getCastHevcEnabledFlow().collect {
                _uiState.value = _uiState.value.copy(castHevcEnabled = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getCastMaxBitrateFlow().collect {
                _uiState.value = _uiState.value.copy(castMaxBitrate = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getBufferSizeMbFlow().collect {
                _uiState.value = _uiState.value.copy(bufferSizeMb = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getVideoQualityWifiFlow().collect {
                _uiState.value = _uiState.value.copy(videoQualityWifi = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getVideoQualityCellularFlow().collect {
                _uiState.value = _uiState.value.copy(videoQualityCellular = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getTranscodeMaxAudioChannelsFlow().collect {
                _uiState.value = _uiState.value.copy(transcodeMaxAudioChannels = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getAllowHdrPassthroughFlow().collect {
                _uiState.value = _uiState.value.copy(allowHdrPassthrough = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMusicQualityWifiFlow().collect {
                _uiState.value = _uiState.value.copy(musicQualityWifi = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMusicQualityCellularFlow().collect {
                _uiState.value = _uiState.value.copy(musicQualityCellular = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getNeverTranscodeFlow().collect {
                _uiState.value = _uiState.value.copy(neverTranscode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMusicNeverTranscodeFlow().collect {
                _uiState.value = _uiState.value.copy(musicNeverTranscode = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getRememberPlayHistoryFlow().collect {
                _uiState.value = _uiState.value.copy(rememberPlayHistory = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getSyncPlayHistoryFlow().collect {
                _uiState.value = _uiState.value.copy(syncPlayHistory = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getMusicSwipeToSkipFlow().collect {
                _uiState.value = _uiState.value.copy(musicSwipeToSkip = it)
            }
        }

        viewModelScope.launch {
            preferencesRepository.getAbsSwipeToSkipFlow().collect {
                _uiState.value = _uiState.value.copy(absSwipeToSkip = it)
            }
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            try {
                preferencesRepository.setThemeMode(mode)
                Timber.d("Theme mode set to: $mode")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set theme mode")
            }
        }
    }

    fun toggleDynamicColors(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setDynamicColors(enabled)
                Timber.d("Dynamic colors set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle dynamic colors")
            }
        }
    }

    fun toggleCombineLibrarySections(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCombineLibrarySections(enabled) }
    }

    fun toggleHomeSortByDateAdded(sortByDateAdded: Boolean) {
        viewModelScope.launch { preferencesRepository.setHomeSortByDateAdded(sortByDateAdded) }
    }

    fun toggleMergeContinueWatchingNextUp(merge: Boolean) {
        viewModelScope.launch { preferencesRepository.setMergeContinueWatchingNextUp(merge) }
    }

    fun setNextUpMaxDays(days: Int) {
        viewModelScope.launch { preferencesRepository.setNextUpMaxDays(days) }
    }

    fun toggleNavigationDrawer(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNavigationDrawerEnabled(enabled) }
    }

    fun setDrawerLibrariesMode(mode: DrawerLibrariesMode) {
        viewModelScope.launch { preferencesRepository.setDrawerLibrariesMode(mode) }
    }

    fun toggleSideSheet(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSideSheetEnabled(enabled) }
    }

    fun toggleAutoPlay(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setAutoPlay(enabled)
                Timber.d("Auto-play set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle auto-play")
            }
        }
    }

    fun togglePipGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPipGestureEnabled(enabled)
                Timber.d("PIP gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle PIP gesture")
            }
        }
    }

    fun togglePipBackgroundPlay(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPipBackgroundPlay(enabled)
                Timber.d("PIP background play set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle PIP background play")
            }
        }
    }

    fun toggleUseExoPlayer(enabled: Boolean) {
        viewModelScope.launch {
            try {
                val currentSubtitlePrefs = preferencesRepository.getSubtitlePreferences()

                val updatedPrefs =
                    when {
                        enabled &&
                            currentSubtitlePrefs.outlineStyle ==
                                com.makd.afinity.data.models.player.SubtitleOutlineStyle
                                    .BACKGROUND_BOX -> {
                            Timber.d("Switching to ExoPlayer: Resetting BACKGROUND_BOX to NONE")
                            currentSubtitlePrefs.copy(
                                outlineStyle =
                                    com.makd.afinity.data.models.player.SubtitleOutlineStyle.NONE,
                                outlineSize = 0f,
                            )
                        }

                        !enabled &&
                            (currentSubtitlePrefs.outlineStyle ==
                                com.makd.afinity.data.models.player.SubtitleOutlineStyle.RAISED ||
                                currentSubtitlePrefs.outlineStyle ==
                                    com.makd.afinity.data.models.player.SubtitleOutlineStyle
                                        .DEPRESSED) -> {
                            Timber.d(
                                "Switching to MPV: Resetting ${currentSubtitlePrefs.outlineStyle} to NONE",
                            )
                            currentSubtitlePrefs.copy(
                                outlineStyle =
                                    com.makd.afinity.data.models.player.SubtitleOutlineStyle.NONE,
                            )
                        }

                        else -> null
                    }

                updatedPrefs?.let { preferencesRepository.setSubtitlePreferences(it) }

                preferencesRepository.setUseExoPlayer(enabled)
                Timber.d("Use ExoPlayer set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle use exoplayer")
            }
        }
    }

    fun setSkipIntroMode(mode: SkipMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSkipIntroMode(mode)
                Timber.d("Skip intro mode set to: ${mode.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set skip intro mode")
            }
        }
    }

    fun setSkipOutroMode(mode: SkipMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSkipOutroMode(mode)
                Timber.d("Skip outro mode set to: ${mode.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set skip outro mode")
            }
        }
    }

    fun setSegmentSkipMode(type: AfinitySegmentType, mode: SkipMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSegmentSkipMode(type, mode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set skip mode for $type")
            }
        }
    }

    fun toggleOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setOfflineMode(enabled)
                Timber.d("Offline mode set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle offline mode")
            }
        }
    }

    fun toggleLogoAutoHide(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setLogoAutoHide(enabled)
                Timber.d("Logo auto-hide set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle logo auto-hide")
            }
        }
    }

    fun togglePauseScreen(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPauseScreenEnabled(enabled)
                Timber.d("Pause screen set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle pause screen")
            }
        }
    }

    fun setSeekBackStep(step: SeekStep) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSeekBackStep(step)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set seek back step")
            }
        }
    }

    fun setSeekForwardStep(step: SeekStep) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSeekForwardStep(step)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set seek forward step")
            }
        }
    }

    fun setPauseScreenDelaySeconds(seconds: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPauseScreenDelaySeconds(seconds)
                Timber.d("Pause screen delay set to: ${seconds}s")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set pause screen delay")
            }
        }
    }

    fun toggleChapterSkipGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setChapterSkipGesture(enabled)
                Timber.d("Chapter skip gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle chapter skip gesture")
            }
        }
    }

    fun toggleSwapGestureIndicators(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSwapGestureIndicators(enabled)
                Timber.d("Swap gesture indicators set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle swap gesture indicators")
            }
        }
    }

    fun toggleSeekGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSeekGestureEnabled(enabled)
                Timber.d("Seek gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle seek gesture")
            }
        }
    }

    fun toggleBrightnessGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setBrightnessGestureEnabled(enabled)
                Timber.d("Brightness gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle brightness gesture")
            }
        }
    }

    fun toggleVolumeGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setVolumeGestureEnabled(enabled)
                Timber.d("Volume gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle volume gesture")
            }
        }
    }

    fun toggleHoldSpeedGesture(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setHoldSpeedGestureEnabled(enabled)
                Timber.d("Hold speed gesture set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle hold speed gesture")
            }
        }
    }

    fun setDefaultVideoZoomMode(mode: VideoZoomMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setDefaultVideoZoomMode(mode)
                Timber.d("Default video zoom mode set to: ${mode.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set default video zoom mode")
            }
        }
    }

    fun setMpvHdrOutput(hdrOutput: MpvHdrOutput) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvHdrOutput(hdrOutput)
                Timber.d("MPV HDR output set to: ${hdrOutput.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV HDR output")
            }
        }
    }

    fun setAssRenderMode(mode: AssRenderMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setAssRenderMode(mode)
                Timber.d("ASS render mode set to: ${mode.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set ASS render mode")
            }
        }
    }

    fun setSurroundPassthrough(mode: SurroundPassthrough) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSurroundPassthrough(mode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set surround passthrough")
            }
        }
    }

    fun setMpvToneMapping(toneMapping: MpvToneMapping) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvToneMapping(toneMapping)
                Timber.d("MPV tone mapping set to: ${toneMapping.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV tone mapping")
            }
        }
    }

    fun setMpvHdrPeakDetection(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvHdrPeakDetection(enabled)
                Timber.d("MPV HDR peak detection set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV HDR peak detection")
            }
        }
    }

    fun setMpvHwDec(hwDec: MpvHwDec) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvHwDec(hwDec)
                Timber.d("MPV hardware decoding set to: ${hwDec.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV hardware decoding")
            }
        }
    }

    fun setMpvVideoOutput(videoOutput: MpvVideoOutput) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvVideoOutput(videoOutput)
                Timber.d("MPV video output set to: ${videoOutput.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV video output")
            }
        }
    }

    fun setMpvAudioOutput(audioOutput: MpvAudioOutput) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMpvAudioOutput(audioOutput)
                Timber.d("MPV audio output set to: ${audioOutput.value}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set MPV audio output")
            }
        }
    }

    fun setPreferredAudioLanguage(language: String) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPreferredAudioLanguage(language)
                Timber.d("Preferred audio language set to: $language")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set preferred audio language")
            }
        }
    }

    fun setPreferredSubtitleLanguage(language: String) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPreferredSubtitleLanguage(language)
                Timber.d("Preferred subtitle language set to: $language")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set preferred subtitle language")
            }
        }
    }

    fun togglePreferSdhSubtitles(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setPreferSdhSubtitles(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set SDH subtitle preference")
            }
        }
    }

    fun setSubtitleModeOverride(mode: String) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSubtitleModeOverride(mode)
                Timber.d("Subtitle mode override set to: $mode")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set subtitle mode override")
            }
        }
    }

    fun setCastHevcEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setCastHevcEnabled(enabled)
                Timber.d("Cast HEVC set to: $enabled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set cast HEVC")
            }
        }
    }

    fun setCastMaxBitrate(bitrate: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setCastMaxBitrate(bitrate)
                Timber.d("Cast max bitrate set to: $bitrate")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set cast max bitrate")
            }
        }
    }

    fun setVideoQualityWifi(bitrate: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setVideoQualityWifi(bitrate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set Wi-Fi video quality")
            }
        }
    }

    fun setVideoQualityCellular(bitrate: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setVideoQualityCellular(bitrate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set cellular video quality")
            }
        }
    }

    fun setTranscodeMaxAudioChannels(channels: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setTranscodeMaxAudioChannels(channels)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set transcode audio channels")
            }
        }
    }

    fun setMusicQualityWifi(bitrate: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMusicQualityWifi(bitrate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set Wi-Fi music quality")
            }
        }
    }

    fun setMusicQualityCellular(bitrate: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMusicQualityCellular(bitrate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set cellular music quality")
            }
        }
    }

    fun setNeverTranscode(never: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setNeverTranscode(never)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set never transcode")
            }
        }
    }

    fun setMusicNeverTranscode(never: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMusicNeverTranscode(never)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set music never transcode")
            }
        }
    }

    fun setRememberPlayHistory(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setRememberPlayHistory(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set remember play history")
            }
        }
    }

    fun setSyncPlayHistory(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSyncPlayHistory(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set sync play history")
            }
        }
    }

    fun clearPlayHistory() {
        val session = sessionManager.currentSession.value ?: return
        viewModelScope.launch {
            try {
                playHistoryRecorder.clear(session.serverId, session.userId)
                playHistorySync.clearRemote()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to clear play history")
            }
        }
    }

    fun toggleMusicSwipeToSkip(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMusicSwipeToSkip(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle music swipe to skip")
            }
        }
    }

    fun toggleLastFmPopularSort(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setLastFmPopularSort(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle Last.fm popular sort")
            }
        }
    }

    fun setBedtimeTimerEnabled(enabled: Boolean) {
        audiobookPlayerSettings.updateBedtime { it.copy(enabled = enabled) }
    }

    fun setBedtimeStart(minutes: Int) {
        audiobookPlayerSettings.updateBedtime { it.copy(startMinutes = minutes) }
    }

    fun setBedtimeEnd(minutes: Int) {
        audiobookPlayerSettings.updateBedtime { it.copy(endMinutes = minutes) }
    }

    fun setBedtimeLength(minutes: Int) {
        audiobookPlayerSettings.updateBedtime { it.copy(lengthMinutes = minutes) }
    }

    fun setBedtimeRewind(enabled: Boolean) {
        audiobookPlayerSettings.updateBedtime { it.copy(rewind = enabled) }
    }

    fun toggleAbsSwipeToSkip(enabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setAbsSwipeToSkip(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to toggle audiobook swipe to skip")
            }
        }
    }

    fun setAllowHdrPassthrough(allow: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setAllowHdrPassthrough(allow)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set HDR passthrough")
            }
        }
    }

    fun setBufferSizeMb(sizeMb: Int) {
        viewModelScope.launch {
            try {
                preferencesRepository.setBufferSizeMb(sizeMb)
                Timber.d("Buffer size set to: ${sizeMb}MB")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set buffer size")
            }
        }
    }

    fun setEpisodeLayout(layout: EpisodeLayout) {
        viewModelScope.launch {
            try {
                preferencesRepository.setEpisodeLayout(layout)
                Timber.d("Episode layout set to: ${layout.getDisplayName()}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set episode layout")
            }
        }
    }

    fun setDetailLayout(layout: DetailLayout) {
        viewModelScope.launch {
            try {
                preferencesRepository.setDetailLayout(layout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set detail layout")
            }
        }
    }

    fun setFavoritesLayout(layout: FavoritesLayout) {
        viewModelScope.launch {
            try {
                preferencesRepository.setFavoritesLayout(layout)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set favorites layout")
            }
        }
    }

    fun setCardSize(size: CardSize) {
        viewModelScope.launch {
            try {
                preferencesRepository.setCardSize(size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set card size")
            }
        }
    }

    fun setHeroStyle(style: HeroStyle) {
        viewModelScope.launch {
            try {
                preferencesRepository.setHeroStyle(style)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to set hero style")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoggingOut = true)

                withContext(NonCancellable) {
                    try {
                        audiobookshelfPlayer.releaseAndAwaitFinalSave()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to stop Audiobookshelf playback before logout")
                    }

                    appDataRepository.clearAllData()

                    authRepository.logout()

                    try {
                        jellyseerrRepository.logout()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to logout from Jellyseerr during AFinity logout")
                    }

                    try {
                        audiobookshelfRepository.logout()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to logout from Audiobookshelf during AFinity logout")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Logout failed")
                _uiState.value =
                    _uiState.value.copy(
                        isLoggingOut = false,
                        error = context.getString(R.string.error_logout_failed_fmt, e.message),
                    )
            }
        }
    }

    fun validateAndSaveTmdbKey(apiKey: String, onSuccess: () -> Unit) {
        if (apiKey.isBlank()) {
            setTmdbApiKey("")
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isTmdbKeyValidating = true,
                    tmdbKeyValidationError = null,
                )
            try {
                val response = tmdbApiService.validateApiKey(apiKey)
                if (response.isSuccessful) {
                    setTmdbApiKey(apiKey)
                    onSuccess()
                } else {
                    _uiState.value =
                        _uiState.value.copy(tmdbKeyValidationError = invalidApiKey("TMDB"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "TMDB validation network failure")
                _uiState.value =
                    _uiState.value.copy(
                        tmdbKeyValidationError = context.getString(R.string.error_network_failure),
                    )
            } finally {
                _uiState.value = _uiState.value.copy(isTmdbKeyValidating = false)
            }
        }
    }

    fun validateAndSaveMdbListKey(apiKey: String, onSuccess: () -> Unit) {
        if (apiKey.isBlank()) {
            setMdbListApiKey("")
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isMdbListKeyValidating = true,
                    mdbListKeyValidationError = null,
                )
            try {
                val response = mdbListApiService.validateApiKey(apiKey)
                if (response.isSuccessful) {
                    setMdbListApiKey(apiKey)
                    onSuccess()
                } else {
                    _uiState.value =
                        _uiState.value.copy(mdbListKeyValidationError = invalidApiKey("MDBList"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "MDBList validation network failure")
                _uiState.value =
                    _uiState.value.copy(
                        mdbListKeyValidationError =
                            context.getString(R.string.error_network_failure),
                    )
            } finally {
                _uiState.value = _uiState.value.copy(isMdbListKeyValidating = false)
            }
        }
    }

    fun validateAndSaveOmdbKey(apiKey: String, onSuccess: () -> Unit) {
        if (apiKey.isBlank()) {
            setOmdbApiKey("")
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isOmdbKeyValidating = true,
                    omdbKeyValidationError = null,
                )
            try {
                val result = omdbApiService.getTitleDetails("tt0111161", apiKey)
                if (result.response == "True") {
                    setOmdbApiKey(apiKey)
                    onSuccess()
                } else {
                    _uiState.value =
                        _uiState.value.copy(omdbKeyValidationError = invalidApiKey("OMDb"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "OMDb validation network failure")
                _uiState.value =
                    _uiState.value.copy(
                        omdbKeyValidationError = context.getString(R.string.error_network_failure),
                    )
            } finally {
                _uiState.value = _uiState.value.copy(isOmdbKeyValidating = false)
            }
        }
    }

    fun setTmdbApiKey(apiKey: String) {
        viewModelScope.launch {
            try {
                val user = authRepository.currentUser.value
                val server = serverRepository.currentServer.value

                if (user != null && server != null) {
                    securePreferencesRepository.saveTmdbApiKey(
                        server.id,
                        user.id.toString(),
                        apiKey,
                    )
                    _tmdbApiKey.value = apiKey
                    Timber.d("TMDB API Key updated securely.")
                } else {
                    Timber.w("Failed to save TMDB API Key: User or Server is null")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving TMDB API key")
            }
        }
    }

    fun setOmdbApiKey(apiKey: String) {
        viewModelScope.launch {
            try {
                val user = authRepository.currentUser.value
                val server = serverRepository.currentServer.value

                if (user != null && server != null) {
                    securePreferencesRepository.saveOmdbApiKey(
                        server.id,
                        user.id.toString(),
                        apiKey,
                    )
                    _omdbApiKey.value = apiKey
                    Timber.d("OMDb API Key updated securely.")
                } else {
                    Timber.w("Failed to save OMDb API Key: User or Server is null")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving OMDb API key")
            }
        }
    }

    fun validateAndSaveLastFmKey(apiKey: String, onSuccess: () -> Unit) {
        if (apiKey.isBlank()) {
            setLastFmApiKey("")
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(isLastFmKeyValidating = true, lastFmKeyValidationError = null)
            try {
                val result =
                    lastFmApiService.getArtistTopTracks(artist = "Cher", apiKey = apiKey, limit = 1)
                if (result.toptracks != null) {
                    lastFmRepository.onKeyAccepted(apiKey)
                    setLastFmApiKey(apiKey)
                    onSuccess()
                } else {
                    val needsPro = result.error == LastFmRepository.ERROR_PRO_REQUIRED
                    _uiState.value =
                        _uiState.value.copy(lastFmKeyValidationError = lastFmKeyError(needsPro))
                }
            } catch (e: HttpException) {
                Timber.w(e, "Last.fm validation HTTP ${e.code()}")
                _uiState.value =
                    _uiState.value.copy(
                        lastFmKeyValidationError =
                            if (e.code() == 403) lastFmKeyError(LastFmRepository.isProRequired(e))
                            else context.getString(R.string.error_network_failure),
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Last.fm validation network failure")
                _uiState.value =
                    _uiState.value.copy(
                        lastFmKeyValidationError =
                            context.getString(R.string.error_network_failure),
                    )
            } finally {
                _uiState.value = _uiState.value.copy(isLastFmKeyValidating = false)
            }
        }
    }

    fun setLastFmApiKey(apiKey: String) {
        viewModelScope.launch {
            try {
                val user = authRepository.currentUser.value
                val server = serverRepository.currentServer.value

                if (user != null && server != null) {
                    securePreferencesRepository.saveLastFmApiKey(
                        server.id,
                        user.id.toString(),
                        apiKey,
                    )
                    _lastFmApiKey.value = apiKey
                    reloadRefusedPopularityKeys()
                    Timber.d("Last.fm API Key updated securely.")
                } else {
                    Timber.w("Failed to save Last.fm API Key: User or Server is null")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving Last.fm API key")
            }
        }
    }

    private fun lastFmKeyError(needsPro: Boolean): String =
        if (needsPro) context.getString(R.string.error_lastfm_pro_required)
        else invalidApiKey("Last.fm")

    private suspend fun reloadRefusedPopularityKeys() {
        _refusedPopularityKeys.value =
            PopularitySource.entries.filter { lastFmRepository.isKeyRefused(it) }.toSet()
    }

    fun validateAndSaveListenBrainzToken(token: String, onSuccess: () -> Unit) {
        if (token.isBlank()) {
            setListenBrainzToken("")
            onSuccess()
            return
        }

        viewModelScope.launch {
            _uiState.value =
                _uiState.value.copy(
                    isListenBrainzTokenValidating = true,
                    listenBrainzTokenValidationError = null,
                )
            try {
                val status =
                    listenBrainzApiService.validateToken(
                        ListenBrainzApiService.authorization(token),
                    )
                if (status.valid) {
                    lastFmRepository.onKeyAccepted(token)
                    setListenBrainzToken(token)
                    onSuccess()
                } else {
                    _uiState.value =
                        _uiState.value.copy(
                            listenBrainzTokenValidationError =
                                context.getString(R.string.error_invalid_listenbrainz_token),
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "ListenBrainz validation failure")
                _uiState.value =
                    _uiState.value.copy(
                        listenBrainzTokenValidationError =
                            context.getString(R.string.error_network_failure),
                    )
            } finally {
                _uiState.value = _uiState.value.copy(isListenBrainzTokenValidating = false)
            }
        }
    }

    private fun setListenBrainzToken(token: String) {
        viewModelScope.launch {
            try {
                val user = authRepository.currentUser.value
                val server = serverRepository.currentServer.value

                if (user != null && server != null) {
                    securePreferencesRepository.saveListenBrainzToken(
                        server.id,
                        user.id.toString(),
                        token,
                    )
                    _listenBrainzToken.value = token
                    reloadRefusedPopularityKeys()
                    Timber.d("ListenBrainz token updated securely.")
                } else {
                    Timber.w("Failed to save ListenBrainz token: User or Server is null")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving ListenBrainz token")
            }
        }
    }

    fun setMdbListApiKey(apiKey: String) {
        viewModelScope.launch {
            try {
                val user = authRepository.currentUser.value
                val server = serverRepository.currentServer.value

                if (user != null && server != null) {
                    securePreferencesRepository.saveMdbListApiKey(
                        server.id,
                        user.id.toString(),
                        apiKey,
                    )
                    _mdbListApiKey.value = apiKey
                    Timber.d("MDBList API Key updated securely.")
                } else {
                    Timber.w("Failed to save MDBList API Key: User or Server is null")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error saving MDBList API key")
            }
        }
    }

    fun setAppFont(fontName: String) {
        viewModelScope.launch { preferencesRepository.setAppFont(fontName) }
    }

    fun toggleShowAwards(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowAwards(enabled) }
    }

    fun toggleShowCuratedLists(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowCuratedLists(enabled) }
    }

    fun toggleOriginalImages(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setOriginalImages(enabled) }
    }

    fun toggleThemeMusic(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setThemeMusicEnabled(enabled) }
    }

    fun setThemeMusicVolume(percent: Int) {
        viewModelScope.launch { preferencesRepository.setThemeMusicVolume(percent) }
    }

    fun toggleThemeMusicOnMobileData(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setThemeMusicOnMobileData(enabled) }
    }

    fun setWikidataEnabled(enabled: Boolean) {
        val session = sessionManager.currentSession.value ?: return
        viewModelScope.launch {
            preferencesRepository.setWikidataEnabled(
                session.serverId,
                session.userId.toString(),
                enabled,
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val seerrWatchlistSync: StateFlow<Boolean> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) flowOf(true)
                else
                    preferencesRepository.getSeerrWatchlistSyncFlow(
                        session.serverId,
                        session.userId.toString(),
                    )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = true,
            )

    fun setSeerrWatchlistSync(enabled: Boolean) {
        val session = sessionManager.currentSession.value ?: return
        viewModelScope.launch {
            preferencesRepository.setSeerrWatchlistSync(
                session.serverId,
                session.userId.toString(),
                enabled,
            )
        }
    }

    private val _mdbListUsage = MutableStateFlow<MdbListUsage?>(null)
    val mdbListUsage: StateFlow<MdbListUsage?> = _mdbListUsage.asStateFlow()

    fun refreshMdbListUsage() {
        val key = mdbListApiKey.value
        if (key.isBlank()) {
            _mdbListUsage.value = null
            return
        }

        viewModelScope.launch {
            _mdbListUsage.value =
                try {
                    val user = mdbListApiService.getUser(key)
                    user.apiRequests?.let {
                        MdbListUsage(used = user.apiRequestsCount ?: 0, limit = it)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to load MDBList usage")
                    null
                }
        }
    }

    fun toggleShowRatings(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowRatings(enabled) }
    }

    fun toggleShowEpisodeCounts(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowEpisodeCounts(enabled) }
    }

    fun toggleShowChapters(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowChapters(enabled) }
    }

    fun toggleBlurUnwatchedEpisodes(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBlurUnwatchedEpisodes(enabled) }
    }

    fun authorizeQuickConnect(code: String) {
        viewModelScope.launch {
            try {
                _uiState.value =
                    _uiState.value.copy(
                        isAuthorizingQuickConnect = true,
                        quickConnectAuthError = null,
                        quickConnectAuthSuccess = false,
                    )
                val authorized =
                    authRepository.authorizeQuickConnect(code) == QuickConnectAuthorization.APPROVED
                _uiState.value =
                    _uiState.value.copy(
                        isAuthorizingQuickConnect = false,
                        quickConnectAuthSuccess = authorized,
                        quickConnectAuthError =
                            if (!authorized)
                                context.getString(R.string.error_quickconnect_invalid_code)
                            else null,
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "QuickConnect authorization failed")
                _uiState.value =
                    _uiState.value.copy(
                        isAuthorizingQuickConnect = false,
                        quickConnectAuthError =
                            context.getString(
                                R.string.error_quickconnect_failed_fmt,
                                e.message,
                            ),
                    )
            }
        }
    }

    fun clearQuickConnectAuthState() {
        _uiState.value =
            _uiState.value.copy(
                quickConnectAuthSuccess = false,
                quickConnectAuthError = null,
            )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private fun invalidApiKey(service: String): String =
        context.getString(R.string.error_invalid_api_key_fmt, service)
}

data class ControlPanelStatus(
    val restartRequired: Boolean = false,
    val restartingPluginNames: List<String> = emptyList(),
    val hasPendingConfigRestart: Boolean = false,
    val runningTask: String? = null,
)

data class SettingsUiState(
    val currentUser: User? = null,
    val serverName: String? = null,
    val serverId: String? = null,
    val serverVersion: String? = null,
    val serverUrl: String? = null,
    val userProfileImageUrl: String? = null,
    val activeServer: ServerWithUserCount? = null,
    val isAdmin: Boolean = false,
    val themeMode: String = "SYSTEM",
    val dynamicColors: Boolean = true,
    val autoPlay: Boolean = true,
    val pipGestureEnabled: Boolean = false,
    val pipBackgroundPlay: Boolean = true,
    val skipIntroMode: SkipMode = SkipMode.BUTTON,
    val skipOutroMode: SkipMode = SkipMode.BUTTON,
    val skipRecapMode: SkipMode = SkipMode.DISABLED,
    val skipPreviewMode: SkipMode = SkipMode.DISABLED,
    val skipCommercialMode: SkipMode = SkipMode.DISABLED,
    val useExoPlayer: Boolean = true,
    val logoAutoHide: Boolean = false,
    val pauseScreenEnabled: Boolean = false,
    val pauseScreenDelaySeconds: Int = 0,
    val seekBackStep: SeekStep = SeekStep.defaultBack,
    val seekForwardStep: SeekStep = SeekStep.defaultForward,
    val chapterSkipGesture: Boolean = true,
    val swapGestureIndicators: Boolean = false,
    val seekGestureEnabled: Boolean = true,
    val brightnessGestureEnabled: Boolean = true,
    val volumeGestureEnabled: Boolean = true,
    val holdSpeedGestureEnabled: Boolean = true,
    val defaultVideoZoomMode: VideoZoomMode = VideoZoomMode.FIT,
    val mpvHwDec: MpvHwDec = MpvHwDec.default,
    val mpvVideoOutput: MpvVideoOutput = MpvVideoOutput.default,
    val mpvAudioOutput: MpvAudioOutput = MpvAudioOutput.default,
    val mpvHdrOutput: MpvHdrOutput = MpvHdrOutput.default,
    val assRenderMode: AssRenderMode = AssRenderMode.default,
    val surroundPassthrough: SurroundPassthrough = SurroundPassthrough.default,
    val mpvToneMapping: MpvToneMapping = MpvToneMapping.default,
    val mpvHdrPeakDetection: Boolean = true,
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",
    val subtitleModeOverride: String = "",
    val preferSdhSubtitles: Boolean = false,
    val sdhPreferenceApplies: Boolean = true,
    val castHevcEnabled: Boolean = false,
    val castMaxBitrate: Int = 16_000_000,
    val videoQualityWifi: Int = VideoQuality.ORIGINAL_BITRATE,
    val videoQualityCellular: Int = VideoQuality.ORIGINAL_BITRATE,
    val transcodeMaxAudioChannels: Int = 6,
    val allowHdrPassthrough: Boolean = true,
    val neverTranscode: Boolean = false,
    val musicNeverTranscode: Boolean = false,
    val rememberPlayHistory: Boolean = true,
    val syncPlayHistory: Boolean = true,
    val musicSwipeToSkip: Boolean = true,
    val absSwipeToSkip: Boolean = true,
    val musicQualityWifi: Int = MusicQuality.ORIGINAL_BITRATE,
    val musicQualityCellular: Int = MusicQuality.CELLULAR_DEFAULT_BITRATE,
    val bufferSizeMb: Int = 64,
    val isLoading: Boolean = true,
    val isLoggingOut: Boolean = false,
    val error: String? = null,
    val isTmdbKeyValidating: Boolean = false,
    val tmdbKeyValidationError: String? = null,
    val isMdbListKeyValidating: Boolean = false,
    val mdbListKeyValidationError: String? = null,
    val isOmdbKeyValidating: Boolean = false,
    val omdbKeyValidationError: String? = null,
    val isLastFmKeyValidating: Boolean = false,
    val lastFmKeyValidationError: String? = null,
    val isListenBrainzTokenValidating: Boolean = false,
    val listenBrainzTokenValidationError: String? = null,
    val isAuthorizingQuickConnect: Boolean = false,
    val quickConnectAuthSuccess: Boolean = false,
    val quickConnectAuthError: String? = null,
)
