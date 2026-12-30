package com.makd.afinity.ui.admin.abs

import android.net.Uri
import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchOptions
import com.makd.afinity.data.models.audiobookshelf.AbsBatchMatchRequest
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfAccount
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.net.HttpURLConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

const val ABS_PODCAST_MEDIA_TYPE = "podcast"

enum class AbsSelectionPanel {
    MATCH,
    WRITE_TAGS,
    DELETE,
}

data class AbsLibraryRights(
    val isOnline: Boolean = false,
    val isAdmin: Boolean = false,
    val canUpdate: Boolean = false,
    val canDelete: Boolean = false,
    val canUpload: Boolean = false,
    val canDownload: Boolean = false,
)

data class AbsBatchMatchChoice(
    val providers: List<AbsSearchProvider> = emptyList(),
    val provider: String? = null,
    val replacesCovers: Boolean = true,
    val replacesDetails: Boolean = true,
)

data class AbsLibraryMessage(
    @param:StringRes val textRes: Int,
    val itemCount: Int? = null,
    val matchCounts: Pair<Int, Int>? = null,
    val serverText: String? = null,
)

private data class LibraryWork(
    val library: Library? = null,
    val selectedIds: Set<String>? = null,
    val panel: AbsSelectionPanel? = null,
    val match: AbsBatchMatchChoice = AbsBatchMatchChoice(),
    val isBusy: Boolean = false,
    val error: AbsCommandError? = null,
    val deleteErrorRes: Int? = null,
    val message: AbsLibraryMessage? = null,
)

data class AbsLibraryState(
    val library: Library? = null,
    val rights: AbsLibraryRights = AbsLibraryRights(),
    val selectedIds: Set<String>? = null,
    val panel: AbsSelectionPanel? = null,
    val match: AbsBatchMatchChoice = AbsBatchMatchChoice(),
    val isBusy: Boolean = false,
    val error: AbsCommandError? = null,
    @param:StringRes val deleteErrorRes: Int? = null,
    val message: AbsLibraryMessage? = null,
    val isTelevision: Boolean = false,
) {
    val isPodcast: Boolean
        get() = library?.mediaType == ABS_PODCAST_MEDIA_TYPE

    val canSelect: Boolean
        get() =
            library != null &&
                !isTelevision &&
                rights.isOnline &&
                (!isPodcast || rights.isAdmin || rights.canUpdate || rights.canDelete)
}

