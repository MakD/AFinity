package com.makd.afinity.ui.admin.abs

import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsItemShare
import com.makd.afinity.data.models.audiobookshelf.AbsMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsNewMediaShare
import com.makd.afinity.data.models.audiobookshelf.AbsShareUnit
import com.makd.afinity.data.models.audiobookshelf.newShareSlug
import com.makd.afinity.data.models.audiobookshelf.shareEnd
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEFAULT_AMOUNT = "0"
private const val MAX_AMOUNT_LENGTH = 4
private val NOT_ALLOWED_IN_SLUG = Regex("[^A-Za-z0-9_-]")

data class AbsShareForm(
    val slug: String,
    val amount: String = DEFAULT_AMOUNT,
    val unit: AbsShareUnit = AbsShareUnit.DAYS,
    val isDownloadable: Boolean = false,
) {
    fun endsAt(now: Long): Long? = shareEnd(now, amount.toIntOrNull() ?: 0, unit)

    override fun toString(): String = "AbsShareForm"
}

data class AbsShareUiState(
    val isOpen: Boolean = false,
    val item: AbsItemShare? = null,
    val loadFailed: Boolean = false,
    val address: String = "",
    val form: AbsShareForm = AbsShareForm(slug = ""),
    val isBusy: Boolean = false,
    val error: AbsCommandError? = null,
) {
    val share: AbsMediaShare?
        get() = item?.share
}

class AbsShareController
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val scope: CoroutineScope,
    @param:Assisted private val itemId: String,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope, itemId: String): AbsShareController
    }

    private val _state = MutableStateFlow(AbsShareUiState())
    val state: StateFlow<AbsShareUiState> = _state.asStateFlow()

    init {
        scope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.ShareChanged) onShareChanged(event)
            }
        }
    }

    private fun onShareChanged(event: AbsSocketEvent.ShareChanged) = _state.update { state ->
        val item = state.item ?: return@update state
        when {
            event.isOpen && event.share.mediaId == item.mediaId ->
                state.copy(item = item.copy(share = event.share))
            !event.isOpen && event.share.id == item.share?.id ->
                state.copy(item = item.copy(share = null))
            else -> state
        }
    }

    fun show() {
        _state.update {
            AbsShareUiState(isOpen = true, form = AbsShareForm(slug = newShareSlug()))
        }
        scope.launch {
            val address = audiobookshelfRepository.getShareAddress().orEmpty()
            _state.update { it.copy(address = address) }
        }
        load()
    }

    fun load() {
        _state.update { it.copy(loadFailed = false) }
        scope.launch {
            adminRepository
                .getItemShare(itemId)
                .onSuccess { item -> _state.update { it.copy(item = item) } }
                .onFailure { _state.update { it.copy(loadFailed = true) } }
        }
    }

    fun dismiss() = _state.update { if (it.isBusy) it else it.copy(isOpen = false) }

    fun setSlug(slug: String) = edit { copy(slug = slug.replace(NOT_ALLOWED_IN_SLUG, "")) }

    fun setAmount(amount: String) = edit {
        copy(amount = amount.filter { it.isDigit() }.take(MAX_AMOUNT_LENGTH))
    }

    fun setUnit(unit: AbsShareUnit) = edit { copy(unit = unit) }

    fun setDownloadable(isDownloadable: Boolean) = edit { copy(isDownloadable = isDownloadable) }

    private fun edit(change: AbsShareForm.() -> AbsShareForm) = _state.update {
        it.copy(form = it.form.change(), error = null)
    }

    fun create() {
        val state = _state.value
        val item = state.item ?: return
        val form = state.form
        if (state.isBusy || form.slug.isEmpty()) return
        val share =
            AbsNewMediaShare(
                mediaId = item.mediaId,
                slug = form.slug,
                endsAt = form.endsAt(System.currentTimeMillis()),
                isDownloadable = form.isDownloadable,
            )
        run(R.string.abs_share_create_failed) {
            adminRepository.createShare(share).map { it }
        }
    }

    fun close() {
        val share = _state.value.share ?: return
        if (_state.value.isBusy) return
        run(R.string.abs_share_close_failed) {
            adminRepository.closeShare(share.id).map { null }
        }
    }

    private fun run(failureRes: Int, command: suspend () -> Result<AbsMediaShare?>) {
        _state.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            val result = command()
            _state.update { current ->
                result.fold(
                    onSuccess = { share ->
                        current.copy(isBusy = false, item = current.item?.copy(share = share))
                    },
                    onFailure = { error ->
                        current.copy(isBusy = false, error = error.toCommandError(failureRes))
                    },
                )
            }
        }
    }
}
