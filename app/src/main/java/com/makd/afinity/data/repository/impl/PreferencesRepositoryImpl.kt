package com.makd.afinity.data.repository.impl

import android.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.models.HeroContentSource
import com.makd.afinity.data.models.common.CardSize
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.common.DrawerLibrariesMode
import com.makd.afinity.data.models.common.EpisodeLayout
import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.models.common.HeroStyle
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.livetv.ChannelSortOrder
import com.makd.afinity.data.models.livetv.GuideIndicator
import com.makd.afinity.data.models.livetv.LiveTvViewOptions
import com.makd.afinity.data.models.livetv.ProgramCategory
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
import com.makd.afinity.data.models.player.SubtitleHorizontalAlignment
import com.makd.afinity.data.models.player.SubtitleOutlineStyle
import com.makd.afinity.data.models.player.SubtitlePreferences
import com.makd.afinity.data.models.player.SubtitleVerticalPosition
import com.makd.afinity.data.models.player.SurroundPassthrough
import com.makd.afinity.data.models.player.VideoQuality
import com.makd.afinity.data.models.player.VideoZoomMode
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.di.AppPreferences
import com.makd.afinity.player.common.TrackSelection
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import timber.log.Timber

private const val DEFAULT_NEXT_UP_MAX_DAYS = 365

