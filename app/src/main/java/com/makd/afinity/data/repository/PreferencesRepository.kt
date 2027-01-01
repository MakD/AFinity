package com.makd.afinity.data.repository

import com.makd.afinity.data.models.HeroContentSource
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.livetv.LiveTvViewOptions
import com.makd.afinity.data.models.media.AfinitySegmentType
import com.makd.afinity.data.models.player.AssRenderMode
import com.makd.afinity.data.models.player.MpvAudioOutput
import com.makd.afinity.data.models.player.MpvHdrOutput
import com.makd.afinity.data.models.player.MpvHwDec
import com.makd.afinity.data.models.player.MpvToneMapping
import com.makd.afinity.data.models.player.MpvVideoOutput
import com.makd.afinity.data.models.player.SeekStep
import com.makd.afinity.data.models.player.SkipMode
import com.makd.afinity.data.models.player.SubtitlePreferences
import com.makd.afinity.data.models.player.SurroundPassthrough
import com.makd.afinity.data.models.player.VideoZoomMode
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {

    suspend fun setCurrentServerId(serverId: String?)

    suspend fun getCurrentServerId(): String?

    fun getCurrentServerIdFlow(): Flow<String?>

    suspend fun setCurrentUserId(userId: String?)

    suspend fun getCurrentUserId(): String?

    fun getCurrentUserIdFlow(): Flow<String?>

    suspend fun setRememberLogin(remember: Boolean)

    suspend fun getRememberLogin(): Boolean

    suspend fun setStringPreference(key: String, value: String?)

    suspend fun getStringPreference(key: String): String?

    suspend fun setDefaultSortBy(sortBy: SortBy)

    suspend fun getDefaultSortBy(): SortBy

    suspend fun setSortDescending(descending: Boolean)

    suspend fun getSortDescending(): Boolean

    suspend fun setReaderVerticalScroll(enabled: Boolean)

    suspend fun getReaderVerticalScroll(): Boolean

    suspend fun setReaderRightToLeft(enabled: Boolean)

    suspend fun getReaderRightToLeft(): Boolean

    suspend fun setItemsPerPage(count: Int)

    suspend fun getItemsPerPage(): Int

    suspend fun setAutoPlay(autoPlay: Boolean)

    suspend fun getAutoPlay(): Boolean

    fun getAutoPlayFlow(): Flow<Boolean>

    suspend fun setMaxBitrate(bitrate: Int?)

    suspend fun getMaxBitrate(): Int?

    suspend fun setVideoQualityWifi(bitrate: Int)

    suspend fun getVideoQualityWifi(): Int

    fun getVideoQualityWifiFlow(): Flow<Int>

    suspend fun setVideoQualityCellular(bitrate: Int)

    suspend fun getVideoQualityCellular(): Int

    fun getVideoQualityCellularFlow(): Flow<Int>

    suspend fun setTranscodeMaxAudioChannels(channels: Int)

    suspend fun getTranscodeMaxAudioChannels(): Int

    fun getTranscodeMaxAudioChannelsFlow(): Flow<Int>

    suspend fun setAllowHdrPassthrough(allow: Boolean)

    suspend fun getAllowHdrPassthrough(): Boolean

    fun getAllowHdrPassthroughFlow(): Flow<Boolean>

    suspend fun setMusicQualityWifi(bitrate: Int)

    suspend fun getMusicQualityWifi(): Int

    fun getMusicQualityWifiFlow(): Flow<Int>

    suspend fun setMusicQualityCellular(bitrate: Int)

    suspend fun getMusicQualityCellular(): Int

    fun getMusicQualityCellularFlow(): Flow<Int>

    suspend fun setNeverTranscode(never: Boolean)

    suspend fun getNeverTranscode(): Boolean

    fun getNeverTranscodeFlow(): Flow<Boolean>

    suspend fun setMusicNeverTranscode(never: Boolean)

    fun getMusicNeverTranscodeFlow(): Flow<Boolean>

    suspend fun setRememberPlayHistory(enabled: Boolean)

    suspend fun getRememberPlayHistory(): Boolean

    fun getRememberPlayHistoryFlow(): Flow<Boolean>

    suspend fun setSyncPlayHistory(enabled: Boolean)

    suspend fun getSyncPlayHistory(): Boolean

    fun getSyncPlayHistoryFlow(): Flow<Boolean>

    suspend fun setMusicSwipeToSkip(enabled: Boolean)

    fun getMusicSwipeToSkipFlow(): Flow<Boolean>

    suspend fun setLastFmPopularSort(enabled: Boolean)

    fun getLastFmPopularSortFlow(): Flow<Boolean>

    suspend fun setAbsSwipeToSkip(enabled: Boolean)

    fun getAbsSwipeToSkipFlow(): Flow<Boolean>

    suspend fun setAbsChapterRegion(region: String)

    suspend fun getAbsChapterRegion(): String?

    suspend fun setSkipIntroMode(mode: SkipMode)

    suspend fun getSkipIntroMode(): SkipMode

    fun getSkipIntroModeFlow(): Flow<SkipMode>

    suspend fun setSkipOutroMode(mode: SkipMode)

    suspend fun getSkipOutroMode(): SkipMode

    fun getSkipOutroModeFlow(): Flow<SkipMode>

    suspend fun setSegmentSkipMode(type: AfinitySegmentType, mode: SkipMode)

    suspend fun getSegmentSkipMode(type: AfinitySegmentType): SkipMode

    fun getSegmentSkipModeFlow(type: AfinitySegmentType): Flow<SkipMode>

    val useExoPlayer: Flow<Boolean>

    suspend fun setUseExoPlayer(value: Boolean)

    suspend fun setAssRenderMode(mode: AssRenderMode)

    suspend fun getAssRenderMode(): AssRenderMode

    fun getAssRenderModeFlow(): Flow<AssRenderMode>

    suspend fun setSurroundPassthrough(mode: SurroundPassthrough)

    fun getSurroundPassthroughFlow(): Flow<SurroundPassthrough>

    suspend fun setMpvHwDec(hwDec: MpvHwDec)

    suspend fun getMpvHwDec(): MpvHwDec

    fun getMpvHwDecFlow(): Flow<MpvHwDec>

    suspend fun setMpvVideoOutput(videoOutput: MpvVideoOutput)

    suspend fun getMpvVideoOutput(): MpvVideoOutput

    fun getMpvVideoOutputFlow(): Flow<MpvVideoOutput>

    suspend fun setMpvAudioOutput(audioOutput: MpvAudioOutput)

    suspend fun getMpvAudioOutput(): MpvAudioOutput

    fun getMpvAudioOutputFlow(): Flow<MpvAudioOutput>

    suspend fun setMpvHdrOutput(hdrOutput: MpvHdrOutput)

    suspend fun getMpvHdrOutput(): MpvHdrOutput

    fun getMpvHdrOutputFlow(): Flow<MpvHdrOutput>

    suspend fun setMpvToneMapping(toneMapping: MpvToneMapping)

    suspend fun getMpvToneMapping(): MpvToneMapping

    fun getMpvToneMappingFlow(): Flow<MpvToneMapping>

    suspend fun setMpvHdrPeakDetection(enabled: Boolean)

    suspend fun getMpvHdrPeakDetection(): Boolean

    fun getMpvHdrPeakDetectionFlow(): Flow<Boolean>

    suspend fun setPreferredAudioLanguage(language: String)

    suspend fun getPreferredAudioLanguage(): String

    fun getPreferredAudioLanguageFlow(): Flow<String>

    suspend fun setPreferredSubtitleLanguage(language: String)

    suspend fun getPreferredSubtitleLanguage(): String

    fun getPreferredSubtitleLanguageFlow(): Flow<String>

    suspend fun setSubtitleModeOverride(mode: String)

    suspend fun getSubtitleModeOverride(): String

    fun getSubtitleModeOverrideFlow(): Flow<String>

    suspend fun setPreferSdhSubtitles(enabled: Boolean)

    suspend fun getPreferSdhSubtitles(): Boolean

    fun getPreferSdhSubtitlesFlow(): Flow<Boolean>

    suspend fun setThemeMode(mode: String)

    suspend fun getThemeMode(): String

    fun getThemeModeFlow(): Flow<String>

    suspend fun setAppFont(font: String)

    suspend fun getAppFont(): String

    fun getAppFontFlow(): Flow<String>

    suspend fun setImageCacheEnabled(enabled: Boolean)

    suspend fun getImageCacheEnabled(): Boolean

    suspend fun setImageCacheSizeMb(sizeMb: Int)

    suspend fun getImageCacheSizeMb(): Int

    suspend fun getNavFavoritesCount(serverId: String, userId: String): Int?

    suspend fun setNavFavoritesCount(serverId: String, userId: String, count: Int)

    suspend fun getNavWatchlistCount(serverId: String, userId: String): Int?

    suspend fun setNavWatchlistCount(serverId: String, userId: String, count: Int)

    suspend fun getNavHasLiveTv(serverId: String, userId: String): Boolean?

    suspend fun setNavHasLiveTv(serverId: String, userId: String, hasLiveTv: Boolean)

    suspend fun getHeroContentSource(serverId: String, userId: String): HeroContentSource

    fun getHeroContentSourceFlow(serverId: String, userId: String): Flow<HeroContentSource>

    suspend fun setHeroContentSource(serverId: String, userId: String, source: HeroContentSource)

    suspend fun setVideoCacheSizeMb(sizeMb: Int)

    suspend fun getVideoCacheSizeMb(): Int

    suspend fun setDynamicColors(enabled: Boolean)

    suspend fun getDynamicColors(): Boolean

    fun getDynamicColorsFlow(): Flow<Boolean>

    suspend fun setPipGestureEnabled(enabled: Boolean)

    suspend fun getPipGestureEnabled(): Boolean

    fun getPipGestureEnabledFlow(): Flow<Boolean>

    suspend fun setPipBackgroundPlay(enabled: Boolean)

    suspend fun getPipBackgroundPlay(): Boolean

    fun getPipBackgroundPlayFlow(): Flow<Boolean>

    suspend fun setGridLayout(enabled: Boolean)

    suspend fun getGridLayout(): Boolean

    suspend fun setCombineLibrarySections(combine: Boolean)

    suspend fun getCombineLibrarySections(): Boolean

    fun getCombineLibrarySectionsFlow(): Flow<Boolean>

    suspend fun setNavigationDrawerEnabled(enabled: Boolean)

    suspend fun getNavigationDrawerEnabled(): Boolean

    fun getNavigationDrawerEnabledFlow(): Flow<Boolean>

    suspend fun setDrawerLibrariesMode(mode: DrawerLibrariesMode)

    fun getDrawerLibrariesModeFlow(): Flow<DrawerLibrariesMode>

    suspend fun setLiveTvViewOptions(options: LiveTvViewOptions)

    fun getLiveTvViewOptionsFlow(): Flow<LiveTvViewOptions>

    suspend fun setSideSheetEnabled(enabled: Boolean)

    suspend fun getSideSheetEnabled(): Boolean

    fun getSideSheetEnabledFlow(): Flow<Boolean>

    suspend fun setOnboardingFirstRunDone(done: Boolean)

    suspend fun getOnboardingFirstRunDone(): Boolean

    suspend fun setHomeSortByDateAdded(sortByDateAdded: Boolean)

    suspend fun getHomeSortByDateAdded(): Boolean

    fun getHomeSortByDateAddedFlow(): Flow<Boolean>

    suspend fun setMergeContinueWatchingNextUp(merge: Boolean)

    suspend fun getMergeContinueWatchingNextUp(): Boolean

    fun getMergeContinueWatchingNextUpFlow(): Flow<Boolean>

    suspend fun setNextUpMaxDays(days: Int)

    suspend fun getNextUpMaxDays(): Int

    fun getNextUpMaxDaysFlow(): Flow<Int>

    suspend fun setDownloadOverWifiOnly(wifiOnly: Boolean)

    suspend fun getDownloadOverWifiOnly(): Boolean

    fun getDownloadWifiOnlyFlow(): Flow<Boolean>

    suspend fun setDownloadQuality(quality: String)

    suspend fun getDownloadQuality(): String

    suspend fun setVideoDownloadQuality(bitrate: Int)

    suspend fun getVideoDownloadQuality(): Int

    fun getVideoDownloadQualityFlow(): Flow<Int>

    suspend fun setMusicDownloadQuality(bitrate: Int)

    suspend fun getMusicDownloadQuality(): Int

    fun getMusicDownloadQualityFlow(): Flow<Int>

    suspend fun setMaxDownloads(maxDownloads: Int)

    suspend fun getMaxDownloads(): Int

    fun getMaxDownloadsFlow(): Flow<Int>

    suspend fun setDownloadStorageVolumeId(volumeId: String)

    suspend fun getDownloadStorageVolumeId(): String

    fun getDownloadStorageVolumeIdFlow(): Flow<String>

    suspend fun setSyncEnabled(enabled: Boolean)

    suspend fun getSyncEnabled(): Boolean

    suspend fun setSyncInterval(intervalMinutes: Int)

    suspend fun getSyncInterval(): Int

    suspend fun setLastSyncTime(timestamp: Long)

    suspend fun getLastSyncTime(): Long

    suspend fun setUpdateCheckFrequency(hours: Int)

    suspend fun getUpdateCheckFrequency(): Int

    fun getUpdateCheckFrequencyFlow(): Flow<Int>

    suspend fun setLastUpdateCheck(timestamp: Long)

    suspend fun getLastUpdateCheck(): Long

    suspend fun setLastCacheInvalidatedAt(timestamp: Long)

    suspend fun getLastCacheInvalidatedAt(): Long

    suspend fun setCrashReporting(enabled: Boolean)

    suspend fun getCrashReporting(): Boolean

    suspend fun setUsageAnalytics(enabled: Boolean)

    suspend fun getUsageAnalytics(): Boolean

    suspend fun setOfflineMode(enabled: Boolean)

    suspend fun getOfflineMode(): Boolean

    fun getOfflineModeFlow(): Flow<Boolean>

    suspend fun setSubtitlePreferences(preferences: SubtitlePreferences)

    suspend fun getSubtitlePreferences(): SubtitlePreferences

    fun getSubtitlePreferencesFlow(): Flow<SubtitlePreferences>

    suspend fun setLogoAutoHide(enabled: Boolean)

    suspend fun getLogoAutoHide(): Boolean

    fun getLogoAutoHideFlow(): Flow<Boolean>

    suspend fun setPauseScreenEnabled(enabled: Boolean)

    suspend fun getPauseScreenEnabled(): Boolean

    fun getPauseScreenEnabledFlow(): Flow<Boolean>

    suspend fun setPauseScreenDelaySeconds(seconds: Int)

    suspend fun getPauseScreenDelaySeconds(): Int

    fun getPauseScreenDelaySecondsFlow(): Flow<Int>

    suspend fun setSeekBackStep(step: SeekStep)

    suspend fun getSeekBackStep(): SeekStep

    fun getSeekBackStepFlow(): Flow<SeekStep>

    suspend fun setSeekForwardStep(step: SeekStep)

    suspend fun getSeekForwardStep(): SeekStep

    fun getSeekForwardStepFlow(): Flow<SeekStep>

    suspend fun setChapterSkipGesture(enabled: Boolean)

    suspend fun getChapterSkipGesture(): Boolean

    fun getChapterSkipGestureFlow(): Flow<Boolean>

    suspend fun setSwapGestureIndicators(enabled: Boolean)

    suspend fun getSwapGestureIndicators(): Boolean

    fun getSwapGestureIndicatorsFlow(): Flow<Boolean>

    suspend fun getAbsSort(key: String): String?

    suspend fun setAbsSort(key: String, value: String)

    suspend fun getAbsMatchProvider(): String?

    suspend fun setAbsMatchProvider(provider: String)

    suspend fun getAbsCoverProvider(): String?

    suspend fun setAbsCoverProvider(provider: String)

    suspend fun getAbsNewEpisodeLimit(): Int?

    suspend fun setAbsNewEpisodeLimit(limit: Int)

    suspend fun getAbsMatchSkippedFields(): Set<String>

    suspend fun setAbsMatchSkippedFields(fields: Set<String>)

    suspend fun setSeekGestureEnabled(enabled: Boolean)

    suspend fun getSeekGestureEnabled(): Boolean

    fun getSeekGestureEnabledFlow(): Flow<Boolean>

    suspend fun setBrightnessGestureEnabled(enabled: Boolean)

    suspend fun getBrightnessGestureEnabled(): Boolean

    fun getBrightnessGestureEnabledFlow(): Flow<Boolean>

    suspend fun setVolumeGestureEnabled(enabled: Boolean)

    suspend fun getVolumeGestureEnabled(): Boolean

    fun getVolumeGestureEnabledFlow(): Flow<Boolean>

    suspend fun setHoldSpeedGestureEnabled(enabled: Boolean)

    suspend fun getHoldSpeedGestureEnabled(): Boolean

    fun getHoldSpeedGestureEnabledFlow(): Flow<Boolean>

    suspend fun setDefaultVideoZoomMode(mode: VideoZoomMode)

    suspend fun getDefaultVideoZoomMode(): VideoZoomMode

    fun getDefaultVideoZoomModeFlow(): Flow<VideoZoomMode>

    suspend fun setEpisodeLayout(layout: EpisodeLayout)

    suspend fun getEpisodeLayout(): EpisodeLayout

    fun getEpisodeLayoutFlow(): Flow<EpisodeLayout>

    suspend fun setDetailLayout(layout: DetailLayout)

    fun getDetailLayoutFlow(): Flow<DetailLayout>

    suspend fun setFavoritesLayout(layout: FavoritesLayout)

    fun getFavoritesLayoutFlow(): Flow<FavoritesLayout>

    suspend fun setCardSize(size: CardSize)

    fun getCardSizeFlow(): Flow<CardSize>

    suspend fun setHeroStyle(style: HeroStyle)

    fun getHeroStyleFlow(): Flow<HeroStyle>

    suspend fun setShowRatings(enabled: Boolean)

    suspend fun getShowRatings(): Boolean

    fun getShowRatingsFlow(): Flow<Boolean>

    suspend fun setShowEpisodeCounts(enabled: Boolean)

    fun getShowEpisodeCountsFlow(): Flow<Boolean>

    suspend fun setShowChapters(enabled: Boolean)

    suspend fun getShowChapters(): Boolean

    fun getShowChaptersFlow(): Flow<Boolean>

    suspend fun setBlurUnwatchedEpisodes(enabled: Boolean)

    suspend fun getBlurUnwatchedEpisodes(): Boolean

    fun getBlurUnwatchedEpisodesFlow(): Flow<Boolean>

    suspend fun setShowAwards(enabled: Boolean)

    suspend fun getShowAwards(): Boolean

    fun getShowAwardsFlow(): Flow<Boolean>

    suspend fun setShowCuratedLists(enabled: Boolean)

    suspend fun getShowCuratedLists(): Boolean

    fun getShowCuratedListsFlow(): Flow<Boolean>

    suspend fun setOriginalImages(enabled: Boolean)

    fun getOriginalImagesFlow(): Flow<Boolean>

    suspend fun setThemeMusicEnabled(enabled: Boolean)

    suspend fun getThemeMusicEnabled(): Boolean

    fun getThemeMusicEnabledFlow(): Flow<Boolean>

    suspend fun setThemeMusicVolume(percent: Int)

    fun getThemeMusicVolumeFlow(): Flow<Int>

    suspend fun setThemeMusicOnMobileData(enabled: Boolean)

    suspend fun getThemeMusicOnMobileData(): Boolean

    fun getThemeMusicOnMobileDataFlow(): Flow<Boolean>

    suspend fun setWikidataEnabled(serverId: String, userId: String, enabled: Boolean)

    suspend fun getWikidataEnabled(serverId: String, userId: String): Boolean

    fun getWikidataEnabledFlow(serverId: String, userId: String): Flow<Boolean>

    suspend fun setWatchPathRoute(serverId: String, userId: String, packId: String, routeId: String)

    suspend fun getWatchPathRoute(serverId: String, userId: String, packId: String): String?

    suspend fun setHiddenWatchPaths(serverId: String, userId: String, packIds: Set<String>)

    suspend fun getHiddenWatchPaths(serverId: String, userId: String): Set<String>

    suspend fun setSeerrWatchlistSync(serverId: String, userId: String, enabled: Boolean)

    suspend fun getSeerrWatchlistSync(serverId: String, userId: String): Boolean

    fun getSeerrWatchlistSyncFlow(serverId: String, userId: String): Flow<Boolean>

    suspend fun setSubtitleDbEnabled(serverId: String, userId: String, enabled: Boolean)

    suspend fun getSubtitleDbEnabled(serverId: String, userId: String): Boolean

    fun getSubtitleDbEnabledFlow(serverId: String, userId: String): Flow<Boolean>

    suspend fun setNotificationPermissionDeclined(declined: Boolean)

    suspend fun getNotificationPermissionDeclined(): Boolean

    suspend fun setLockdownNoticeSeen(seen: Boolean)

    fun getLockdownNoticeSeenFlow(): Flow<Boolean>

    suspend fun setBackStartsScreensaver(enabled: Boolean)

    fun getBackStartsScreensaverFlow(): Flow<Boolean>

    suspend fun setCastHevcEnabled(enabled: Boolean)

    suspend fun getCastHevcEnabled(): Boolean

    fun getCastHevcEnabledFlow(): Flow<Boolean>

    suspend fun setCastMaxBitrate(bitrate: Int)

    suspend fun getCastMaxBitrate(): Int

    fun getCastMaxBitrateFlow(): Flow<Int>

    suspend fun setBufferSizeMb(sizeMb: Int)

    suspend fun getBufferSizeMb(): Int

    fun getBufferSizeMbFlow(): Flow<Int>

    suspend fun clearAllPreferences()

    suspend fun clearServerPreferences()

    suspend fun clearUserPreferences()
}
