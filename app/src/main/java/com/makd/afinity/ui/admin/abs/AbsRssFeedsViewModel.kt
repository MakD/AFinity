package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsRssFeedsUiState(
    val feeds: List<AbsRssFeed>? = null,
    val address: String = "",
    val failed: Boolean = false,
    val openFeedId: String? = null,
    val closingFeedId: String? = null,
    val isBusy: Boolean = false,
    val closeError: AbsCommandError? = null,
) {
    val openFeed: AbsRssFeed?
        get() = feeds?.firstOrNull { it.id == openFeedId }

    val closingFeed: AbsRssFeed?
        get() = feeds?.firstOrNull { it.id == closingFeedId }
}

@HiltViewModel
class AbsRssFeedsViewModel
@Inject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
) : ViewModel() {

    private val loadState = MutableStateFlow(AbsRssFeedsUiState())
    private var fetchJob: Job? = null

    val state: StateFlow<AbsRssFeedsUiState> =
        combine(
                loadState,
                audiobookshelfRepository.currentConfig.map {
                    audiobookshelfRepository.getShareAddress().orEmpty()
                },
            ) { loaded, address ->
                loaded.copy(address = address)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsRssFeedsUiState(),
            )

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    init {
        fetch()
        viewModelScope.launch {
            merge(adminRepository.serverResyncs, adminRepository.feedChanges).collect { fetch() }
        }
    }

    fun retry() {
        loadState.update { it.copy(failed = false) }
        fetch()
    }

    fun showDetails(feed: AbsRssFeed) = loadState.update { it.copy(openFeedId = feed.id) }

    fun hideDetails() = loadState.update { it.copy(openFeedId = null) }

    fun askToClose(feed: AbsRssFeed) = loadState.update {
        it.copy(closingFeedId = feed.id, closeError = null)
    }

    fun dismissClose() = loadState.update {
        if (it.isBusy) it else it.copy(closingFeedId = null, closeError = null)
    }

    fun close(feed: AbsRssFeed) {
        if (loadState.value.isBusy) return
        loadState.update { it.copy(isBusy = true, closeError = null) }
        viewModelScope.launch {
            adminRepository
                .closeFeed(feed.id)
                .onSuccess {
                    loadState.update { state ->
                        state.copy(
                            feeds = state.feeds?.filterNot { it.id == feed.id },
                            openFeedId = null,
                            closingFeedId = null,
                            isBusy = false,
                        )
                    }
                }
                .onFailure { error ->
                    loadState.update {
                        it.copy(
                            isBusy = false,
                            closeError = error.toCommandError(R.string.abs_feeds_close_failed),
                        )
                    }
                }
            fetch()
        }
    }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            adminRepository
                .getFeeds()
                .onSuccess { feeds -> loadState.update { it.copy(feeds = feeds, failed = false) } }
                .onFailure { loadState.update { it.copy(failed = it.feeds == null) } }
        }
    }
}
