package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownload
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisode
import com.makd.afinity.data.models.audiobookshelf.AbsFeedEpisodeState
import com.makd.afinity.data.models.audiobookshelf.AbsKnownEpisodes
import com.makd.afinity.data.models.audiobookshelf.AbsTooManyEpisodesException
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsFindEpisodesKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L
private val RELOAD_DELAY = 500.milliseconds

data class AbsFeedRow(
    val index: Int,
    val episode: AbsFeedEpisode,
    val state: AbsFeedEpisodeState,
)

data class AbsFeedRows(
    val shown: List<AbsFeedRow> = emptyList(),
    val missing: Set<Int> = emptySet(),
) {
    val shownMissing: Set<Int>
        get() =
            shown
                .filter { it.state == AbsFeedEpisodeState.MISSING }
                .mapTo(LinkedHashSet()) { it.index }
}

data class AbsFindEpisodesUiState(
    val podcast: LibraryItem? = null,
    val loadFailed: Boolean = false,
    val feedFailed: Boolean = false,
    val feed: List<AbsFeedEpisode>? = null,
    val waiting: List<AbsEpisodeDownload> = emptyList(),
    val search: String = "",
    val isNewestFirst: Boolean = true,
    val selected: Set<Int> = emptySet(),
    val sending: Boolean = false,
    val sent: Boolean = false,
    val message: AbsCommandError? = null,
)

private data class RowInputs(
    val feed: List<AbsFeedEpisode>,
    val podcast: LibraryItem?,
    val waiting: List<AbsEpisodeDownload>,
    val search: String,
    val isNewestFirst: Boolean,
)

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsFindEpisodesViewModel.Factory::class)
class AbsFindEpisodesViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val navKey: AbsFindEpisodesKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsFindEpisodesKey): AbsFindEpisodesViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState = MutableStateFlow(AbsFindEpisodesUiState())
    val uiState: StateFlow<AbsFindEpisodesUiState> = _uiState.asStateFlow()

    val rows: StateFlow<AbsFeedRows> =
        _uiState
            .map { state ->
                RowInputs(
                    feed = state.feed.orEmpty(),
                    podcast = state.podcast,
                    waiting = state.waiting,
                    search = state.search.trim(),
                    isNewestFirst = state.isNewestFirst,
                )
            }
            .distinctUntilChanged()
            .conflate()
            .map(::toRows)
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsFeedRows(),
            )

    private var loadJob: Job? = null
    private var downloadsJob: Job? = null

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { refreshPodcast() }
        }
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false, feedFailed = false) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val podcast = _uiState.value.podcast ?: refreshPodcast()
            if (podcast == null) {
                _uiState.update { it.copy(loadFailed = true) }
                return@launch
            }
            observeDownloads(podcast.libraryId)
            val feed = adminRepository.getPodcastFeed(podcast.media.metadata.feedUrl.orEmpty())
            _uiState.update {
                it.copy(feed = feed.getOrNull(), feedFailed = feed.isFailure)
            }
        }
    }

    private suspend fun refreshPodcast(): LibraryItem? =
        audiobookshelfRepository.getItemDetails(navKey.itemId).getOrNull()?.also { podcast ->
            _uiState.update { it.copy(podcast = podcast) }
        }

    private fun observeDownloads(libraryId: String) {
        if (downloadsJob != null) return
        downloadsJob = viewModelScope.launch {
            adminRepository.observeEpisodeDownloads(libraryId).conflate().collect { result ->
                val downloads = result.getOrNull() ?: return@collect
                val waiting = downloads.ofPodcast(navKey.itemId).all
                val remainingIds = waiting.mapTo(HashSet()) { it.id }
                if (_uiState.value.waiting.any { it.id !in remainingIds }) refreshPodcast()
                _uiState.update { it.copy(waiting = waiting) }
            }
        }
    }

    fun setSearch(text: String) = _uiState.update { it.copy(search = text) }

    fun toggleOrder() = _uiState.update { it.copy(isNewestFirst = !it.isNewestFirst) }

    fun toggle(index: Int) = _uiState.update {
        val selected = if (index in it.selected) it.selected - index else it.selected + index
        it.copy(selected = selected)
    }

    fun toggleShown() {
        val shown = rows.value.shownMissing
        _uiState.update {
            val areAllSelected = it.selected.containsAll(shown)
            it.copy(selected = if (areAllSelected) it.selected - shown else it.selected + shown)
        }
    }

    fun download() {
        val state = _uiState.value
        val feed = state.feed ?: return
        val picked = state.selected.intersect(rows.value.missing)
        if (picked.isEmpty() || state.sending || state.sent) return
        val episodes = feed.indices.sortedFor(feed, state.isNewestFirst).filter { it in picked }
        _uiState.update { it.copy(sending = true, message = null) }
        viewModelScope.launch {
            val error =
                adminRepository
                    .downloadEpisodes(navKey.itemId, episodes.map { feed[it] })
                    .exceptionOrNull()
            _uiState.update {
                it.copy(sending = false, sent = error == null, message = error?.toDownloadError())
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun Throwable.toDownloadError(): AbsCommandError =
        if (this is AbsTooManyEpisodesException) {
            AbsCommandError(R.string.abs_find_episodes_too_many)
        } else {
            toCommandError(R.string.abs_find_episodes_send_failed)
        }

    private fun toRows(inputs: RowInputs): AbsFeedRows {
        val known = AbsKnownEpisodes(inputs.podcast?.media?.episodes.orEmpty(), inputs.waiting)
        val states = inputs.feed.map(known::stateOf)
        val shown =
            inputs.feed.indices
                .sortedFor(inputs.feed, inputs.isNewestFirst)
                .filter { inputs.feed[it].matchesSearch(inputs.search) }
                .map { AbsFeedRow(it, inputs.feed[it], states[it]) }
        return AbsFeedRows(
            shown = shown,
            missing =
                states.indices.filterTo(HashSet()) { states[it] == AbsFeedEpisodeState.MISSING },
        )
    }

    private fun IntRange.sortedFor(feed: List<AbsFeedEpisode>, isNewestFirst: Boolean): List<Int> =
        if (isNewestFirst) sortedByDescending { feed[it].publishedAt ?: 0L }
        else sortedBy { feed[it].publishedAt ?: 0L }
}
