package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_CODEC_AAC
import com.makd.afinity.data.models.audiobookshelf.ABS_DEFAULT_BITRATE
import com.makd.afinity.data.models.audiobookshelf.ABS_DEFAULT_CHANNELS
import com.makd.afinity.data.models.audiobookshelf.AbsCurrentAudio
import com.makd.afinity.data.models.audiobookshelf.AbsEncodeOptions
import com.makd.afinity.data.models.audiobookshelf.AbsFileTag
import com.makd.afinity.data.models.audiobookshelf.AbsItemAudio
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsTrackFile
import com.makd.afinity.data.models.audiobookshelf.AbsTrackSort
import com.makd.afinity.data.models.audiobookshelf.currentAudio
import com.makd.afinity.data.models.audiobookshelf.hasSameOrder
import com.makd.afinity.data.models.audiobookshelf.orPreset
import com.makd.afinity.data.models.audiobookshelf.sortedFor
import com.makd.afinity.data.models.audiobookshelf.toTrackFiles
import com.makd.afinity.data.models.audiobookshelf.toTracksRequest
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsItemToolEvent
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsAudioToolsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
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

private const val KEEPS_COPY_KEY = "abs_tags_keep_copy"
private const val OWN_CODEC_KEY = "abs_m4b_codec"
private const val OWN_BITRATE_KEY = "abs_m4b_bitrate"
private const val OWN_CHANNELS_KEY = "abs_m4b_channels"
private val RELOAD_DELAY = 500.milliseconds
private val DEFAULT_OPTIONS =
    AbsEncodeOptions(ABS_CODEC_AAC, ABS_DEFAULT_BITRATE, ABS_DEFAULT_CHANNELS)

enum class AbsAudioTool {
    TRACKS,
    TAGS,
    M4B,
}

