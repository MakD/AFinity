package com.makd.afinity.ui.admin.abs

import com.makd.afinity.R
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.audiobookshelf.AbsFeedTarget
import com.makd.afinity.data.models.audiobookshelf.AbsNewRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L
private const val SLUG_IN_USE = "Slug already in use"

enum class AbsRssFeedPanel {
    OPEN,
    DETAILS,
    CLOSE,
}

data class AbsRssFeedUiState(
    val feed: AbsRssFeed? = null,
    val address: String = "",
    val canManage: Boolean = false,
    val isVisible: Boolean = false,
    val panel: AbsRssFeedPanel? = null,
    val isBusy: Boolean = false,
    val usedSlug: String? = null,
    val error: AbsCommandError? = null,
)

private data class FeedWork(
    val feed: AbsRssFeed? = null,
    val panel: AbsRssFeedPanel? = null,
    val isBusy: Boolean = false,
    val usedSlug: String? = null,
    val error: AbsCommandError? = null,
) {
    fun withFeed(current: AbsRssFeed?): FeedWork =
        copy(
            feed = current,
            panel =
                when {
                    current == null -> panel.takeIf { it == AbsRssFeedPanel.OPEN }
                    panel == AbsRssFeedPanel.OPEN -> AbsRssFeedPanel.DETAILS
                    else -> panel
                },
        )
}

class AbsRssFeedController
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    offlineModeManager: OfflineModeManager,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val scope: CoroutineScope,
    @param:Assisted val target: AbsFeedTarget,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope, target: AbsFeedTarget): AbsRssFeedController
    }

    private val work = MutableStateFlow(FeedWork())

    val state: StateFlow<AbsRssFeedUiState> =
        combine(
                work,
                audiobookshelfRepository.currentAccount,
                audiobookshelfRepository.currentConfig.map {
                    audiobookshelfRepository.getShareAddress().orEmpty()
                },
                offlineModeManager.isOffline,
            ) { current, account, address, isOffline ->
                val canManage = account?.isAdmin == true
                AbsRssFeedUiState(
                    feed = current.feed,
                    address = address,
                    canManage = canManage,
                    isVisible =
                        !isOffline && address.isNotEmpty() && (canManage || current.feed != null),
                    panel = current.panel,
                    isBusy = current.isBusy,
                    usedSlug = current.usedSlug,
                    error = current.error,
                )
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AbsRssFeedUiState())

    init {
        scope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.FeedChanged && event.feed.entityId == target.id) {
                    work.update {
                        when {
                            event.isOpen -> it.withFeed(event.feed)
                            it.feed?.id == event.feed.id -> it.withFeed(null)
                            else -> it
                        }
                    }
                }
            }
        }
    }

    fun onLoaded(feed: AbsRssFeed?) = work.update { if (it.isBusy) it else it.withFeed(feed) }

    fun show() = work.update {
        it.copy(
            panel = if (it.feed == null) AbsRssFeedPanel.OPEN else AbsRssFeedPanel.DETAILS,
            usedSlug = null,
            error = null,
        )
    }

    fun askToClose() = work.update { it.copy(panel = AbsRssFeedPanel.CLOSE, error = null) }

    fun dismiss() = work.update {
        when {
            it.isBusy -> it
            it.panel == AbsRssFeedPanel.CLOSE ->
                it.copy(panel = AbsRssFeedPanel.DETAILS, error = null)
            else -> it.copy(panel = null, error = null)
        }
    }

    fun open(feed: AbsNewRssFeed) {
        if (work.value.isBusy) return
        work.update { it.copy(isBusy = true, usedSlug = null, error = null) }
        scope.launch {
            adminRepository
                .openFeed(target, feed)
                .onSuccess { opened ->
                    work.update { it.withFeed(opened).copy(isBusy = false) }
                }
                .onFailure { error ->
                    val isSlugUsed = error.absServerMessage() == SLUG_IN_USE
                    work.update {
                        when {
                            it.feed != null -> it.copy(isBusy = false)
                            isSlugUsed -> it.copy(isBusy = false, usedSlug = feed.slug)
                            else ->
                                it.copy(
                                    isBusy = false,
                                    error = error.toCommandError(R.string.abs_feeds_open_failed),
                                )
                        }
                    }
                }
        }
    }

    fun close() {
        val feed = work.value.feed ?: return
        if (work.value.isBusy) return
        work.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            adminRepository
                .closeFeed(feed.id)
                .onSuccess {
                    work.update {
                        val current = if (it.feed?.id == feed.id) it.withFeed(null) else it
                        current.copy(isBusy = false)
                    }
                }
                .onFailure { error ->
                    work.update {
                        it.copy(
                            isBusy = false,
                            error = error.toCommandError(R.string.abs_feeds_close_failed),
                        )
                    }
                }
        }
    }
}
