package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsChapterBook
import com.makd.afinity.data.models.audiobookshelf.AbsChapterProblem
import com.makd.afinity.data.models.audiobookshelf.AbsChapterRules
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSaveResult
import com.makd.afinity.data.models.audiobookshelf.AbsChapterSearchResult
import com.makd.afinity.data.models.audiobookshelf.AbsDraftChapter
import com.makd.afinity.data.models.audiobookshelf.AbsFoundChapters
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsChaptersKey
import com.makd.afinity.player.audiobookshelf.AbsChapterPreview
import com.makd.afinity.player.audiobookshelf.AbsChapterPreviewPlayer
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

enum class AbsChapterQuestion {
    REMOVE_ALL,
    CHANGED_MEANWHILE,
}

enum class AbsFindProblem {
    NOT_FOUND,
    INVALID_ASIN,
    FAILED,
}

data class AbsFindChaptersState(
    val asin: String,
    val region: String,
    val searching: Boolean = false,
    val found: AbsFoundChapters? = null,
    val problem: AbsFindProblem? = null,
    val keepStarts: Boolean = false,
    val withoutBranding: Boolean = false,
    val preview: List<AbsDraftChapter> = emptyList(),
) {
    val canSearch: Boolean
        get() = asin.isNotBlank() && !searching

    val runtimeMs: Long
        get() =
            if (found == null) 0L
            else if (withoutBranding) found.withoutBranding().runtimeMs else found.runtimeMs
}