data class AbsAudioToolsUiState(
    val tools: List<AbsAudioTool> = emptyList(),
    val tool: AbsAudioTool? = null,
    val audio: AbsItemAudio? = null,
    val loadFailed: Boolean = false,
    val originalTracks: List<AbsTrackFile> = emptyList(),
    val tracks: List<AbsTrackFile> = emptyList(),
    val sort: AbsTrackSort = AbsTrackSort.CURRENT,
    val tags: List<AbsFileTag>? = null,
    val tagsFailed: Boolean = false,
    val keepsCopy: Boolean = true,
    val typesOwnValues: Boolean = false,
    val options: AbsEncodeOptions = DEFAULT_OPTIONS,
    val ownOptions: AbsEncodeOptions = DEFAULT_OPTIONS,
    val embedTask: AbsTask? = null,
    val encodeTask: AbsTask? = null,
    val areTagsQueued: Boolean = false,
    val trackPercents: Map<String, Double> = emptyMap(),
    val isBusy: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val hasNewOrder: Boolean
        get() = !tracks.hasSameOrder(originalTracks)

    val canSaveTracks: Boolean
        get() = hasNewOrder && !isBusy && tracks.any { it.isUsed }

    val current: AbsCurrentAudio?
        get() = audio?.usedFiles?.currentAudio()

    val isWorking: Boolean
        get() = embedTask != null || encodeTask != null || areTagsQueued
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsAudioToolsViewModel.Factory::class)
class AbsAudioToolsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val preferencesRepository: PreferencesRepository,
    private val socketManager: AudiobookshelfSocketManager,
    audiobookshelfRepository: AudiobookshelfRepository,
    @param:Assisted private val navKey: AbsAudioToolsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAudioToolsKey): AbsAudioToolsViewModel
    }

    private val tools: List<AbsAudioTool> =
        audiobookshelfRepository.currentAccount.value.let { account ->
            buildList {
                if (account?.permissions?.update == true) add(AbsAudioTool.TRACKS)
                if (account?.isAdmin == true) {
                    add(AbsAudioTool.TAGS)
                    add(AbsAudioTool.M4B)
                }
            }
        }

    private val _uiState =
        MutableStateFlow(AbsAudioToolsUiState(tools = tools, tool = tools.firstOrNull()))
    val uiState: StateFlow<AbsAudioToolsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch { loadChoices() }
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { load() }
        }
        if (AbsAudioTool.TAGS in tools) followTools()
    }

    private fun followTools() {
        viewModelScope.launch {
            adminRepository.areTagsQueued(navKey.itemId).onSuccess { isQueued ->
                _uiState.update { it.copy(areTagsQueued = isQueued) }
            }
        }
        viewModelScope.launch {
            adminRepository.tasks.collect { result ->
                val tasks = result?.getOrNull() ?: return@collect
                onTasks(tasks.filter { it.data?.libraryItemId == navKey.itemId })
            }
        }
        viewModelScope.launch {
            socketManager.itemToolEvents.collect { event ->
                if (event.itemId != navKey.itemId) return@collect
                _uiState.update { state ->
                    when (event) {
                        is AbsItemToolEvent.TagsQueued -> state.copy(areTagsQueued = event.isQueued)
                        is AbsItemToolEvent.TrackProgress ->
                            state.copy(
                                trackPercents = state.trackPercents + (event.ino to event.percent),
                            )
                    }
                }
            }
        }
    }

    private fun onTasks(tasks: List<AbsTask>) {
        val before = _uiState.value
        val embed = tasks.firstOrNull { it.isRunning(AbsTask.ACTION_EMBED_METADATA) }
        val encode = tasks.firstOrNull { it.isRunning(AbsTask.ACTION_ENCODE_M4B) }
        val ended =
            before.embedTask.takeIf { embed == null } ?: before.encodeTask.takeIf { encode == null }
        val result = ended?.let { task -> tasks.firstOrNull { it.id == task.id } }
        _uiState.update {
            it.copy(
                embedTask = embed,
                encodeTask = encode,
                areTagsQueued = it.areTagsQueued && embed == null,
                trackPercents = if (ended != null) emptyMap() else it.trackPercents,
                message = result?.endMessage() ?: it.message,
            )
        }
        if (ended != null) load()
    }

    private fun AbsTask.isRunning(expected: String): Boolean = action == expected && !isFinished

    private fun AbsTask.endMessage(): AbsCommandError? {
        val isEncode = action == AbsTask.ACTION_ENCODE_M4B
        return when {
            isCancelled -> null
            isFailed ->
                AbsCommandError(
                    if (isEncode) R.string.abs_m4b_failed else R.string.abs_tags_write_failed,
                    error?.takeIf { it.isNotBlank() },
                )
            isEncode -> AbsCommandError(R.string.abs_m4b_done)
            else -> AbsCommandError(R.string.abs_tags_done)
        }
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val audio = adminRepository.getItemAudio(navKey.itemId).getOrNull()
            if (audio == null) {
                _uiState.update { it.copy(loadFailed = it.audio == null) }
                return@launch
            }
            val tracks = audio.files.toTrackFiles()
            _uiState.update { state ->
                val keepsOrder = state.hasNewOrder && state.audio?.files == audio.files
                val preset = audio.usedFiles.currentAudio()?.preset ?: DEFAULT_OPTIONS
                state.copy(
                    audio = audio,
                    originalTracks = tracks,
                    tracks = if (keepsOrder) state.tracks else tracks,
                    sort = if (keepsOrder) state.sort else AbsTrackSort.CURRENT,
                    options = if (state.audio?.files == audio.files) state.options else preset,
                )
            }
            if (AbsAudioTool.TAGS in tools) loadTags()
        }
    }

    fun retryTags() {
        viewModelScope.launch { loadTags() }
    }

    private suspend fun loadTags() {
        _uiState.update { it.copy(tagsFailed = false) }
        val tags = adminRepository.getFileTags(navKey.itemId).getOrNull()
        _uiState.update { it.copy(tags = tags ?: it.tags, tagsFailed = tags == null) }
    }

    private suspend fun loadChoices() {
        val keepsCopy = preferencesRepository.getStringPreference(KEEPS_COPY_KEY) != "false"
        val own =
            AbsEncodeOptions(
                codec = readChoice(OWN_CODEC_KEY) ?: DEFAULT_OPTIONS.codec,
                bitrate = readChoice(OWN_BITRATE_KEY) ?: DEFAULT_OPTIONS.bitrate,
                channels = readChoice(OWN_CHANNELS_KEY) ?: DEFAULT_OPTIONS.channels,
            )
        _uiState.update { it.copy(keepsCopy = keepsCopy, ownOptions = own) }
    }

    private suspend fun readChoice(key: String): String? =
        preferencesRepository.getStringPreference(key)?.ifBlank { null }

    fun open(tool: AbsAudioTool) = _uiState.update { it.copy(tool = tool) }

    fun sortBy(sort: AbsTrackSort) = _uiState.update {
        it.copy(sort = sort, tracks = it.tracks.sortedFor(sort))
    }

    fun move(fromIno: String, toIno: String) = _uiState.update { state ->
        val tracks = state.tracks.toMutableList()
        val from = tracks.indexOfFirst { it.ino == fromIno }
        val to = tracks.indexOfFirst { it.ino == toIno }
        if (from < 0 || to < 0) return@update state
        tracks.add(to, tracks.removeAt(from))
        state.copy(tracks = tracks, sort = AbsTrackSort.CUSTOM)
    }

    fun toggleUsed(ino: String) = _uiState.update { state ->
        state.copy(
            tracks = state.tracks.map { if (it.ino == ino) it.copy(isUsed = !it.isUsed) else it },
        )
    }

    fun saveTracks() {
        val state = _uiState.value
        if (!state.canSaveTracks) return
        run(R.string.abs_tracks_save_failed) {
            adminRepository.updateTracks(navKey.itemId, state.tracks.toTracksRequest()).onSuccess {
                _uiState.update {
                    it.copy(
                        originalTracks = state.tracks,
                        sort = AbsTrackSort.CURRENT,
                        message = AbsCommandError(R.string.abs_tracks_saved),
                    )
                }
                load()
            }
        }
    }

    fun setKeepsCopy(keeps: Boolean) {
        _uiState.update { it.copy(keepsCopy = keeps) }
        viewModelScope.launch {
            preferencesRepository.setStringPreference(KEEPS_COPY_KEY, keeps.toString())
        }
    }

    fun writeTags() =
        run(R.string.abs_tags_write_failed) {
            adminRepository.writeItemTags(navKey.itemId, _uiState.value.keepsCopy)
        }

    fun setOptions(change: AbsEncodeOptions.() -> AbsEncodeOptions) = _uiState.update {
        if (it.typesOwnValues) it.copy(ownOptions = it.ownOptions.change())
        else it.copy(options = it.options.change())
    }

    fun setTypesOwnValues(typesOwn: Boolean) = _uiState.update {
        it.copy(typesOwnValues = typesOwn)
    }

    fun makeM4b() {
        val state = _uiState.value
        val options =
            if (state.typesOwnValues) state.ownOptions.orPreset(state.options) else state.options
        if (state.typesOwnValues) {
            viewModelScope.launch {
                preferencesRepository.setStringPreference(OWN_CODEC_KEY, options.codec)
                preferencesRepository.setStringPreference(OWN_BITRATE_KEY, options.bitrate)
                preferencesRepository.setStringPreference(OWN_CHANNELS_KEY, options.channels)
            }
        }
        run(R.string.abs_m4b_failed) { adminRepository.makeM4b(navKey.itemId, options) }
    }

    fun stopM4b() =
        run(R.string.session_command_failed) { adminRepository.cancelM4b(navKey.itemId) }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun run(failureRes: Int, command: suspend () -> Result<Unit>) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            command().onFailure { error ->
                _uiState.update { it.copy(message = error.toCommandError(failureRes)) }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }
}
