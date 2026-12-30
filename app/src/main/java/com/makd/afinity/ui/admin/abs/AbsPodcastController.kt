package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.Media
import com.makd.afinity.data.models.audiobookshelf.PodcastEpisode
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val STOP_TIMEOUT_MS = 5_000L
private const val DEFAULT_NEW_EPISODE_LIMIT = 3
private const val DEFAULT_EPISODE_SCHEDULE = "0 0 * * *"

enum class AbsPodcastPanel {
    CHECK,
    AUTOMATIC,
    MATCH_ALL,
    CLEAR,
    DELETE,
}

data class AbsPodcastSettings(
    val isAutomatic: Boolean = false,
    val schedule: String = DEFAULT_EPISODE_SCHEDULE,
    val newEpisodeLimit: Int = DEFAULT_NEW_EPISODE_LIMIT,
    val keptEpisodeLimit: Int = 0,
    val lastCheck: Long? = null,
)

data class AbsPodcastMessage(
    @param:StringRes val textRes: Int,
    val argument: String? = null,
    val serverText: String? = null,
)

data class AbsPodcastUiState(
    val canManage: Boolean = false,
    val hasFeed: Boolean = false,
    val settings: AbsPodcastSettings = AbsPodcastSettings(),
    val downloads: AbsEpisodeDownloads = AbsEpisodeDownloads(),
    val panel: AbsPodcastPanel? = null,
    val checkLimit: Int = DEFAULT_NEW_EPISODE_LIMIT,
    val timeZone: String? = null,
    val selectedIds: Set<String>? = null,
    val deleteTargets: List<PodcastEpisode> = emptyList(),
    val isBusy: Boolean = false,
    val error: AbsCommandError? = null,
    val message: AbsPodcastMessage? = null,
)