class AbsLibraryController
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    private val offlineModeManager: OfflineModeManager,
    deviceFeatures: DeviceFeatures,
    @param:Assisted private val scope: CoroutineScope,
    @param:Assisted private val libraryId: String,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope, libraryId: String): AbsLibraryController
    }

    private val work = MutableStateFlow(LibraryWork())

    private val isTelevision = !deviceFeatures.downloads

    val state: StateFlow<AbsLibraryState> =
        combine(
                work,
                audiobookshelfRepository.currentAccount,
                offlineModeManager.isOffline,
            ) { current, account, isOffline ->
                AbsLibraryState(
                    library = current.library,
                    rights = if (isOffline) AbsLibraryRights() else account.toRights(),
                    selectedIds = current.selectedIds.takeUnless { isOffline },
                    panel = current.panel,
                    match = current.match,
                    isBusy = current.isBusy,
                    error = current.error,
                    deleteErrorRes = current.deleteErrorRes,
                    message = current.message,
                    isTelevision = isTelevision,
                )
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), AbsLibraryState())

    init {
        scope.launch {
            offlineModeManager.isOffline.collect { isOffline ->
                if (!isOffline) loadLibrary()
            }
        }
        scope.launch {
            offlineModeManager.isOffline.first { isOffline -> !isOffline }
            if (audiobookshelfRepository.currentAccount.value?.permissions == null) {
                audiobookshelfRepository.refreshCurrentAccount()
            }
        }
        scope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.ItemRemoved) unselect(setOf(event.itemId))
            }
        }
        scope.launch {
            socketManager.batchMatchResults.collect { result ->
                val message =
                    AbsLibraryMessage(
                        textRes = R.string.abs_batch_match_done_fmt,
                        matchCounts = result.updates to result.unmatched,
                    )
                work.update { it.copy(message = message) }
            }
        }
    }

    private suspend fun loadLibrary() {
        if (work.value.library != null) return
        adminRepository.getLibrary(libraryId).onSuccess { library ->
            work.update { it.copy(library = library) }
        }
    }

    fun startSelection(itemId: String) = work.update { it.copy(selectedIds = setOf(itemId)) }

    fun toggleSelected(itemId: String) = work.update { current ->
        val selected = current.selectedIds ?: return@update current
        current.copy(
            selectedIds = if (itemId in selected) selected - itemId else selected + itemId,
        )
    }

    fun selectAll(itemIds: List<String>) = work.update { current ->
        current.copy(selectedIds = current.selectedIds.orEmpty() + itemIds)
    }

    fun endSelection() = work.update { it.copy(selectedIds = null) }

    private fun unselect(itemIds: Set<String>) = work.update { current ->
        val selected = current.selectedIds ?: return@update current
        if (current.isBusy) return@update current
        val remaining = selected - itemIds
        current.copy(selectedIds = remaining.takeIf { it.isNotEmpty() || selected.isEmpty() })
    }

    fun open(panel: AbsSelectionPanel) {
        if (selectedIds().isEmpty()) return
        work.update { it.copy(panel = panel, error = null, deleteErrorRes = null) }
        if (panel == AbsSelectionPanel.MATCH) loadProviders()
    }

    fun dismiss() = work.update {
        if (it.isBusy) it else it.copy(panel = null, error = null, deleteErrorRes = null)
    }

    fun consumeMessage() = work.update { it.copy(message = null) }

    private fun loadProviders() {
        val library = work.value.library ?: return
        work.update { it.copy(match = AbsBatchMatchChoice(provider = library.provider)) }
        if (library.mediaType == ABS_PODCAST_MEDIA_TYPE) return
        scope.launch {
            adminRepository.getBookProviders().onSuccess { providers ->
                work.update { it.copy(match = it.match.copy(providers = providers)) }
            }
        }
    }

    fun setMatch(change: AbsBatchMatchChoice.() -> AbsBatchMatchChoice) = work.update {
        it.copy(match = it.match.change())
    }

    fun match() {
        val ids = selectedIds()
        val choice = work.value.match
        val options =
            AbsBatchMatchOptions(
                provider = choice.provider,
                replacesCovers = choice.replacesCovers,
                replacesDetails = choice.replacesDetails,
            )
        scope.launch { socketManager.keepConnected() }
        run(ids, R.string.abs_batch_match_started_fmt, R.string.abs_batch_match_failed) {
            adminRepository.matchItems(AbsBatchMatchRequest(ids, options))
        }
    }

    fun scan() {
        val ids = selectedIds()
        run(ids, R.string.abs_batch_scan_started_fmt, R.string.abs_batch_scan_failed) {
            adminRepository.scanItems(ids)
        }
    }

    fun writeTags() {
        val ids = selectedIds()
        run(ids, R.string.abs_batch_tags_started_fmt, R.string.abs_tags_write_failed) {
            adminRepository.writeTags(ids)
        }
    }

    private fun run(
        itemIds: List<String>,
        @StringRes startedRes: Int,
        @StringRes failedRes: Int,
        command: suspend () -> Result<Unit>,
    ) {
        if (work.value.isBusy || itemIds.isEmpty()) return
        work.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            command()
                .onSuccess {
                    work.update {
                        it.copy(
                            isBusy = false,
                            panel = null,
                            selectedIds = null,
                            message = AbsLibraryMessage(startedRes, itemCount = itemIds.size),
                        )
                    }
                }
                .onFailure { error ->
                    Timber.w(error, "Command for several items failed")
                    val failure = error.toCommandError(failedRes)
                    work.update { current ->
                        if (current.panel != null) {
                            current.copy(isBusy = false, error = failure)
                        } else {
                            current.copy(
                                isBusy = false,
                                message =
                                    AbsLibraryMessage(
                                        failure.textRes,
                                        serverText = failure.serverText,
                                    ),
                            )
                        }
                    }
                }
        }
    }

    fun setFinished(items: List<LibraryItem>, isFinished: Boolean) {
        val playingId = playingItemId()
        val selected = selectedIds().toSet()
        val changed = items.filter { item ->
            item.id in selected &&
                item.id != playingId &&
                (item.userMediaProgress?.isFinished == true) != isFinished
        }
        endSelection()
        scope.launch {
            val failed = changed.count { item ->
                val duration = item.media.duration ?: 0.0
                audiobookshelfRepository
                    .updateProgress(
                        itemId = item.id,
                        episodeId = null,
                        currentTime = if (isFinished) duration else 0.0,
                        duration = duration,
                        isFinished = isFinished,
                    )
                    .isFailure
            }
            if (failed > 0) {
                val message = AbsLibraryMessage(R.string.abs_batch_finished_failed)
                work.update { it.copy(message = message) }
            }
        }
    }

    fun delete(withFiles: Boolean) {
        val ids = selectedIds()
        if (work.value.isBusy || ids.isEmpty()) return
        work.update { it.copy(isBusy = true, deleteErrorRes = null) }
        scope.launch {
            if (playingItemId() in ids) audiobookshelfPlayer.releaseAndAwaitFinalSave()
            adminRepository
                .deleteItems(libraryId, ids, withFiles)
                .onSuccess { result ->
                    finishDelete(
                        when (result) {
                            AbsDeleteResult.DELETED ->
                                AbsLibraryMessage(R.string.abs_batch_deleted_fmt, ids.size)
                            AbsDeleteResult.LEFT_ON_DISK ->
                                AbsLibraryMessage(R.string.abs_delete_left_on_disk)
                        },
                    )
                }
                .onFailure { error ->
                    Timber.w(error, "Deleting several items failed")
                    if (error is AbsUnconfirmedException) {
                        finishDelete(AbsLibraryMessage(R.string.abs_batch_delete_running))
                    } else {
                        val isForbidden =
                            (error as? AbsRequestException)?.status ==
                                HttpURLConnection.HTTP_FORBIDDEN
                        work.update {
                            it.copy(
                                isBusy = false,
                                deleteErrorRes =
                                    if (isForbidden) R.string.abs_batch_delete_not_allowed
                                    else R.string.abs_batch_delete_failed,
                            )
                        }
                    }
                }
        }
    }

    private fun finishDelete(message: AbsLibraryMessage) = work.update {
        it.copy(isBusy = false, panel = null, selectedIds = null, message = message)
    }

    fun exportPodcasts(target: Uri) {
        if (work.value.isBusy) return
        work.update { it.copy(isBusy = true) }
        scope.launch {
            val message =
                adminRepository
                    .exportPodcastList(libraryId, target)
                    .fold(
                        onSuccess = { AbsLibraryMessage(R.string.abs_podcast_list_exported) },
                        onFailure = { error ->
                            AbsLibraryMessage(
                                R.string.abs_podcast_list_export_failed,
                                serverText = error.absServerMessage(),
                            )
                        },
                    )
            work.update { it.copy(isBusy = false, message = message) }
        }
    }

    fun playingItemId(): String? =
        playbackManager.playbackState.value.let { playback ->
            playback.itemId.takeIf { playback.sessionId != null }
        }

    private fun selectedIds(): List<String> = work.value.selectedIds.orEmpty().toList()

    private fun AudiobookshelfAccount?.toRights(): AbsLibraryRights =
        AbsLibraryRights(
            isOnline = true,
            isAdmin = this?.isAdmin == true,
            canUpdate = this?.permissions?.update == true,
            canDelete = this?.permissions?.delete == true,
            canUpload = this?.permissions?.upload == true,
            canDownload = this?.permissions?.download == true,
        )
}