@Singleton
class PreferencesRepositoryImpl
@Inject
constructor(
    @param:AppPreferences private val dataStore: DataStore<Preferences>,
    private val deviceFeatures: DeviceFeatures,
) : PreferencesRepository {

    private val heroSourceCodec = Json { ignoreUnknownKeys = true }

    private object Keys {
        val CURRENT_SERVER_ID = stringPreferencesKey("current_server_id")
        val CURRENT_USER_ID = stringPreferencesKey("current_user_id")
        val REMEMBER_LOGIN = booleanPreferencesKey("remember_login")

        val DEFAULT_SORT_BY = stringPreferencesKey("default_sort_by")
        val SORT_DESCENDING = booleanPreferencesKey("sort_descending")
        val ITEMS_PER_PAGE = intPreferencesKey("items_per_page")
        val READER_VERTICAL_SCROLL = booleanPreferencesKey("reader_vertical_scroll")
        val READER_RIGHT_TO_LEFT = booleanPreferencesKey("reader_right_to_left")

        val AUTO_PLAY = booleanPreferencesKey("auto_play")
        val MAX_BITRATE = intPreferencesKey("max_bitrate")
        val VIDEO_QUALITY_WIFI = intPreferencesKey("video_quality_wifi")
        val VIDEO_QUALITY_CELLULAR = intPreferencesKey("video_quality_cellular")
        val TRANSCODE_MAX_AUDIO_CHANNELS = intPreferencesKey("transcode_max_audio_channels")
        val ALLOW_HDR_PASSTHROUGH = booleanPreferencesKey("allow_hdr_passthrough")
        val NEVER_TRANSCODE = booleanPreferencesKey("never_transcode")
        val MUSIC_QUALITY_WIFI = intPreferencesKey("music_quality_wifi")
        val MUSIC_QUALITY_CELLULAR = intPreferencesKey("music_quality_cellular")
        val MUSIC_NEVER_TRANSCODE = booleanPreferencesKey("music_never_transcode")
        val REMEMBER_PLAY_HISTORY = booleanPreferencesKey("remember_play_history")
        val SYNC_PLAY_HISTORY = booleanPreferencesKey("sync_play_history")
        val MUSIC_SWIPE_TO_SKIP = booleanPreferencesKey("music_swipe_to_skip")
        val LASTFM_POPULAR_SORT = booleanPreferencesKey("lastfm_popular_sort")
        val ABS_SWIPE_TO_SKIP = booleanPreferencesKey("abs_swipe_to_skip")
        val ABS_CHAPTER_REGION = stringPreferencesKey("abs_chapter_region")
        val SKIP_INTRO_ENABLED_LEGACY = booleanPreferencesKey("skip_intro_enabled")
        val SKIP_OUTRO_ENABLED_LEGACY = booleanPreferencesKey("skip_outro_enabled")
        val SKIP_INTRO_MODE = stringPreferencesKey("skip_intro_mode")
        val SKIP_OUTRO_MODE = stringPreferencesKey("skip_outro_mode")
        val SKIP_RECAP_MODE = stringPreferencesKey("skip_recap_mode")
        val SKIP_PREVIEW_MODE = stringPreferencesKey("skip_preview_mode")
        val SKIP_COMMERCIAL_MODE = stringPreferencesKey("skip_commercial_mode")
        val USE_EXO_PLAYER = booleanPreferencesKey("use_exo_player")
        val THEME_MODE = stringPreferencesKey("theme_mode")

        val APP_FONT = stringPreferencesKey("app_font")
        val IMAGE_CACHE_ENABLED = booleanPreferencesKey("image_cache_enabled")
        val IMAGE_CACHE_SIZE_MB = intPreferencesKey("image_cache_size_mb")
        val VIDEO_CACHE_SIZE_MB = intPreferencesKey("video_cache_size_mb")
        val PIP_GESTURE_ENABLED = booleanPreferencesKey("pip_gesture_enabled")
        val PIP_BACKGROUND_PLAY = booleanPreferencesKey("pip_background_play")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val GRID_LAYOUT = booleanPreferencesKey("grid_layout")
        val COMBINE_LIBRARY_SECTIONS = booleanPreferencesKey("combine_library_sections")
        val HOME_SORT_BY_DATE_ADDED = booleanPreferencesKey("home_sort_by_date_added")
        val MERGE_CONTINUE_WATCHING_NEXT_UP =
            booleanPreferencesKey("merge_continue_watching_next_up")
        val NEXT_UP_MAX_DAYS = intPreferencesKey("next_up_max_days")
        val NAVIGATION_DRAWER_ENABLED = booleanPreferencesKey("navigation_drawer_enabled")
        val SIDE_SHEET_ENABLED = booleanPreferencesKey("side_sheet_enabled")
        val LIBRARIES_IN_DRAWER = booleanPreferencesKey("libraries_in_drawer")
        val INDIVIDUAL_LIBRARIES_IN_DRAWER = booleanPreferencesKey("individual_libraries_in_drawer")
        val ONBOARDING_FIRST_RUN_DONE = booleanPreferencesKey("onboarding_first_run_done")

        val LIVE_TV_CHANNEL_SORT = stringPreferencesKey("livetv_channel_sort")
        val LIVE_TV_FAVORITES_FIRST = booleanPreferencesKey("livetv_favorites_first")
        val LIVE_TV_FAVORITES_ONLY = booleanPreferencesKey("livetv_favorites_only")
        val LIVE_TV_GUIDE_CATEGORIES = stringPreferencesKey("livetv_guide_categories")
        val LIVE_TV_COLOR_CODED_BACKGROUNDS =
            booleanPreferencesKey("livetv_color_coded_backgrounds")
        val LIVE_TV_GUIDE_INDICATORS = stringPreferencesKey("livetv_guide_indicators")

        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val VIDEO_DOWNLOAD_QUALITY = intPreferencesKey("video_download_quality")
        val MUSIC_DOWNLOAD_QUALITY = intPreferencesKey("music_download_quality")
        val MAX_DOWNLOADS = intPreferencesKey("max_downloads")
        val DOWNLOAD_STORAGE_VOLUME_ID = stringPreferencesKey("download_storage_volume_id")

        val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
        val SYNC_INTERVAL = intPreferencesKey("sync_interval")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")

        val CRASH_REPORTING = booleanPreferencesKey("crash_reporting")
        val USAGE_ANALYTICS = booleanPreferencesKey("usage_analytics")

        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")

        val UPDATE_CHECK_FREQUENCY = intPreferencesKey("update_check_frequency")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val LAST_CACHE_INVALIDATED = longPreferencesKey("last_cache_invalidated")

        val VIDEO_ZOOM_MODE = intPreferencesKey("video_zoom_mode")
        val EPISODE_LAYOUT = stringPreferencesKey("episode_layout")
        val DETAIL_LAYOUT = stringPreferencesKey("detail_layout")
        val FAVORITES_LAYOUT = stringPreferencesKey("favorites_layout")
        val CARD_SIZE = stringPreferencesKey("card_size")
        val HERO_STYLE = stringPreferencesKey("hero_style")

        val SUBTITLE_TEXT_COLOR = intPreferencesKey("subtitle_text_color")
        val SUBTITLE_TEXT_SIZE = stringPreferencesKey("subtitle_text_size")
        val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
        val SUBTITLE_ITALIC = booleanPreferencesKey("subtitle_italic")
        val SUBTITLE_OUTLINE_STYLE = stringPreferencesKey("subtitle_outline_style")
        val SUBTITLE_OUTLINE_COLOR = intPreferencesKey("subtitle_outline_color")
        val SUBTITLE_OUTLINE_SIZE = stringPreferencesKey("subtitle_outline_size")
        val SUBTITLE_BACKGROUND_COLOR = intPreferencesKey("subtitle_background_color")
        val SUBTITLE_WINDOW_COLOR = intPreferencesKey("subtitle_window_color")
        val SUBTITLE_VERTICAL_POSITION = stringPreferencesKey("subtitle_vertical_position")
        val SUBTITLE_HORIZONTAL_ALIGNMENT = stringPreferencesKey("subtitle_horizontal_alignment")

        val LOGO_AUTO_HIDE = booleanPreferencesKey("logo_auto_hide")

        val PAUSE_SCREEN_ENABLED = booleanPreferencesKey("pause_screen_enabled")

        val PAUSE_SCREEN_DELAY_SECONDS = intPreferencesKey("pause_screen_delay_seconds")

        val SEEK_BACK_SECONDS = intPreferencesKey("seek_back_seconds")
        val SEEK_FORWARD_SECONDS = intPreferencesKey("seek_forward_seconds")

        val CHAPTER_SKIP_GESTURE = booleanPreferencesKey("chapter_skip_gesture")

        val SWAP_GESTURE_INDICATORS = booleanPreferencesKey("swap_gesture_indicators")
        val ABS_MATCH_PROVIDER = stringPreferencesKey("abs_match_provider")
        val ABS_COVER_PROVIDER = stringPreferencesKey("abs_cover_provider")
        val ABS_NEW_EPISODE_LIMIT = intPreferencesKey("abs_new_episode_limit")
        val ABS_MATCH_SKIPPED_FIELDS = stringSetPreferencesKey("abs_match_skipped_fields")
        val GESTURE_SEEK_ENABLED = booleanPreferencesKey("gesture_seek_enabled")
        val GESTURE_BRIGHTNESS_ENABLED = booleanPreferencesKey("gesture_brightness_enabled")
        val GESTURE_VOLUME_ENABLED = booleanPreferencesKey("gesture_volume_enabled")
        val GESTURE_HOLD_SPEED_ENABLED = booleanPreferencesKey("gesture_hold_speed_enabled")

        val ASS_RENDER_MODE = stringPreferencesKey("ass_render_mode")
        val SURROUND_PASSTHROUGH = stringPreferencesKey("surround_passthrough")
        val MPV_HW_DEC = stringPreferencesKey("mpv_hw_dec_v2")
        val MPV_HDR_OUTPUT = stringPreferencesKey("mpv_hdr_output")
        val MPV_TONE_MAPPING = stringPreferencesKey("mpv_tone_mapping")
        val MPV_HDR_PEAK_DETECTION = booleanPreferencesKey("mpv_hdr_peak_detection")
        val MPV_VIDEO_OUTPUT = stringPreferencesKey("mpv_video_output_v2")
        val MPV_AUDIO_OUTPUT = stringPreferencesKey("mpv_audio_output")

        val PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        val PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        val SUBTITLE_MODE_OVERRIDE = stringPreferencesKey("subtitle_mode_override")
        val PREFER_SDH_SUBTITLES = booleanPreferencesKey("prefer_sdh_subtitles")

        val NOTIFICATION_PERMISSION_DECLINED =
            booleanPreferencesKey("notification_permission_declined")
        val LOCKDOWN_NOTICE_SEEN = booleanPreferencesKey("lockdown_notice_seen")
        val BACK_STARTS_SCREENSAVER = booleanPreferencesKey("back_starts_screensaver")

        val CAST_HEVC_ENABLED = booleanPreferencesKey("cast_hevc_enabled")
        val CAST_MAX_BITRATE = intPreferencesKey("cast_max_bitrate")
        val BUFFER_SIZE_MB = intPreferencesKey("buffer_size_mb")

        val SHOW_RATINGS = booleanPreferencesKey("show_ratings")
        val SHOW_EPISODE_COUNTS = booleanPreferencesKey("show_episode_counts")
        val SHOW_CHAPTERS = booleanPreferencesKey("show_chapters")
        val BLUR_UNWATCHED_EPISODES = booleanPreferencesKey("blur_unwatched_episodes")
        val SHOW_AWARDS = booleanPreferencesKey("show_awards")
        val SHOW_CURATED_LISTS = booleanPreferencesKey("show_curated_lists")
        val ORIGINAL_IMAGES = booleanPreferencesKey("original_images")
        val THEME_MUSIC_ENABLED = booleanPreferencesKey("theme_music_enabled")
        val THEME_MUSIC_VOLUME = intPreferencesKey("theme_music_volume")
        val THEME_MUSIC_ON_MOBILE_DATA = booleanPreferencesKey("theme_music_on_mobile_data")
        val WIKIDATA_ENABLED = booleanPreferencesKey("wikidata_enabled")
    }

    override suspend fun setCurrentServerId(serverId: String?) {
        dataStore.edit { preferences ->
            if (serverId != null) {
                preferences[Keys.CURRENT_SERVER_ID] = serverId
            } else {
                preferences.remove(Keys.CURRENT_SERVER_ID)
            }
        }
    }

    override suspend fun getCurrentServerId(): String? {
        return dataStore.data.first()[Keys.CURRENT_SERVER_ID]
    }

    override fun getCurrentServerIdFlow(): Flow<String?> {
        return dataStore.data.map { preferences -> preferences[Keys.CURRENT_SERVER_ID] }
    }

    override suspend fun setCurrentUserId(userId: String?) {
        dataStore.edit { preferences ->
            if (userId != null) {
                preferences[Keys.CURRENT_USER_ID] = userId
            } else {
                preferences.remove(Keys.CURRENT_USER_ID)
            }
        }
    }

    override suspend fun getCurrentUserId(): String? {
        return dataStore.data.first()[Keys.CURRENT_USER_ID]
    }

    override fun getCurrentUserIdFlow(): Flow<String?> {
        return dataStore.data.map { preferences -> preferences[Keys.CURRENT_USER_ID] }
    }

    override suspend fun setRememberLogin(remember: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.REMEMBER_LOGIN] = remember }
    }

    override suspend fun getRememberLogin(): Boolean {
        return dataStore.data.first()[Keys.REMEMBER_LOGIN] ?: true
    }

    override suspend fun setStringPreference(key: String, value: String?) {
        val prefKey = stringPreferencesKey(key)
        dataStore.edit { preferences ->
            if (value == null) preferences.remove(prefKey) else preferences[prefKey] = value
        }
    }

    override suspend fun getStringPreference(key: String): String? {
        return dataStore.data.first()[stringPreferencesKey(key)]
    }

    override suspend fun setDefaultSortBy(sortBy: SortBy) {
        dataStore.edit { preferences -> preferences[Keys.DEFAULT_SORT_BY] = sortBy.name }
    }

    override suspend fun getDefaultSortBy(): SortBy {
        val sortByName = dataStore.data.first()[Keys.DEFAULT_SORT_BY]
        return if (sortByName != null) {
            SortBy.fromString(sortByName)
        } else {
            SortBy.defaultValue
        }
    }

    override suspend fun setSortDescending(descending: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SORT_DESCENDING] = descending }
    }

    override suspend fun getSortDescending(): Boolean {
        return dataStore.data.first()[Keys.SORT_DESCENDING] ?: false
    }

    override suspend fun setReaderVerticalScroll(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.READER_VERTICAL_SCROLL] = enabled }
    }

    override suspend fun getReaderVerticalScroll(): Boolean {
        return dataStore.data.first()[Keys.READER_VERTICAL_SCROLL] ?: false
    }

    override suspend fun setReaderRightToLeft(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.READER_RIGHT_TO_LEFT] = enabled }
    }

    override suspend fun getReaderRightToLeft(): Boolean {
        return dataStore.data.first()[Keys.READER_RIGHT_TO_LEFT] ?: false
    }

    override suspend fun setItemsPerPage(count: Int) {
        dataStore.edit { preferences -> preferences[Keys.ITEMS_PER_PAGE] = count }
    }

    override suspend fun getItemsPerPage(): Int {
        return dataStore.data.first()[Keys.ITEMS_PER_PAGE] ?: 50
    }

    override suspend fun setAutoPlay(autoPlay: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.AUTO_PLAY] = autoPlay }
    }

    override suspend fun getAutoPlay(): Boolean {
        return dataStore.data.first()[Keys.AUTO_PLAY] ?: true
    }

    override suspend fun setMaxBitrate(bitrate: Int?) {
        dataStore.edit { preferences ->
            if (bitrate != null) {
                preferences[Keys.MAX_BITRATE] = bitrate
            } else {
                preferences.remove(Keys.MAX_BITRATE)
            }
        }
    }

    override suspend fun getMaxBitrate(): Int? {
        return dataStore.data.first()[Keys.MAX_BITRATE]
    }

    override suspend fun setVideoQualityWifi(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.VIDEO_QUALITY_WIFI] = bitrate }
    }

    override suspend fun getVideoQualityWifi(): Int {
        return dataStore.data.first()[Keys.VIDEO_QUALITY_WIFI] ?: VideoQuality.ORIGINAL_BITRATE
    }

    override fun getVideoQualityWifiFlow(): Flow<Int> {
        return dataStore.data.map { it[Keys.VIDEO_QUALITY_WIFI] ?: VideoQuality.ORIGINAL_BITRATE }
    }

    override suspend fun setVideoQualityCellular(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.VIDEO_QUALITY_CELLULAR] = bitrate }
    }

    override suspend fun getVideoQualityCellular(): Int {
        return dataStore.data.first()[Keys.VIDEO_QUALITY_CELLULAR] ?: VideoQuality.ORIGINAL_BITRATE
    }

    override fun getVideoQualityCellularFlow(): Flow<Int> {
        return dataStore.data.map {
            it[Keys.VIDEO_QUALITY_CELLULAR] ?: VideoQuality.ORIGINAL_BITRATE
        }
    }

    override suspend fun setTranscodeMaxAudioChannels(channels: Int) {
        dataStore.edit { preferences -> preferences[Keys.TRANSCODE_MAX_AUDIO_CHANNELS] = channels }
    }

    override suspend fun getTranscodeMaxAudioChannels(): Int {
        return dataStore.data.first()[Keys.TRANSCODE_MAX_AUDIO_CHANNELS] ?: 6
    }

    override fun getTranscodeMaxAudioChannelsFlow(): Flow<Int> {
        return dataStore.data.map { it[Keys.TRANSCODE_MAX_AUDIO_CHANNELS] ?: 6 }
    }

    override suspend fun setAllowHdrPassthrough(allow: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ALLOW_HDR_PASSTHROUGH] = allow }
    }

    override suspend fun getAllowHdrPassthrough(): Boolean {
        return dataStore.data.first()[Keys.ALLOW_HDR_PASSTHROUGH] ?: true
    }

    override fun getAllowHdrPassthroughFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.ALLOW_HDR_PASSTHROUGH] ?: true }
    }

    override suspend fun setMusicQualityWifi(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.MUSIC_QUALITY_WIFI] = bitrate }
    }

    override suspend fun getMusicQualityWifi(): Int {
        return dataStore.data.first()[Keys.MUSIC_QUALITY_WIFI] ?: MusicQuality.ORIGINAL_BITRATE
    }

    override fun getMusicQualityWifiFlow(): Flow<Int> {
        return dataStore.data.map { it[Keys.MUSIC_QUALITY_WIFI] ?: MusicQuality.ORIGINAL_BITRATE }
    }

    override suspend fun setMusicQualityCellular(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.MUSIC_QUALITY_CELLULAR] = bitrate }
    }

    override suspend fun getMusicQualityCellular(): Int {
        return dataStore.data.first()[Keys.MUSIC_QUALITY_CELLULAR]
            ?: MusicQuality.CELLULAR_DEFAULT_BITRATE
    }

    override fun getMusicQualityCellularFlow(): Flow<Int> {
        return dataStore.data.map {
            it[Keys.MUSIC_QUALITY_CELLULAR] ?: MusicQuality.CELLULAR_DEFAULT_BITRATE
        }
    }

    override suspend fun setNeverTranscode(never: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.NEVER_TRANSCODE] = never }
    }

    override suspend fun getNeverTranscode(): Boolean {
        return dataStore.data.first()[Keys.NEVER_TRANSCODE] ?: false
    }

    override fun getNeverTranscodeFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.NEVER_TRANSCODE] ?: false }
    }

    override suspend fun setMusicNeverTranscode(never: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.MUSIC_NEVER_TRANSCODE] = never }
    }

    override fun getMusicNeverTranscodeFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.MUSIC_NEVER_TRANSCODE] ?: false }
    }

    override suspend fun setRememberPlayHistory(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.REMEMBER_PLAY_HISTORY] = enabled }
    }

    override suspend fun getRememberPlayHistory(): Boolean {
        return dataStore.data.first()[Keys.REMEMBER_PLAY_HISTORY] ?: true
    }

    override fun getRememberPlayHistoryFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.REMEMBER_PLAY_HISTORY] ?: true }
    }

    override suspend fun setSyncPlayHistory(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SYNC_PLAY_HISTORY] = enabled }
    }

    override suspend fun getSyncPlayHistory(): Boolean {
        return dataStore.data.first()[Keys.SYNC_PLAY_HISTORY] ?: true
    }

    override fun getSyncPlayHistoryFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.SYNC_PLAY_HISTORY] ?: true }
    }

    override suspend fun setMusicSwipeToSkip(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.MUSIC_SWIPE_TO_SKIP] = enabled }
    }

    override fun getMusicSwipeToSkipFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.MUSIC_SWIPE_TO_SKIP] ?: true }
    }

    override suspend fun setLastFmPopularSort(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.LASTFM_POPULAR_SORT] = enabled }
    }

    override fun getLastFmPopularSortFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.LASTFM_POPULAR_SORT] ?: true }
    }

    override suspend fun setAbsSwipeToSkip(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ABS_SWIPE_TO_SKIP] = enabled }
    }

    override fun getAbsSwipeToSkipFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.ABS_SWIPE_TO_SKIP] ?: true }
    }

    override suspend fun setAbsChapterRegion(region: String) {
        dataStore.edit { preferences -> preferences[Keys.ABS_CHAPTER_REGION] = region }
    }

    override suspend fun getAbsChapterRegion(): String? =
        dataStore.data.first()[Keys.ABS_CHAPTER_REGION]

    override suspend fun setCombineLibrarySections(combine: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.COMBINE_LIBRARY_SECTIONS] = combine }
    }

    override suspend fun getCombineLibrarySections(): Boolean {
        return dataStore.data.first()[Keys.COMBINE_LIBRARY_SECTIONS] ?: false
    }

    override fun getCombineLibrarySectionsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.COMBINE_LIBRARY_SECTIONS] ?: false
        }
    }

    override suspend fun setHomeSortByDateAdded(sortByDateAdded: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.HOME_SORT_BY_DATE_ADDED] = sortByDateAdded
        }
    }

    override suspend fun getHomeSortByDateAdded(): Boolean {
        return dataStore.data.first()[Keys.HOME_SORT_BY_DATE_ADDED] ?: true
    }

    override fun getHomeSortByDateAddedFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.HOME_SORT_BY_DATE_ADDED] ?: true
        }
    }

    override suspend fun setMergeContinueWatchingNextUp(merge: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.MERGE_CONTINUE_WATCHING_NEXT_UP] = merge }
    }

    override suspend fun getMergeContinueWatchingNextUp(): Boolean {
        return dataStore.data.first()[Keys.MERGE_CONTINUE_WATCHING_NEXT_UP] ?: false
    }

    override fun getMergeContinueWatchingNextUpFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MERGE_CONTINUE_WATCHING_NEXT_UP] ?: false
        }
    }

    override suspend fun setNextUpMaxDays(days: Int) {
        dataStore.edit { preferences ->
            preferences[Keys.NEXT_UP_MAX_DAYS] = days.coerceIn(0, 9999)
        }
    }

    override suspend fun getNextUpMaxDays(): Int {
        val days = dataStore.data.first()[Keys.NEXT_UP_MAX_DAYS] ?: DEFAULT_NEXT_UP_MAX_DAYS
        return days.coerceIn(0, 9999)
    }

    override fun getNextUpMaxDaysFlow(): Flow<Int> {
        return dataStore.data.map { preferences ->
            (preferences[Keys.NEXT_UP_MAX_DAYS] ?: DEFAULT_NEXT_UP_MAX_DAYS).coerceIn(0, 9999)
        }
    }

    override suspend fun setNavigationDrawerEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.NAVIGATION_DRAWER_ENABLED] = enabled }
    }

    override suspend fun getNavigationDrawerEnabled(): Boolean {
        return dataStore.data.first()[Keys.NAVIGATION_DRAWER_ENABLED] ?: false
    }

    override fun getNavigationDrawerEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.NAVIGATION_DRAWER_ENABLED] ?: false
        }
    }

    override suspend fun setSideSheetEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SIDE_SHEET_ENABLED] = enabled }
    }

    override suspend fun getSideSheetEnabled(): Boolean {
        return dataStore.data.first()[Keys.SIDE_SHEET_ENABLED] ?: true
    }

    override fun getSideSheetEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SIDE_SHEET_ENABLED] ?: true }
    }

    override suspend fun setOnboardingFirstRunDone(done: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ONBOARDING_FIRST_RUN_DONE] = done }
    }

    override suspend fun getOnboardingFirstRunDone(): Boolean {
        return dataStore.data.first()[Keys.ONBOARDING_FIRST_RUN_DONE] ?: false
    }

    override suspend fun setDrawerLibrariesMode(mode: DrawerLibrariesMode) {
        dataStore.edit { preferences ->
            preferences[Keys.LIBRARIES_IN_DRAWER] = mode != DrawerLibrariesMode.OFF
            preferences[Keys.INDIVIDUAL_LIBRARIES_IN_DRAWER] = mode == DrawerLibrariesMode.EACH
        }
    }

    override fun getDrawerLibrariesModeFlow(): Flow<DrawerLibrariesMode> {
        return dataStore.data.map { preferences ->
            when {
                preferences[Keys.LIBRARIES_IN_DRAWER] != true -> DrawerLibrariesMode.OFF
                preferences[Keys.INDIVIDUAL_LIBRARIES_IN_DRAWER] == true -> DrawerLibrariesMode.EACH
                else -> DrawerLibrariesMode.SCREEN
            }
        }
    }

    override suspend fun setLiveTvViewOptions(options: LiveTvViewOptions) {
        dataStore.edit { preferences ->
            preferences[Keys.LIVE_TV_CHANNEL_SORT] = options.channelSort.value
            preferences[Keys.LIVE_TV_FAVORITES_FIRST] = options.favoritesFirst
            preferences[Keys.LIVE_TV_FAVORITES_ONLY] = options.favoritesOnly
            preferences[Keys.LIVE_TV_GUIDE_CATEGORIES] =
                options.guideCategories.joinToString(",") { it.name.lowercase() }
            preferences[Keys.LIVE_TV_COLOR_CODED_BACKGROUNDS] = options.colorCodedBackgrounds
            preferences[Keys.LIVE_TV_GUIDE_INDICATORS] =
                options.indicators.joinToString(",") { it.value }
        }
    }

    override fun getLiveTvViewOptionsFlow(): Flow<LiveTvViewOptions> {
        return dataStore.data.map { preferences ->
            val defaults = LiveTvViewOptions()
            LiveTvViewOptions(
                channelSort =
                    preferences[Keys.LIVE_TV_CHANNEL_SORT]?.let { ChannelSortOrder.fromValue(it) }
                        ?: defaults.channelSort,
                favoritesFirst =
                    preferences[Keys.LIVE_TV_FAVORITES_FIRST] ?: defaults.favoritesFirst,
                favoritesOnly = preferences[Keys.LIVE_TV_FAVORITES_ONLY] ?: defaults.favoritesOnly,
                guideCategories =
                    preferences[Keys.LIVE_TV_GUIDE_CATEGORIES]
                        ?.split(",")
                        ?.mapNotNull { name ->
                            ProgramCategory.entries.find { it.name.lowercase() == name }
                        }
                        ?.toSet()
                        ?.ifEmpty { null } ?: defaults.guideCategories,
                colorCodedBackgrounds =
                    preferences[Keys.LIVE_TV_COLOR_CODED_BACKGROUNDS]
                        ?: defaults.colorCodedBackgrounds,
                indicators =
                    preferences[Keys.LIVE_TV_GUIDE_INDICATORS]
                        ?.split(",")
                        ?.mapNotNull { GuideIndicator.fromValue(it) }
                        ?.toSet() ?: defaults.indicators,
            )
        }
    }

    override suspend fun setSkipIntroMode(mode: SkipMode) {
        dataStore.edit { it[Keys.SKIP_INTRO_MODE] = mode.name }
    }

    override suspend fun getSkipIntroMode(): SkipMode {
        val prefs = dataStore.data.first()
        prefs[Keys.SKIP_INTRO_MODE]?.let {
            return SkipMode.fromString(it)
        }
        // Migrate from legacy boolean: true → BUTTON, false → DISABLED
        return if (prefs[Keys.SKIP_INTRO_ENABLED_LEGACY] == false) SkipMode.DISABLED
        else SkipMode.BUTTON
    }

    override suspend fun setSkipOutroMode(mode: SkipMode) {
        dataStore.edit { it[Keys.SKIP_OUTRO_MODE] = mode.name }
    }

    override suspend fun getSkipOutroMode(): SkipMode {
        val prefs = dataStore.data.first()
        prefs[Keys.SKIP_OUTRO_MODE]?.let {
            return SkipMode.fromString(it)
        }
        return if (prefs[Keys.SKIP_OUTRO_ENABLED_LEGACY] == false) SkipMode.DISABLED
        else SkipMode.BUTTON
    }

    override suspend fun setThemeMode(mode: String) {
        dataStore.edit { preferences -> preferences[Keys.THEME_MODE] = mode }
    }

    override suspend fun getThemeMode(): String {
        return dataStore.data.first()[Keys.THEME_MODE] ?: "SYSTEM"
    }

    override fun getThemeModeFlow(): Flow<String> {
        return dataStore.data.map { preferences -> preferences[Keys.THEME_MODE] ?: "SYSTEM" }
    }

    override fun getDynamicColorsFlow(): Flow<Boolean> =
        dataStore.data.map { it[Keys.DYNAMIC_COLORS] ?: true }

    override fun getAutoPlayFlow(): Flow<Boolean> =
        dataStore.data.map { it[Keys.AUTO_PLAY] ?: true }

    override fun getSkipIntroModeFlow(): Flow<SkipMode> =
        dataStore.data.map { prefs ->
            prefs[Keys.SKIP_INTRO_MODE]?.let { SkipMode.fromString(it) }
                ?: if (prefs[Keys.SKIP_INTRO_ENABLED_LEGACY] == false) SkipMode.DISABLED
                else SkipMode.BUTTON
        }

    override fun getSkipOutroModeFlow(): Flow<SkipMode> =
        dataStore.data.map { prefs ->
            prefs[Keys.SKIP_OUTRO_MODE]?.let { SkipMode.fromString(it) }
                ?: if (prefs[Keys.SKIP_OUTRO_ENABLED_LEGACY] == false) SkipMode.DISABLED
                else SkipMode.BUTTON
        }

    private fun segmentSkipModeKey(type: AfinitySegmentType): Preferences.Key<String>? =
        when (type) {
            AfinitySegmentType.RECAP -> Keys.SKIP_RECAP_MODE
            AfinitySegmentType.PREVIEW -> Keys.SKIP_PREVIEW_MODE
            AfinitySegmentType.COMMERCIAL -> Keys.SKIP_COMMERCIAL_MODE
            else -> null
        }

    override suspend fun setSegmentSkipMode(type: AfinitySegmentType, mode: SkipMode) {
        when (type) {
            AfinitySegmentType.INTRO -> setSkipIntroMode(mode)
            AfinitySegmentType.OUTRO -> setSkipOutroMode(mode)
            else -> {
                val key = segmentSkipModeKey(type) ?: return
                dataStore.edit { it[key] = mode.name }
            }
        }
    }

    override suspend fun getSegmentSkipMode(type: AfinitySegmentType): SkipMode =
        when (type) {
            AfinitySegmentType.INTRO -> getSkipIntroMode()
            AfinitySegmentType.OUTRO -> getSkipOutroMode()
            else -> {
                val key = segmentSkipModeKey(type)
                key?.let { dataStore.data.first()[it] }?.let { SkipMode.fromString(it) }
                    ?: SkipMode.DISABLED
            }
        }

    override fun getSegmentSkipModeFlow(type: AfinitySegmentType): Flow<SkipMode> =
        when (type) {
            AfinitySegmentType.INTRO -> getSkipIntroModeFlow()
            AfinitySegmentType.OUTRO -> getSkipOutroModeFlow()
            else -> {
                val key = segmentSkipModeKey(type)
                dataStore.data.map { prefs ->
                    key?.let { prefs[it] }?.let { SkipMode.fromString(it) } ?: SkipMode.DISABLED
                }
            }
        }

    override suspend fun setDynamicColors(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.DYNAMIC_COLORS] = enabled }
    }

    override suspend fun getDynamicColors(): Boolean {
        return dataStore.data.first()[Keys.DYNAMIC_COLORS] ?: true
    }

    override suspend fun setGridLayout(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.GRID_LAYOUT] = enabled }
    }

    override suspend fun getGridLayout(): Boolean {
        return dataStore.data.first()[Keys.GRID_LAYOUT] ?: true
    }

    override suspend fun setDownloadOverWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.DOWNLOAD_WIFI_ONLY] = wifiOnly }
    }

    override suspend fun getDownloadOverWifiOnly(): Boolean {
        return dataStore.data.first()[Keys.DOWNLOAD_WIFI_ONLY] ?: true
    }

    override fun getDownloadWifiOnlyFlow(): Flow<Boolean> =
        dataStore.data.map { it[Keys.DOWNLOAD_WIFI_ONLY] ?: true }

    override suspend fun setDownloadQuality(quality: String) {
        dataStore.edit { preferences -> preferences[Keys.DOWNLOAD_QUALITY] = quality }
    }

    override suspend fun getDownloadQuality(): String {
        return dataStore.data.first()[Keys.DOWNLOAD_QUALITY] ?: "720p"
    }

    override suspend fun setVideoDownloadQuality(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.VIDEO_DOWNLOAD_QUALITY] = bitrate }
    }

    override suspend fun getVideoDownloadQuality(): Int {
        return dataStore.data.first()[Keys.VIDEO_DOWNLOAD_QUALITY] ?: VideoQuality.ORIGINAL_BITRATE
    }

    override fun getVideoDownloadQualityFlow(): Flow<Int> =
        dataStore.data.map { it[Keys.VIDEO_DOWNLOAD_QUALITY] ?: VideoQuality.ORIGINAL_BITRATE }

    override suspend fun setMusicDownloadQuality(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.MUSIC_DOWNLOAD_QUALITY] = bitrate }
    }

    override suspend fun getMusicDownloadQuality(): Int {
        return dataStore.data.first()[Keys.MUSIC_DOWNLOAD_QUALITY] ?: MusicQuality.ORIGINAL_BITRATE
    }

    override fun getMusicDownloadQualityFlow(): Flow<Int> =
        dataStore.data.map { it[Keys.MUSIC_DOWNLOAD_QUALITY] ?: MusicQuality.ORIGINAL_BITRATE }

    override suspend fun setMaxDownloads(maxDownloads: Int) {
        dataStore.edit { preferences -> preferences[Keys.MAX_DOWNLOADS] = maxDownloads }
    }

    override suspend fun getMaxDownloads(): Int {
        return dataStore.data.first()[Keys.MAX_DOWNLOADS] ?: 3
    }

    override fun getMaxDownloadsFlow(): Flow<Int> =
        dataStore.data.map { it[Keys.MAX_DOWNLOADS] ?: 3 }

    override suspend fun setDownloadStorageVolumeId(volumeId: String) {
        dataStore.edit { preferences -> preferences[Keys.DOWNLOAD_STORAGE_VOLUME_ID] = volumeId }
    }

    override suspend fun getDownloadStorageVolumeId(): String {
        return dataStore.data.first()[Keys.DOWNLOAD_STORAGE_VOLUME_ID] ?: "primary"
    }

    override fun getDownloadStorageVolumeIdFlow(): Flow<String> =
        dataStore.data.map { it[Keys.DOWNLOAD_STORAGE_VOLUME_ID] ?: "primary" }

    override suspend fun setSyncEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SYNC_ENABLED] = enabled }
    }

    override suspend fun getSyncEnabled(): Boolean {
        return dataStore.data.first()[Keys.SYNC_ENABLED] ?: true
    }

    override suspend fun setSyncInterval(intervalMinutes: Int) {
        dataStore.edit { preferences -> preferences[Keys.SYNC_INTERVAL] = intervalMinutes }
    }

    override suspend fun getSyncInterval(): Int {
        return dataStore.data.first()[Keys.SYNC_INTERVAL] ?: 30
    }

    override suspend fun setLastSyncTime(timestamp: Long) {
        dataStore.edit { preferences -> preferences[Keys.LAST_SYNC_TIME] = timestamp }
    }

    override suspend fun getLastSyncTime(): Long {
        return dataStore.data.first()[Keys.LAST_SYNC_TIME] ?: 0L
    }

    override suspend fun setCrashReporting(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.CRASH_REPORTING] = enabled }
    }

    override suspend fun getCrashReporting(): Boolean {
        return dataStore.data.first()[Keys.CRASH_REPORTING] ?: true
    }

    override suspend fun setUsageAnalytics(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.USAGE_ANALYTICS] = enabled }
    }

    override suspend fun getUsageAnalytics(): Boolean {
        return dataStore.data.first()[Keys.USAGE_ANALYTICS] ?: true
    }

    override suspend fun setOfflineMode(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.OFFLINE_MODE] = enabled }
    }

    override suspend fun getOfflineMode(): Boolean {
        return dataStore.data.first()[Keys.OFFLINE_MODE] ?: false
    }

    override fun getOfflineModeFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.OFFLINE_MODE] ?: false }
    }

    override suspend fun setNotificationPermissionDeclined(declined: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.NOTIFICATION_PERMISSION_DECLINED] = declined
        }
    }

    override suspend fun getNotificationPermissionDeclined(): Boolean {
        return dataStore.data.first()[Keys.NOTIFICATION_PERMISSION_DECLINED] ?: false
    }

    override suspend fun setLockdownNoticeSeen(seen: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.LOCKDOWN_NOTICE_SEEN] = seen }
    }

    override fun getLockdownNoticeSeenFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.LOCKDOWN_NOTICE_SEEN] ?: false
        }
    }

    override suspend fun setBackStartsScreensaver(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.BACK_STARTS_SCREENSAVER] = enabled }
    }

    override fun getBackStartsScreensaverFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.BACK_STARTS_SCREENSAVER] ?: true
        }
    }

    override suspend fun setCastHevcEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.CAST_HEVC_ENABLED] = enabled }
    }

    override suspend fun getCastHevcEnabled(): Boolean {
        return dataStore.data.first()[Keys.CAST_HEVC_ENABLED] ?: false
    }

    override fun getCastHevcEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { it[Keys.CAST_HEVC_ENABLED] ?: false }
    }

    override suspend fun setCastMaxBitrate(bitrate: Int) {
        dataStore.edit { preferences -> preferences[Keys.CAST_MAX_BITRATE] = bitrate }
    }

    override suspend fun getCastMaxBitrate(): Int {
        return dataStore.data.first()[Keys.CAST_MAX_BITRATE] ?: 16_000_000
    }

    override fun getCastMaxBitrateFlow(): Flow<Int> {
        return dataStore.data.map { it[Keys.CAST_MAX_BITRATE] ?: 16_000_000 }
    }

    override suspend fun setBufferSizeMb(sizeMb: Int) {
        dataStore.edit { preferences -> preferences[Keys.BUFFER_SIZE_MB] = sizeMb }
    }

    override suspend fun getBufferSizeMb(): Int {
        return dataStore.data.first()[Keys.BUFFER_SIZE_MB] ?: 64
    }

    override fun getBufferSizeMbFlow(): Flow<Int> {
        return dataStore.data.map { it[Keys.BUFFER_SIZE_MB] ?: 64 }
    }

    override suspend fun clearAllPreferences() {
        dataStore.edit { preferences -> preferences.clear() }
    }

    override suspend fun clearServerPreferences() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.CURRENT_SERVER_ID)
            preferences.remove(Keys.CURRENT_USER_ID)
            preferences.remove(Keys.REMEMBER_LOGIN)
        }
    }

    override suspend fun clearUserPreferences() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.CURRENT_USER_ID)
            preferences.remove(Keys.LAST_SYNC_TIME)
        }
    }

    override val useExoPlayer: Flow<Boolean> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[Keys.USE_EXO_PLAYER] ?: deviceFeatures.exoPlayerByDefault
            }

    override suspend fun setUseExoPlayer(value: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.USE_EXO_PLAYER] = value }
    }

    override suspend fun setMpvHwDec(hwDec: MpvHwDec) {
        dataStore.edit { preferences -> preferences[Keys.MPV_HW_DEC] = hwDec.value }
    }

    override suspend fun getMpvHwDec(): MpvHwDec {
        return dataStore.data.first()[Keys.MPV_HW_DEC]?.let { MpvHwDec.fromValue(it) }
            ?: MpvHwDec.default
    }

    override fun getMpvHwDecFlow(): Flow<MpvHwDec> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_HW_DEC]?.let { MpvHwDec.fromValue(it) } ?: MpvHwDec.default
        }
    }

    override suspend fun setMpvVideoOutput(videoOutput: MpvVideoOutput) {
        dataStore.edit { preferences -> preferences[Keys.MPV_VIDEO_OUTPUT] = videoOutput.value }
    }

    override suspend fun getMpvVideoOutput(): MpvVideoOutput {
        return dataStore.data.first()[Keys.MPV_VIDEO_OUTPUT]?.let { MpvVideoOutput.fromValue(it) }
            ?: MpvVideoOutput.default
    }

    override fun getMpvVideoOutputFlow(): Flow<MpvVideoOutput> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_VIDEO_OUTPUT]?.let { MpvVideoOutput.fromValue(it) }
                ?: MpvVideoOutput.default
        }
    }

    override suspend fun setMpvAudioOutput(audioOutput: MpvAudioOutput) {
        dataStore.edit { preferences -> preferences[Keys.MPV_AUDIO_OUTPUT] = audioOutput.value }
    }

    override suspend fun getMpvAudioOutput(): MpvAudioOutput {
        return dataStore.data.first()[Keys.MPV_AUDIO_OUTPUT]?.let { MpvAudioOutput.fromValue(it) }
            ?: MpvAudioOutput.default
    }

    override fun getMpvAudioOutputFlow(): Flow<MpvAudioOutput> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_AUDIO_OUTPUT]?.let { MpvAudioOutput.fromValue(it) }
                ?: MpvAudioOutput.default
        }
    }

    override suspend fun setAssRenderMode(mode: AssRenderMode) {
        dataStore.edit { preferences -> preferences[Keys.ASS_RENDER_MODE] = mode.value }
    }

    override suspend fun getAssRenderMode(): AssRenderMode {
        return dataStore.data.first()[Keys.ASS_RENDER_MODE]?.let { AssRenderMode.fromValue(it) }
            ?: AssRenderMode.default
    }

    override fun getAssRenderModeFlow(): Flow<AssRenderMode> {
        return dataStore.data.map { preferences ->
            preferences[Keys.ASS_RENDER_MODE]?.let { AssRenderMode.fromValue(it) }
                ?: AssRenderMode.default
        }
    }

    override suspend fun setSurroundPassthrough(mode: SurroundPassthrough) {
        dataStore.edit { preferences -> preferences[Keys.SURROUND_PASSTHROUGH] = mode.value }
    }

    override fun getSurroundPassthroughFlow(): Flow<SurroundPassthrough> {
        return dataStore.data.map { preferences ->
            preferences[Keys.SURROUND_PASSTHROUGH]?.let { SurroundPassthrough.fromValue(it) }
                ?: SurroundPassthrough.default
        }
    }

    override suspend fun setMpvHdrOutput(hdrOutput: MpvHdrOutput) {
        dataStore.edit { preferences -> preferences[Keys.MPV_HDR_OUTPUT] = hdrOutput.value }
    }

    override suspend fun getMpvHdrOutput(): MpvHdrOutput {
        return dataStore.data.first()[Keys.MPV_HDR_OUTPUT]?.let { MpvHdrOutput.fromValue(it) }
            ?: MpvHdrOutput.default
    }

    override fun getMpvHdrOutputFlow(): Flow<MpvHdrOutput> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_HDR_OUTPUT]?.let { MpvHdrOutput.fromValue(it) }
                ?: MpvHdrOutput.default
        }
    }

    override suspend fun setMpvToneMapping(toneMapping: MpvToneMapping) {
        dataStore.edit { preferences -> preferences[Keys.MPV_TONE_MAPPING] = toneMapping.value }
    }

    override suspend fun getMpvToneMapping(): MpvToneMapping {
        return dataStore.data.first()[Keys.MPV_TONE_MAPPING]?.let { MpvToneMapping.fromValue(it) }
            ?: MpvToneMapping.default
    }

    override fun getMpvToneMappingFlow(): Flow<MpvToneMapping> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_TONE_MAPPING]?.let { MpvToneMapping.fromValue(it) }
                ?: MpvToneMapping.default
        }
    }

    override suspend fun setMpvHdrPeakDetection(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.MPV_HDR_PEAK_DETECTION] = enabled }
    }

    override suspend fun getMpvHdrPeakDetection(): Boolean {
        return dataStore.data.first()[Keys.MPV_HDR_PEAK_DETECTION] ?: true
    }

    override fun getMpvHdrPeakDetectionFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.MPV_HDR_PEAK_DETECTION] ?: true
        }
    }

    override suspend fun setPreferredAudioLanguage(language: String) {
        dataStore.edit { preferences -> preferences[Keys.PREFERRED_AUDIO_LANGUAGE] = language }
    }

    override suspend fun getPreferredAudioLanguage(): String {
        return dataStore.data.first()[Keys.PREFERRED_AUDIO_LANGUAGE]
            ?: TrackSelection.FOLLOW_SERVER_LANGUAGE
    }

    override fun getPreferredAudioLanguageFlow(): Flow<String> {
        return dataStore.data.map { preferences ->
            preferences[Keys.PREFERRED_AUDIO_LANGUAGE] ?: TrackSelection.FOLLOW_SERVER_LANGUAGE
        }
    }

    override suspend fun setPreferredSubtitleLanguage(language: String) {
        dataStore.edit { preferences -> preferences[Keys.PREFERRED_SUBTITLE_LANGUAGE] = language }
    }

    override suspend fun getPreferredSubtitleLanguage(): String {
        return dataStore.data.first()[Keys.PREFERRED_SUBTITLE_LANGUAGE]
            ?: TrackSelection.FOLLOW_SERVER_LANGUAGE
    }

    override fun getPreferredSubtitleLanguageFlow(): Flow<String> {
        return dataStore.data.map { preferences ->
            preferences[Keys.PREFERRED_SUBTITLE_LANGUAGE] ?: TrackSelection.FOLLOW_SERVER_LANGUAGE
        }
    }

    override suspend fun setSubtitleModeOverride(mode: String) {
        dataStore.edit { preferences -> preferences[Keys.SUBTITLE_MODE_OVERRIDE] = mode }
    }

    override suspend fun getSubtitleModeOverride(): String {
        return dataStore.data.first()[Keys.SUBTITLE_MODE_OVERRIDE] ?: ""
    }

    override fun getSubtitleModeOverrideFlow(): Flow<String> {
        return dataStore.data.map { preferences -> preferences[Keys.SUBTITLE_MODE_OVERRIDE] ?: "" }
    }

    override suspend fun setPreferSdhSubtitles(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.PREFER_SDH_SUBTITLES] = enabled }
    }

    override suspend fun getPreferSdhSubtitles(): Boolean {
        return dataStore.data.first()[Keys.PREFER_SDH_SUBTITLES] ?: false
    }

    override fun getPreferSdhSubtitlesFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.PREFER_SDH_SUBTITLES] ?: false }
    }

    override suspend fun setPipGestureEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.PIP_GESTURE_ENABLED] = enabled }
    }

    override suspend fun getPipGestureEnabled(): Boolean {
        return dataStore.data.first()[Keys.PIP_GESTURE_ENABLED] ?: false
    }

    override fun getPipGestureEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.PIP_GESTURE_ENABLED] ?: false }
    }

    override suspend fun setPipBackgroundPlay(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.PIP_BACKGROUND_PLAY] = enabled }
    }

    override suspend fun getPipBackgroundPlay(): Boolean {
        return dataStore.data.first()[Keys.PIP_BACKGROUND_PLAY] ?: true
    }

    override fun getPipBackgroundPlayFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.PIP_BACKGROUND_PLAY] ?: true }
    }

    override suspend fun setUpdateCheckFrequency(hours: Int) {
        dataStore.edit { preferences -> preferences[Keys.UPDATE_CHECK_FREQUENCY] = hours }
    }

    override suspend fun getUpdateCheckFrequency(): Int {
        return dataStore.data.first()[Keys.UPDATE_CHECK_FREQUENCY] ?: -1
    }

    override fun getUpdateCheckFrequencyFlow(): Flow<Int> {
        return dataStore.data.map { preferences -> preferences[Keys.UPDATE_CHECK_FREQUENCY] ?: -1 }
    }

    override suspend fun setLastUpdateCheck(timestamp: Long) {
        dataStore.edit { preferences -> preferences[Keys.LAST_UPDATE_CHECK] = timestamp }
    }

    override suspend fun getLastUpdateCheck(): Long {
        return dataStore.data.first()[Keys.LAST_UPDATE_CHECK] ?: 0L
    }

    override suspend fun setLastCacheInvalidatedAt(timestamp: Long) {
        dataStore.edit { preferences -> preferences[Keys.LAST_CACHE_INVALIDATED] = timestamp }
    }

    override suspend fun getLastCacheInvalidatedAt(): Long {
        return dataStore.data.first()[Keys.LAST_CACHE_INVALIDATED] ?: 0L
    }

    override suspend fun setSubtitlePreferences(preferences: SubtitlePreferences) {
        dataStore.edit { prefs ->
            prefs[Keys.SUBTITLE_TEXT_COLOR] = preferences.textColor
            prefs[Keys.SUBTITLE_TEXT_SIZE] = preferences.textSize.toString()
            prefs[Keys.SUBTITLE_BOLD] = preferences.bold
            prefs[Keys.SUBTITLE_ITALIC] = preferences.italic
            prefs[Keys.SUBTITLE_OUTLINE_STYLE] = preferences.outlineStyle.name
            prefs[Keys.SUBTITLE_OUTLINE_COLOR] = preferences.outlineColor
            prefs[Keys.SUBTITLE_OUTLINE_SIZE] = preferences.outlineSize.toString()
            prefs[Keys.SUBTITLE_BACKGROUND_COLOR] = preferences.backgroundColor
            prefs[Keys.SUBTITLE_WINDOW_COLOR] = preferences.windowColor
            prefs[Keys.SUBTITLE_VERTICAL_POSITION] = preferences.verticalPosition.name
            prefs[Keys.SUBTITLE_HORIZONTAL_ALIGNMENT] = preferences.horizontalAlignment.name
        }
    }

    override suspend fun getSubtitlePreferences(): SubtitlePreferences {
        val prefs = dataStore.data.first()
        return SubtitlePreferences(
            textColor = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: Color.WHITE,
            textSize = prefs[Keys.SUBTITLE_TEXT_SIZE]?.toFloatOrNull() ?: 1.0f,
            bold = prefs[Keys.SUBTITLE_BOLD] ?: false,
            italic = prefs[Keys.SUBTITLE_ITALIC] ?: false,
            outlineStyle =
                prefs[Keys.SUBTITLE_OUTLINE_STYLE]?.let { SubtitleOutlineStyle.fromString(it) }
                    ?: SubtitleOutlineStyle.NONE,
            outlineColor = prefs[Keys.SUBTITLE_OUTLINE_COLOR] ?: Color.BLACK,
            outlineSize = prefs[Keys.SUBTITLE_OUTLINE_SIZE]?.toFloatOrNull() ?: 0f,
            backgroundColor = prefs[Keys.SUBTITLE_BACKGROUND_COLOR] ?: Color.TRANSPARENT,
            windowColor = prefs[Keys.SUBTITLE_WINDOW_COLOR] ?: Color.TRANSPARENT,
            verticalPosition =
                prefs[Keys.SUBTITLE_VERTICAL_POSITION]?.let {
                    SubtitleVerticalPosition.fromString(it)
                } ?: SubtitleVerticalPosition.BOTTOM,
            horizontalAlignment =
                prefs[Keys.SUBTITLE_HORIZONTAL_ALIGNMENT]?.let {
                    SubtitleHorizontalAlignment.fromString(it)
                } ?: SubtitleHorizontalAlignment.CENTER,
        )
    }

    override fun getSubtitlePreferencesFlow(): Flow<SubtitlePreferences> {
        return dataStore.data.map { prefs ->
            SubtitlePreferences(
                textColor = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: Color.WHITE,
                textSize = prefs[Keys.SUBTITLE_TEXT_SIZE]?.toFloatOrNull() ?: 1.0f,
                bold = prefs[Keys.SUBTITLE_BOLD] ?: false,
                italic = prefs[Keys.SUBTITLE_ITALIC] ?: false,
                outlineStyle =
                    prefs[Keys.SUBTITLE_OUTLINE_STYLE]?.let { SubtitleOutlineStyle.fromString(it) }
                        ?: SubtitleOutlineStyle.NONE,
                outlineColor = prefs[Keys.SUBTITLE_OUTLINE_COLOR] ?: Color.BLACK,
                outlineSize = prefs[Keys.SUBTITLE_OUTLINE_SIZE]?.toFloatOrNull() ?: 0f,
                backgroundColor = prefs[Keys.SUBTITLE_BACKGROUND_COLOR] ?: Color.TRANSPARENT,
                windowColor = prefs[Keys.SUBTITLE_WINDOW_COLOR] ?: Color.TRANSPARENT,
                verticalPosition =
                    prefs[Keys.SUBTITLE_VERTICAL_POSITION]?.let {
                        SubtitleVerticalPosition.fromString(it)
                    } ?: SubtitleVerticalPosition.BOTTOM,
                horizontalAlignment =
                    prefs[Keys.SUBTITLE_HORIZONTAL_ALIGNMENT]?.let {
                        SubtitleHorizontalAlignment.fromString(it)
                    } ?: SubtitleHorizontalAlignment.CENTER,
            )
        }
    }

    override suspend fun setLogoAutoHide(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.LOGO_AUTO_HIDE] = enabled }
    }

    override suspend fun getLogoAutoHide(): Boolean {
        return dataStore.data.first()[Keys.LOGO_AUTO_HIDE] ?: true
    }

    override fun getLogoAutoHideFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.LOGO_AUTO_HIDE] ?: true }
    }

    override suspend fun setPauseScreenEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.PAUSE_SCREEN_ENABLED] = enabled }
    }

    override suspend fun getPauseScreenEnabled(): Boolean {
        return dataStore.data.first()[Keys.PAUSE_SCREEN_ENABLED] ?: false
    }

    override fun getPauseScreenEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.PAUSE_SCREEN_ENABLED] ?: false }
    }

    override suspend fun setPauseScreenDelaySeconds(seconds: Int) {
        dataStore.edit { preferences ->
            preferences[Keys.PAUSE_SCREEN_DELAY_SECONDS] = seconds.coerceIn(0, 5)
        }
    }

    override suspend fun getPauseScreenDelaySeconds(): Int {
        return (dataStore.data.first()[Keys.PAUSE_SCREEN_DELAY_SECONDS] ?: 0).coerceIn(0, 5)
    }

    override fun getPauseScreenDelaySecondsFlow(): Flow<Int> {
        return dataStore.data.map { preferences ->
            (preferences[Keys.PAUSE_SCREEN_DELAY_SECONDS] ?: 0).coerceIn(0, 5)
        }
    }

    override suspend fun setSeekBackStep(step: SeekStep) {
        dataStore.edit { preferences -> preferences[Keys.SEEK_BACK_SECONDS] = step.seconds }
    }

    override suspend fun getSeekBackStep(): SeekStep = getSeekBackStepFlow().first()

    override fun getSeekBackStepFlow(): Flow<SeekStep> {
        return dataStore.data.map { preferences ->
            SeekStep.fromSeconds(preferences[Keys.SEEK_BACK_SECONDS], SeekStep.defaultBack)
        }
    }

    override suspend fun setSeekForwardStep(step: SeekStep) {
        dataStore.edit { preferences -> preferences[Keys.SEEK_FORWARD_SECONDS] = step.seconds }
    }

    override suspend fun getSeekForwardStep(): SeekStep = getSeekForwardStepFlow().first()

    override fun getSeekForwardStepFlow(): Flow<SeekStep> {
        return dataStore.data.map { preferences ->
            SeekStep.fromSeconds(preferences[Keys.SEEK_FORWARD_SECONDS], SeekStep.defaultForward)
        }
    }

    override suspend fun setChapterSkipGesture(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.CHAPTER_SKIP_GESTURE] = enabled }
    }

    override suspend fun getChapterSkipGesture(): Boolean {
        return dataStore.data.first()[Keys.CHAPTER_SKIP_GESTURE] ?: true
    }

    override fun getChapterSkipGestureFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.CHAPTER_SKIP_GESTURE] ?: true }
    }

    override suspend fun setSwapGestureIndicators(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SWAP_GESTURE_INDICATORS] = enabled }
    }

    override suspend fun getSwapGestureIndicators(): Boolean {
        return dataStore.data.first()[Keys.SWAP_GESTURE_INDICATORS] ?: false
    }

    override fun getSwapGestureIndicatorsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.SWAP_GESTURE_INDICATORS] ?: false
        }
    }

    override suspend fun getAbsSort(key: String): String? {
        return dataStore.data.first()[stringPreferencesKey("abs_sort_$key")]
    }

    override suspend fun setAbsSort(key: String, value: String) {
        dataStore.edit { preferences -> preferences[stringPreferencesKey("abs_sort_$key")] = value }
    }

    override suspend fun getAbsMatchProvider(): String? =
        dataStore.data.first()[Keys.ABS_MATCH_PROVIDER]

    override suspend fun setAbsMatchProvider(provider: String) {
        dataStore.edit { preferences -> preferences[Keys.ABS_MATCH_PROVIDER] = provider }
    }

    override suspend fun getAbsCoverProvider(): String? =
        dataStore.data.first()[Keys.ABS_COVER_PROVIDER]

    override suspend fun setAbsCoverProvider(provider: String) {
        dataStore.edit { preferences -> preferences[Keys.ABS_COVER_PROVIDER] = provider }
    }

    override suspend fun getAbsNewEpisodeLimit(): Int? =
        dataStore.data.first()[Keys.ABS_NEW_EPISODE_LIMIT]

    override suspend fun setAbsNewEpisodeLimit(limit: Int) {
        dataStore.edit { preferences -> preferences[Keys.ABS_NEW_EPISODE_LIMIT] = limit }
    }

    override suspend fun getAbsMatchSkippedFields(): Set<String> =
        dataStore.data.first()[Keys.ABS_MATCH_SKIPPED_FIELDS].orEmpty()

    override suspend fun setAbsMatchSkippedFields(fields: Set<String>) {
        dataStore.edit { preferences -> preferences[Keys.ABS_MATCH_SKIPPED_FIELDS] = fields }
    }

    override suspend fun setSeekGestureEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.GESTURE_SEEK_ENABLED] = enabled }
    }

    override suspend fun getSeekGestureEnabled(): Boolean {
        return dataStore.data.first()[Keys.GESTURE_SEEK_ENABLED] ?: true
    }

    override fun getSeekGestureEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.GESTURE_SEEK_ENABLED] ?: true }
    }

    override suspend fun setBrightnessGestureEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.GESTURE_BRIGHTNESS_ENABLED] = enabled }
    }

    override suspend fun getBrightnessGestureEnabled(): Boolean {
        return dataStore.data.first()[Keys.GESTURE_BRIGHTNESS_ENABLED] ?: true
    }

    override fun getBrightnessGestureEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.GESTURE_BRIGHTNESS_ENABLED] ?: true
        }
    }

    override suspend fun setVolumeGestureEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.GESTURE_VOLUME_ENABLED] = enabled }
    }

    override suspend fun getVolumeGestureEnabled(): Boolean {
        return dataStore.data.first()[Keys.GESTURE_VOLUME_ENABLED] ?: true
    }

    override fun getVolumeGestureEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.GESTURE_VOLUME_ENABLED] ?: true
        }
    }

    override suspend fun setHoldSpeedGestureEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.GESTURE_HOLD_SPEED_ENABLED] = enabled }
    }

    override suspend fun getHoldSpeedGestureEnabled(): Boolean {
        return dataStore.data.first()[Keys.GESTURE_HOLD_SPEED_ENABLED] ?: true
    }

    override fun getHoldSpeedGestureEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.GESTURE_HOLD_SPEED_ENABLED] ?: true
        }
    }

    override suspend fun setDefaultVideoZoomMode(mode: VideoZoomMode) {
        dataStore.edit { preferences -> preferences[Keys.VIDEO_ZOOM_MODE] = mode.value }
    }

    override suspend fun getDefaultVideoZoomMode(): VideoZoomMode {
        return dataStore.data.first()[Keys.VIDEO_ZOOM_MODE]?.let { VideoZoomMode.fromInt(it) }
            ?: VideoZoomMode.FIT
    }

    override fun getDefaultVideoZoomModeFlow(): Flow<VideoZoomMode> {
        return dataStore.data.map { preferences ->
            preferences[Keys.VIDEO_ZOOM_MODE]?.let { VideoZoomMode.fromInt(it) }
                ?: VideoZoomMode.FIT
        }
    }

    override suspend fun setEpisodeLayout(layout: EpisodeLayout) {
        dataStore.edit { preferences -> preferences[Keys.EPISODE_LAYOUT] = layout.value }
    }

    override suspend fun getEpisodeLayout(): EpisodeLayout {
        return dataStore.data.first()[Keys.EPISODE_LAYOUT]?.let { EpisodeLayout.fromValue(it) }
            ?: EpisodeLayout.HORIZONTAL
    }

    override fun getEpisodeLayoutFlow(): Flow<EpisodeLayout> {
        return dataStore.data.map { preferences ->
            preferences[Keys.EPISODE_LAYOUT]?.let { EpisodeLayout.fromValue(it) }
                ?: EpisodeLayout.HORIZONTAL
        }
    }

    override suspend fun setDetailLayout(layout: DetailLayout) {
        dataStore.edit { preferences -> preferences[Keys.DETAIL_LAYOUT] = layout.value }
    }

    override fun getDetailLayoutFlow(): Flow<DetailLayout> {
        return dataStore.data.map { preferences ->
            preferences[Keys.DETAIL_LAYOUT]?.let { DetailLayout.fromValue(it) }
                ?: DetailLayout.CLASSIC
        }
    }

    override suspend fun setFavoritesLayout(layout: FavoritesLayout) {
        dataStore.edit { preferences -> preferences[Keys.FAVORITES_LAYOUT] = layout.value }
    }

    override fun getFavoritesLayoutFlow(): Flow<FavoritesLayout> {
        return dataStore.data.map { preferences ->
            preferences[Keys.FAVORITES_LAYOUT]?.let { FavoritesLayout.fromValue(it) }
                ?: FavoritesLayout.ROWS
        }
    }

    override suspend fun setCardSize(size: CardSize) {
        dataStore.edit { preferences -> preferences[Keys.CARD_SIZE] = size.value }
    }

    override fun getCardSizeFlow(): Flow<CardSize> {
        return dataStore.data.map { preferences ->
            preferences[Keys.CARD_SIZE]?.let { CardSize.fromValue(it) } ?: CardSize.DEFAULT
        }
    }

    override suspend fun setHeroStyle(style: HeroStyle) {
        dataStore.edit { preferences -> preferences[Keys.HERO_STYLE] = style.value }
    }

    override fun getHeroStyleFlow(): Flow<HeroStyle> {
        return dataStore.data.map { preferences ->
            preferences[Keys.HERO_STYLE]?.let { HeroStyle.fromValue(it) } ?: HeroStyle.FULL_BLEED
        }
    }

    override suspend fun setShowRatings(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SHOW_RATINGS] = enabled }
    }

    override suspend fun getShowRatings(): Boolean {
        return dataStore.data.first()[Keys.SHOW_RATINGS] ?: true
    }

    override suspend fun setShowEpisodeCounts(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SHOW_EPISODE_COUNTS] = enabled }
    }

    override fun getShowEpisodeCountsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SHOW_EPISODE_COUNTS] ?: true }
    }

    override suspend fun setShowChapters(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SHOW_CHAPTERS] = enabled }
    }

    override suspend fun getShowChapters(): Boolean {
        return dataStore.data.first()[Keys.SHOW_CHAPTERS] ?: true
    }

    override fun getShowChaptersFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SHOW_CHAPTERS] ?: true }
    }

    override suspend fun setBlurUnwatchedEpisodes(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.BLUR_UNWATCHED_EPISODES] = enabled }
    }

    override suspend fun getBlurUnwatchedEpisodes(): Boolean {
        return dataStore.data.first()[Keys.BLUR_UNWATCHED_EPISODES] ?: false
    }

    override suspend fun setShowAwards(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SHOW_AWARDS] = enabled }
    }

    override suspend fun getShowAwards(): Boolean {
        return dataStore.data.first()[Keys.SHOW_AWARDS] ?: true
    }

    override fun getShowAwardsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SHOW_AWARDS] ?: true }
    }

    override suspend fun setShowCuratedLists(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.SHOW_CURATED_LISTS] = enabled }
    }

    override suspend fun getShowCuratedLists(): Boolean {
        return dataStore.data.first()[Keys.SHOW_CURATED_LISTS] ?: true
    }

    override fun getShowCuratedListsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SHOW_CURATED_LISTS] ?: true }
    }

    override suspend fun setOriginalImages(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.ORIGINAL_IMAGES] = enabled }
    }

    override fun getOriginalImagesFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.ORIGINAL_IMAGES] ?: false }
    }

    override suspend fun setThemeMusicEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.THEME_MUSIC_ENABLED] = enabled }
    }

    override suspend fun getThemeMusicEnabled(): Boolean {
        return dataStore.data.first()[Keys.THEME_MUSIC_ENABLED] ?: false
    }

    override fun getThemeMusicEnabledFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.THEME_MUSIC_ENABLED] ?: false }
    }

    override suspend fun setThemeMusicVolume(percent: Int) {
        dataStore.edit { preferences ->
            preferences[Keys.THEME_MUSIC_VOLUME] = percent.coerceIn(0, 100)
        }
    }

    override fun getThemeMusicVolumeFlow(): Flow<Int> {
        return dataStore.data.map { preferences -> preferences[Keys.THEME_MUSIC_VOLUME] ?: 50 }
    }

    override suspend fun setThemeMusicOnMobileData(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.THEME_MUSIC_ON_MOBILE_DATA] = enabled }
    }

    override suspend fun getThemeMusicOnMobileData(): Boolean {
        return dataStore.data.first()[Keys.THEME_MUSIC_ON_MOBILE_DATA] ?: false
    }

    override fun getThemeMusicOnMobileDataFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.THEME_MUSIC_ON_MOBILE_DATA] ?: false
        }
    }

    private fun wikidataEnabledKey(serverId: String, userId: String) =
        booleanPreferencesKey("wikidata_enabled_${serverId}_$userId")

    private fun Preferences.wikidataEnabled(serverId: String, userId: String): Boolean =
        this[wikidataEnabledKey(serverId, userId)] ?: this[Keys.WIKIDATA_ENABLED] ?: false

    override suspend fun setWikidataEnabled(serverId: String, userId: String, enabled: Boolean) {
        dataStore.edit { it[wikidataEnabledKey(serverId, userId)] = enabled }
    }

    override suspend fun getWikidataEnabled(serverId: String, userId: String): Boolean =
        dataStore.data.first().wikidataEnabled(serverId, userId)

    override fun getWikidataEnabledFlow(serverId: String, userId: String): Flow<Boolean> =
        dataStore.data.map { it.wikidataEnabled(serverId, userId) }

    private fun watchPathRouteKey(serverId: String, userId: String, packId: String) =
        stringPreferencesKey("watch_path_route_${serverId}_${userId}_$packId")

    override suspend fun setWatchPathRoute(
        serverId: String,
        userId: String,
        packId: String,
        routeId: String,
    ) {
        dataStore.edit { it[watchPathRouteKey(serverId, userId, packId)] = routeId }
    }

    override suspend fun getWatchPathRoute(
        serverId: String,
        userId: String,
        packId: String,
    ): String? = dataStore.data.first()[watchPathRouteKey(serverId, userId, packId)]

    private fun hiddenWatchPathsKey(serverId: String, userId: String) =
        stringSetPreferencesKey("watch_path_hidden_${serverId}_$userId")

    override suspend fun setHiddenWatchPaths(
        serverId: String,
        userId: String,
        packIds: Set<String>,
    ) {
        dataStore.edit { it[hiddenWatchPathsKey(serverId, userId)] = packIds }
    }

    override suspend fun getHiddenWatchPaths(serverId: String, userId: String): Set<String> =
        dataStore.data.first()[hiddenWatchPathsKey(serverId, userId)].orEmpty()

    private fun subtitleDbEnabledKey(serverId: String, userId: String) =
        booleanPreferencesKey("subtitledb_enabled_${serverId}_$userId")

    override suspend fun setSubtitleDbEnabled(serverId: String, userId: String, enabled: Boolean) {
        dataStore.edit { it[subtitleDbEnabledKey(serverId, userId)] = enabled }
    }

    override suspend fun getSubtitleDbEnabled(serverId: String, userId: String): Boolean =
        dataStore.data.first()[subtitleDbEnabledKey(serverId, userId)] ?: false

    override fun getSubtitleDbEnabledFlow(serverId: String, userId: String): Flow<Boolean> =
        dataStore.data.map { it[subtitleDbEnabledKey(serverId, userId)] ?: false }

    private fun seerrWatchlistSyncKey(serverId: String, userId: String) =
        booleanPreferencesKey("seerr_watchlist_sync_${serverId}_$userId")

    override suspend fun setSeerrWatchlistSync(serverId: String, userId: String, enabled: Boolean) {
        dataStore.edit { it[seerrWatchlistSyncKey(serverId, userId)] = enabled }
    }

    override suspend fun getSeerrWatchlistSync(serverId: String, userId: String): Boolean =
        dataStore.data.first()[seerrWatchlistSyncKey(serverId, userId)] ?: true

    override fun getSeerrWatchlistSyncFlow(serverId: String, userId: String): Flow<Boolean> =
        dataStore.data.map { it[seerrWatchlistSyncKey(serverId, userId)] ?: true }

    override fun getShowRatingsFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences -> preferences[Keys.SHOW_RATINGS] ?: true }
    }

    override fun getBlurUnwatchedEpisodesFlow(): Flow<Boolean> {
        return dataStore.data.map { preferences ->
            preferences[Keys.BLUR_UNWATCHED_EPISODES] ?: false
        }
    }

    override suspend fun setImageCacheEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[Keys.IMAGE_CACHE_ENABLED] = enabled }
    }

    override suspend fun getImageCacheEnabled(): Boolean {
        return dataStore.data.first()[Keys.IMAGE_CACHE_ENABLED] ?: true
    }

    override suspend fun setImageCacheSizeMb(sizeMb: Int) {
        dataStore.edit { preferences -> preferences[Keys.IMAGE_CACHE_SIZE_MB] = sizeMb }
    }

    override suspend fun getImageCacheSizeMb(): Int {
        return dataStore.data.first()[Keys.IMAGE_CACHE_SIZE_MB] ?: 512
    }

    private fun navFavoritesKey(serverId: String, userId: String) =
        intPreferencesKey("nav_favorites_count_${serverId}_$userId")

    private fun navWatchlistKey(serverId: String, userId: String) =
        intPreferencesKey("nav_watchlist_count_${serverId}_$userId")

    override suspend fun getNavFavoritesCount(serverId: String, userId: String): Int? =
        dataStore.data.first()[navFavoritesKey(serverId, userId)]

    override suspend fun setNavFavoritesCount(serverId: String, userId: String, count: Int) {
        dataStore.edit { it[navFavoritesKey(serverId, userId)] = count }
    }

    override suspend fun getNavWatchlistCount(serverId: String, userId: String): Int? =
        dataStore.data.first()[navWatchlistKey(serverId, userId)]

    override suspend fun setNavWatchlistCount(serverId: String, userId: String, count: Int) {
        dataStore.edit { it[navWatchlistKey(serverId, userId)] = count }
    }

    private fun navHasLiveTvKey(serverId: String, userId: String) =
        booleanPreferencesKey("nav_has_live_tv_${serverId}_$userId")

    override suspend fun getNavHasLiveTv(serverId: String, userId: String): Boolean? =
        dataStore.data.first()[navHasLiveTvKey(serverId, userId)]

    override suspend fun setNavHasLiveTv(serverId: String, userId: String, hasLiveTv: Boolean) {
        dataStore.edit { it[navHasLiveTvKey(serverId, userId)] = hasLiveTv }
    }

    private fun heroContentSourceKey(serverId: String, userId: String) =
        stringPreferencesKey("hero_content_source_${serverId}_$userId")

    private fun decodeHeroContentSource(raw: String?): HeroContentSource =
        raw?.let {
            runCatching { heroSourceCodec.decodeFromString<HeroContentSource>(it) }
                .onFailure { e -> Timber.w(e, "Dropping unreadable hero carousel source") }
                .getOrNull()
        } ?: HeroContentSource()

    override suspend fun getHeroContentSource(serverId: String, userId: String): HeroContentSource =
        decodeHeroContentSource(dataStore.data.first()[heroContentSourceKey(serverId, userId)])

    override fun getHeroContentSourceFlow(
        serverId: String,
        userId: String,
    ): Flow<HeroContentSource> =
        dataStore.data.map { decodeHeroContentSource(it[heroContentSourceKey(serverId, userId)]) }

    override suspend fun setHeroContentSource(
        serverId: String,
        userId: String,
        source: HeroContentSource,
    ) {
        dataStore.edit {
            it[heroContentSourceKey(serverId, userId)] = heroSourceCodec.encodeToString(source)
        }
    }

    override suspend fun setVideoCacheSizeMb(sizeMb: Int) {
        dataStore.edit { preferences -> preferences[Keys.VIDEO_CACHE_SIZE_MB] = sizeMb }
    }

    override suspend fun getVideoCacheSizeMb(): Int {
        return dataStore.data.first()[Keys.VIDEO_CACHE_SIZE_MB] ?: 1024
    }

    override suspend fun setAppFont(font: String) {
        dataStore.edit { preferences -> preferences[Keys.APP_FONT] = font }
    }

    override suspend fun getAppFont(): String {
        return dataStore.data.first()[Keys.APP_FONT] ?: "DEFAULT"
    }

    override fun getAppFontFlow(): Flow<String> {
        return dataStore.data.map { preferences -> preferences[Keys.APP_FONT] ?: "DEFAULT" }
    }
}