private data class PodcastWork(
    val panel: AbsPodcastPanel? = null,
    val checkLimit: Int = DEFAULT_NEW_EPISODE_LIMIT,
    val timeZone: String? = null,
    val selectedIds: Set<String>? = null,
    val deleteTargets: List<PodcastEpisode> = emptyList(),
    val isBusy: Boolean = false,
    val error: AbsCommandError? = null,
    val message: AbsPodcastMessage? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AbsPodcastController
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    offlineModeManager: OfflineModeManager,
    @param:Assisted private val scope: CoroutineScope,
    @param:Assisted private val itemId: String,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope, itemId: String): AbsPodcastController
    }

    private val podcast = MutableStateFlow<LibraryItem?>(null)
    private val work = MutableStateFlow(PodcastWork())
    private var latestDownloads = AbsEpisodeDownloads()

    private val downloads: Flow<AbsEpisodeDownloads> =
        combine(podcast, offlineModeManager.isOffline) { item, isOffline ->
                item?.libraryId.takeUnless { isOffline }
            }
            .distinctUntilChanged()
            .flatMapLatest { libraryId ->
                if (libraryId == null) flowOf(AbsEpisodeDownloads())
                else observeDownloads(libraryId)
            }
            .onEach { latestDownloads = it }
            .onStart { emit(latestDownloads) }

    val state: StateFlow<AbsPodcastUiState> =
        combine(
                work,
                podcast,
                downloads,
                audiobookshelfRepository.currentAccount,
                offlineModeManager.isOffline,
                ::toUiState,
            )
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AbsPodcastUiState())

    fun onLoaded(item: LibraryItem) {
        podcast.value = item.takeIf {
            it.mediaType.equals(ABS_MEDIA_TYPE_PODCAST, ignoreCase = true)
        }
    }

    fun findEpisodes(onOpen: () -> Unit) = withFeed(onOpen)

    fun showCheck() = withFeed {
        scope.launch {
            val limit = preferencesRepository.getAbsNewEpisodeLimit() ?: DEFAULT_NEW_EPISODE_LIMIT
            work.update { it.copy(checkLimit = limit) }
            show(AbsPodcastPanel.CHECK)
        }
    }

    fun showAutomatic() {
        val isAutomatic = podcast.value?.media?.autoDownloadEpisodes == true
        if (isAutomatic) openAutomatic() else withFeed(::openAutomatic)
    }

    private fun openAutomatic() {
        show(AbsPodcastPanel.AUTOMATIC)
        if (work.value.timeZone != null) return
        scope.launch {
            adminRepository.getLibraryFormOptions().onSuccess { options ->
                work.update { it.copy(timeZone = options.timeZone) }
            }
        }
    }

    fun askToMatchAll() = withFeed { show(AbsPodcastPanel.MATCH_ALL) }

    fun askToClear() = show(AbsPodcastPanel.CLEAR)

    fun askToDelete(episodes: List<PodcastEpisode>) {
        if (episodes.isEmpty() || work.value.isBusy) return
        work.update { it.copy(deleteTargets = episodes) }
        show(AbsPodcastPanel.DELETE)
    }

    fun askToDeleteSelected() = askToDelete(selectedEpisodes())

    fun dismiss() = work.update { if (it.isBusy) it else it.copy(panel = null, error = null) }

    fun consumeMessage() = work.update { it.copy(message = null) }

    fun startSelection(episodeId: String) = work.update { it.copy(selectedIds = setOf(episodeId)) }

    fun toggleSelected(episodeId: String) = work.update { current ->
        val selected = current.selectedIds ?: return@update current
        current.copy(
            selectedIds = if (episodeId in selected) selected - episodeId else selected + episodeId,
        )
    }

    fun select(episodeIds: Collection<String>) = work.update {
        it.copy(selectedIds = episodeIds.toSet())
    }

    fun endSelection() = work.update { it.copy(selectedIds = null) }

    fun setSelectedFinished(isFinished: Boolean) {
        val playingId = playingEpisodeId()
        val episodes = selectedEpisodes().filter { it.id != playingId }
        endSelection()
        if (episodes.isEmpty()) return
        scope.launch { audiobookshelfRepository.setEpisodesFinished(itemId, episodes, isFinished) }
    }

    fun checkNew(since: Long?, limit: Int) =
        execute(R.string.abs_podcast_check_failed) {
            preferencesRepository.setAbsNewEpisodeLimit(limit)
            val newSince = since.takeIf { it != podcast.value?.media?.lastEpisodeCheck }
            adminRepository.checkNewEpisodes(itemId, newSince, limit).map { count ->
                if (count == 0) AbsPodcastMessage(R.string.abs_podcast_check_none)
                else AbsPodcastMessage(R.string.abs_podcast_check_found_fmt, count.toString())
            }
        }

    fun matchAll() =
        execute(R.string.abs_podcast_match_all_failed) {
            adminRepository.matchEpisodes(itemId).map { count ->
                if (count == 0) AbsPodcastMessage(R.string.abs_podcast_match_all_none)
                else AbsPodcastMessage(R.string.abs_podcast_match_all_done_fmt, count.toString())
            }
        }

    fun clearQueue() =
        execute(R.string.abs_podcast_clear_failed) {
            adminRepository.clearEpisodeQueue(itemId).map { null }
        }

    fun deleteEpisodes(withFiles: Boolean) {
        val item = podcast.value ?: return
        val targets = work.value.deleteTargets
        execute(R.string.abs_podcast_delete_failed) {
            if (targets.any { it.id == playingEpisodeId() }) {
                audiobookshelfPlayer.releaseAndAwaitFinalSave()
            }
            adminRepository.deleteEpisodes(item, targets, withFiles).map { result ->
                endSelection()
                when {
                    result == AbsDeleteResult.LEFT_ON_DISK ->
                        AbsPodcastMessage(R.string.abs_podcast_delete_left_on_disk)
                    targets.size == 1 -> AbsPodcastMessage(R.string.abs_podcast_delete_done)
                    else ->
                        AbsPodcastMessage(
                            R.string.abs_podcast_delete_done_many_fmt,
                            targets.size.toString(),
                        )
                }
            }
        }
    }

    fun setAutomatic(isOn: Boolean) {
        val current = podcast.value?.media?.toPodcastSettings() ?: return
        val changes = buildJsonObject {
            put("autoDownloadEpisodes", isOn)
            if (isOn) {
                put("autoDownloadSchedule", current.schedule)
                put("maxNewEpisodesToDownload", current.newEpisodeLimit)
                put("maxEpisodesToKeep", current.keptEpisodeLimit)
            }
        }
        saveSettings(changes) {
            if (isOn) copy(autoDownloadEpisodes = true, autoDownloadSchedule = current.schedule)
            else copy(autoDownloadEpisodes = false)
        }
    }

    fun setSchedule(expression: String) =
        saveSettings(buildJsonObject { put("autoDownloadSchedule", expression) }) {
            copy(autoDownloadSchedule = expression)
        }

    fun setNewEpisodeLimit(limit: Int) =
        saveSettings(buildJsonObject { put("maxNewEpisodesToDownload", limit) }) {
            copy(maxNewEpisodesToDownload = limit)
        }

    fun setKeptEpisodeLimit(limit: Int) =
        saveSettings(buildJsonObject { put("maxEpisodesToKeep", limit) }) {
            copy(maxEpisodesToKeep = limit)
        }

    suspend fun validateSchedule(expression: String): Result<Unit> =
        adminRepository.validateSchedule(expression)

    private fun saveSettings(changes: JsonObject, change: Media.() -> Media) {
        if (work.value.isBusy) return
        work.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            val result = adminRepository.updateItem(itemId, changes)
            if (result.isSuccess) {
                podcast.update { it?.copy(media = it.media.change()) }
            }
            work.update {
                it.copy(
                    isBusy = false,
                    error =
                        result
                            .exceptionOrNull()
                            ?.toCommandError(R.string.admin_metadata_save_failed),
                )
            }
        }
    }

    private fun execute(
        @StringRes failedRes: Int,
        command: suspend () -> Result<AbsPodcastMessage?>,
    ) {
        if (work.value.isBusy) return
        work.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            command()
                .onSuccess { message ->
                    work.update {
                        it.copy(
                            isBusy = false,
                            panel = null,
                            deleteTargets = emptyList(),
                            message = message,
                        )
                    }
                }
                .onFailure { error ->
                    work.update {
                        it.copy(isBusy = false, error = error.toCommandError(failedRes))
                    }
                }
        }
    }

    private fun show(panel: AbsPodcastPanel) = work.update {
        if (it.isBusy) it else it.copy(panel = panel, error = null)
    }

    private fun withFeed(action: () -> Unit) {
        if (podcast.value?.hasFeed == true) {
            action()
        } else {
            work.update { it.copy(message = AbsPodcastMessage(R.string.abs_podcast_no_feed)) }
        }
    }

    private fun selectedEpisodes(): List<PodcastEpisode> {
        val selected = work.value.selectedIds.orEmpty()
        return podcast.value?.media?.episodes.orEmpty().filter { it.id in selected }
    }

    private fun playingEpisodeId(): String? =
        playbackManager.playbackState.value
            .takeIf { it.sessionId != null && it.itemId == itemId }
            ?.episodeId

    private fun observeDownloads(libraryId: String): Flow<AbsEpisodeDownloads> = channelFlow {
        launch {
            adminRepository.failedEpisodeDownloads.collect { download ->
                val isAdmin = audiobookshelfRepository.currentAccount.value?.isAdmin == true
                if (isAdmin && download.libraryItemId == itemId) {
                    work.update { it.copy(message = failedDownloadMessage(download.title)) }
                }
            }
        }
        adminRepository.observeEpisodeDownloads(libraryId).collect { result ->
            result.onSuccess { send(it.ofPodcast(itemId)) }
        }
    }

    private fun toUiState(
        work: PodcastWork,
        item: LibraryItem?,
        downloads: AbsEpisodeDownloads,
        account: AudiobookshelfAccount?,
        isOffline: Boolean,
    ): AbsPodcastUiState {
        val episodeIds = item?.media?.episodes.orEmpty().mapTo(HashSet()) { it.id }
        return AbsPodcastUiState(
            canManage = item != null && !isOffline && account?.isAdmin == true,
            hasFeed = item?.hasFeed == true,
            settings = item?.media?.toPodcastSettings() ?: AbsPodcastSettings(),
            downloads = downloads,
            panel = work.panel,
            checkLimit = work.checkLimit,
            timeZone = work.timeZone,
            selectedIds = work.selectedIds?.intersect(episodeIds),
            deleteTargets = work.deleteTargets,
            isBusy = work.isBusy,
            error = work.error,
            message = work.message,
        )
    }
}

internal fun failedDownloadMessage(episodeTitle: String?): AbsPodcastMessage =
    AbsPodcastMessage(R.string.abs_podcast_download_failed_fmt, episodeTitle.orEmpty())

private val LibraryItem.hasFeed: Boolean
    get() = !media.metadata.feedUrl.isNullOrBlank()

private fun Media.toPodcastSettings(): AbsPodcastSettings =
    AbsPodcastSettings(
        isAutomatic = autoDownloadEpisodes == true,
        schedule = autoDownloadSchedule?.ifBlank { null } ?: DEFAULT_EPISODE_SCHEDULE,
        newEpisodeLimit = maxNewEpisodesToDownload ?: DEFAULT_NEW_EPISODE_LIMIT,
        keptEpisodeLimit = maxEpisodesToKeep ?: 0,
        lastCheck = lastEpisodeCheck?.takeIf { it > 0 },
    )