data class AbsChaptersUiState(
    val loadFailed: Boolean = false,
    val book: AbsChapterBook? = null,
    val chapters: List<AbsDraftChapter> = emptyList(),
    val problems: Map<Long, AbsChapterProblem> = emptyMap(),
    val isDirty: Boolean = false,
    val saving: Boolean = false,
    val loadCount: Int = 0,
    val question: AbsChapterQuestion? = null,
    val find: AbsFindChaptersState? = null,
    val isRemoved: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val canSave: Boolean
        get() = isDirty && problems.isEmpty()

    fun withChapters(chapters: List<AbsDraftChapter>): AbsChaptersUiState {
        val book = book ?: return this
        return copy(
            chapters = chapters,
            problems = AbsChapterRules.problems(chapters, book.duration),
            isDirty = AbsChapterRules.isDirty(chapters, book.chapters, book.duration),
        )
    }

    fun withBook(book: AbsChapterBook): AbsChaptersUiState =
        copy(loadFailed = false, book = book, loadCount = loadCount + 1)
            .withChapters(AbsChapterRules.draftOf(book.chapters))
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsChaptersViewModel.Factory::class)
class AbsChaptersViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val preferencesRepository: PreferencesRepository,
    private val socketManager: AudiobookshelfSocketManager,
    private val previewPlayer: AbsChapterPreviewPlayer,
    @param:Assisted private val navKey: AbsChaptersKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsChaptersKey): AbsChaptersViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    val preview: StateFlow<AbsChapterPreview?> = previewPlayer.preview

    private val _uiState = MutableStateFlow(AbsChaptersUiState())
    val uiState: StateFlow<AbsChaptersUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var hasRetriedPreview = false

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect { if (canReload(_uiState.value)) load() }
        }
        viewModelScope.launch {
            socketManager.events.collect { event ->
                if (event is AbsSocketEvent.ItemRemoved && event.itemId == navKey.itemId) {
                    _uiState.update { it.copy(isRemoved = true) }
                }
            }
        }
        viewModelScope.launch { previewPlayer.failures.collect { onPreviewFailed(it) } }
    }

    override fun onCleared() {
        previewPlayer.release()
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun canReload(state: AbsChaptersUiState): Boolean = !state.isDirty && !state.saving

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            adminRepository
                .getChapterBook(navKey.itemId)
                .onSuccess { book ->
                    _uiState.update { state ->
                        when {
                            !canReload(state) -> state
                            state.book.hasSameChapters(book) ->
                                state.copy(loadFailed = false, book = book)
                            else -> state.withBook(book).refreshFind()
                        }
                    }
                }
                .onFailure { error ->
                    val isGone =
                        (error as? AbsRequestException)?.status == HttpURLConnection.HTTP_NOT_FOUND
                    _uiState.update {
                        if (isGone) it.copy(isRemoved = true)
                        else it.copy(loadFailed = it.book == null)
                    }
                }
        }
    }

    private fun AbsChapterBook?.hasSameChapters(other: AbsChapterBook): Boolean =
        this != null &&
            duration == other.duration &&
            AbsChapterRules.isSame(chapters, other.chapters)

    private fun edit(change: (List<AbsDraftChapter>) -> List<AbsDraftChapter>) {
        previewPlayer.stop()
        _uiState.update { state ->
            if (state.saving) state else state.withChapters(change(state.chapters))
        }
    }

    fun change(key: Long, title: String, start: Double) = edit {
        AbsChapterRules.change(it, key, title, start)
    }

    fun insertBelow(key: Long) = edit { AbsChapterRules.insertBelow(it, key) }

    fun remove(keys: Set<Long>) = edit { AbsChapterRules.remove(it, keys) }

    fun shift(seconds: Long, keys: Set<Long>) = edit { AbsChapterRules.shift(it, seconds, keys) }

    fun add(title: String, count: Int) = edit { AbsChapterRules.add(it, title, count) }

    fun takeFromFiles() {
        val book = _uiState.value.book ?: return
        edit { AbsChapterRules.fromFiles(book.files, book.chapters) }
    }

    fun discardChanges() {
        val book = _uiState.value.book ?: return
        edit { AbsChapterRules.draftOf(book.chapters) }
        load()
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSave || state.saving) return
        if (state.chapters.isEmpty()) ask(AbsChapterQuestion.REMOVE_ALL)
        else submit(overwrite = false)
    }

    fun confirmQuestion() {
        val question = _uiState.value.question ?: return
        dismissQuestion()
        submit(overwrite = question == AbsChapterQuestion.CHANGED_MEANWHILE)
    }

    fun dismissQuestion() = _uiState.update { it.copy(question = null) }

    private fun ask(question: AbsChapterQuestion) = _uiState.update { it.copy(question = question) }

    private fun submit(overwrite: Boolean) {
        val state = _uiState.value
        val book = state.book ?: return
        if (state.saving) return
        previewPlayer.stop()
        loadJob?.cancel()
        _uiState.update { it.copy(saving = true) }
        viewModelScope.launch {
            val chapters = AbsChapterRules.payload(state.chapters, book.duration)
            adminRepository
                .saveChapters(book, chapters, overwrite)
                .onSuccess { result ->
                    _uiState.update { it.copy(saving = false) }
                    when (result) {
                        AbsChapterSaveResult.CHANGED_MEANWHILE ->
                            ask(AbsChapterQuestion.CHANGED_MEANWHILE)
                        AbsChapterSaveResult.SAVED,
                        AbsChapterSaveResult.UNCHANGED ->
                            onSaved(
                                book.copy(chapters = AbsChapterRules.chaptersOf(chapters)),
                                isUnchanged = result == AbsChapterSaveResult.UNCHANGED,
                            )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            message = error.toCommandError(R.string.admin_metadata_save_failed),
                        )
                    }
                }
        }
    }

    private fun onSaved(book: AbsChapterBook, isUnchanged: Boolean) {
        val textRes =
            when {
                isUnchanged -> R.string.abs_chapters_unchanged
                book.chapters.isEmpty() -> R.string.abs_chapters_removed
                else -> R.string.abs_chapters_saved
            }
        _uiState.update { it.withBook(book).copy(message = AbsCommandError(textRes)) }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    fun toggleListening(key: Long, start: Double) {
        if (previewPlayer.preview.value?.key == key) {
            previewPlayer.stop()
        } else {
            hasRetriedPreview = false
            listen(key, start)
        }
    }

    fun stopListening() = previewPlayer.stop()

    private fun listen(key: Long, start: Double) {
        val serverUrl = audiobookshelfRepository.currentConfig.value?.serverUrl
        val tracks = _uiState.value.book?.tracks.orEmpty()
        if (serverUrl == null || !previewPlayer.play(serverUrl, tracks, key, start)) {
            showListenError()
        }
    }

    private suspend fun onPreviewFailed(failed: AbsChapterPreview) {
        val canRetry =
            !hasRetriedPreview && audiobookshelfRepository.refreshCurrentAccount().isSuccess
        if (previewPlayer.preview.value != null) return
        if (canRetry) {
            hasRetriedPreview = true
            listen(failed.key, failed.start)
        } else {
            showListenError()
        }
    }

    private fun showListenError() = _uiState.update {
        it.copy(message = AbsCommandError(R.string.abs_chapters_listen_failed))
    }

    fun openFind() {
        val book = _uiState.value.book ?: return
        previewPlayer.stop()
        viewModelScope.launch {
            val region =
                preferencesRepository.getAbsChapterRegion()?.takeIf {
                    it in AbsChapterRules.regions
                } ?: AbsChapterRules.regions.first()
            _uiState.update {
                it.copy(
                    find =
                        AbsFindChaptersState(asin = book.item.details.asin.trim(), region = region),
                )
            }
        }
    }

    fun closeFind() {
        searchJob?.cancel()
        _uiState.update { it.copy(find = null) }
    }

    fun setAsin(asin: String) = updateFind { it.copy(asin = asin) }

    fun setRegion(region: String) = updateFind { it.copy(region = region) }

    fun setKeepStarts(keep: Boolean) = updateFind { it.copy(keepStarts = keep) }

    fun setWithoutBranding(without: Boolean) = updateFind { it.copy(withoutBranding = without) }

    fun search() {
        val find = _uiState.value.find ?: return
        if (!find.canSearch) return
        updateFind { it.copy(searching = true, found = null, problem = null) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            preferencesRepository.setAbsChapterRegion(find.region)
            val result = adminRepository.findChapters(find.asin.trim(), find.region)
            updateFind { state ->
                val searched =
                    state.copy(searching = false, keepStarts = false, withoutBranding = false)
                when (val answer = result.getOrNull()) {
                    is AbsChapterSearchResult.Found -> searched.copy(found = answer.chapters)
                    AbsChapterSearchResult.NotFound ->
                        searched.copy(problem = AbsFindProblem.NOT_FOUND)
                    AbsChapterSearchResult.InvalidAsin ->
                        searched.copy(problem = AbsFindProblem.INVALID_ASIN)
                    null -> searched.copy(problem = AbsFindProblem.FAILED)
                }
            }
        }
    }

    fun useFoundChapters() {
        val preview = _uiState.value.find?.preview.orEmpty()
        if (preview.isEmpty()) return
        edit { preview }
        closeFind()
    }

    private fun updateFind(change: (AbsFindChaptersState) -> AbsFindChaptersState) =
        _uiState.update { state ->
            state.find?.let { state.copy(find = change(it)).refreshFind() } ?: state
        }

    private fun AbsChaptersUiState.refreshFind(): AbsChaptersUiState {
        val find = find ?: return this
        val book = book ?: return this
        val preview =
            find.found?.let {
                AbsChapterRules.fromFound(
                    found = it,
                    saved = book.chapters,
                    duration = book.duration,
                    keepStarts = find.keepStarts,
                    withoutBranding = find.withoutBranding,
                )
            }
        return copy(find = find.copy(preview = preview.orEmpty()))
    }
}
