package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsDeleteResult
import com.makd.afinity.data.models.audiobookshelf.AbsFileType
import com.makd.afinity.data.models.audiobookshelf.AbsItemFile
import com.makd.afinity.data.models.audiobookshelf.AbsItemFiles
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsFilesKey
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlaybackManager
import com.makd.afinity.player.audiobookshelf.AudiobookshelfPlayer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val RELOAD_DELAY = 500.milliseconds

data class AbsFilesMessage(@param:StringRes val textRes: Int, val serverText: String? = null)

data class AbsFilesUiState(
    val loadFailed: Boolean = false,
    val files: AbsItemFiles? = null,
    val isAdmin: Boolean = false,
    val canUpdate: Boolean = false,
    val canDelete: Boolean = false,
    val busy: Boolean = false,
    val isRemoved: Boolean = false,
    val message: AbsFilesMessage? = null,
) {
    val canChangeMainEbook: Boolean
        get() = canUpdate && files?.isAudiobooksOnly == false
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsFilesViewModel.Factory::class)
class AbsFilesViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val playbackManager: AudiobookshelfPlaybackManager,
    private val audiobookshelfPlayer: AudiobookshelfPlayer,
    @param:Assisted private val navKey: AbsFilesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsFilesKey): AbsFilesViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState = MutableStateFlow(AbsFilesUiState())
    val uiState: StateFlow<AbsFilesUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            audiobookshelfRepository.currentAccount.collect { account ->
                _uiState.update {
                    it.copy(
                        isAdmin = account?.isAdmin == true,
                        canUpdate = account?.permissions?.update == true,
                        canDelete = account?.permissions?.delete == true,
                    )
                }
            }
        }
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { if (!_uiState.value.busy) load() }
        }
        viewModelScope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.ItemRemoved && event.itemId == navKey.itemId) {
                    markRemoved()
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun load(): Job {
        loadJob?.cancel()
        val job = viewModelScope.launch {
            adminRepository
                .getItemFiles(navKey.itemId)
                .onSuccess { files ->
                    _uiState.update { it.copy(files = files, loadFailed = false) }
                }
                .onFailure { error ->
                    val isGone =
                        (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
                    if (isGone) markRemoved()
                    else _uiState.update { it.copy(loadFailed = it.files == null) }
                }
        }
        loadJob = job
        return job
    }

    private fun markRemoved() = _uiState.update { it.copy(isRemoved = true) }

    fun delete(file: AbsItemFile) {
        val item = _uiState.value.files?.item ?: return
        runAction {
            if (file.type == AbsFileType.AUDIO && isPlaying(item.id)) {
                audiobookshelfPlayer.releaseAndAwaitFinalSave()
            }
            adminRepository
                .deleteItemFile(item, file)
                .fold(
                    onSuccess = { result ->
                        AbsFilesMessage(
                            when (result) {
                                AbsDeleteResult.DELETED -> R.string.abs_files_deleted
                                AbsDeleteResult.LEFT_ON_DISK -> R.string.abs_files_left_on_disk
                            },
                        )
                    },
                    onFailure = {
                        AbsFilesMessage(R.string.abs_files_delete_failed, it.absServerMessage())
                    },
                )
        }
    }

    fun setMainEbook(file: AbsItemFile, isMain: Boolean) = runAction {
        adminRepository
            .setMainEbook(navKey.itemId, file, isMain)
            .fold(
                onSuccess = { AbsFilesMessage(R.string.abs_files_main_changed) },
                onFailure = {
                    AbsFilesMessage(R.string.abs_files_main_failed, it.absServerMessage())
                },
            )
    }

    private fun isPlaying(itemId: String): Boolean {
        val playback = playbackManager.playbackState.value
        return playback.sessionId != null && playback.itemId == itemId
    }

    private fun runAction(action: suspend () -> AbsFilesMessage) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = action()
            load().join()
            _uiState.update { it.copy(busy = false, message = message) }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
