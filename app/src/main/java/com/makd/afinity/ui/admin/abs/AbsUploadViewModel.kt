package com.makd.afinity.ui.admin.abs

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMatchQuery
import com.makd.afinity.data.models.audiobookshelf.AbsPathTakenException
import com.makd.afinity.data.models.audiobookshelf.AbsUploadFile
import com.makd.afinity.data.models.audiobookshelf.AbsUploadItem
import com.makd.afinity.data.models.audiobookshelf.Folder
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.groupUploadFiles
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsUploadKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FULL_PERCENT = 100L

sealed interface AbsUploadProgress {
    data object Waiting : AbsUploadProgress

    data object LookingUp : AbsUploadProgress

    data class Sending(val sentBytes: Long) : AbsUploadProgress

    data object Done : AbsUploadProgress

    data class Failed(val error: AbsCommandError) : AbsUploadProgress

    data class Taken(val itemTitle: String?) : AbsUploadProgress
}

data class AbsUploadCard(
    val id: Int,
    val item: AbsUploadItem,
    val progress: AbsUploadProgress = AbsUploadProgress.Waiting,
) {
    val isLeft: Boolean
        get() = progress != AbsUploadProgress.Done
}

data class AbsUploadUiState(
    val library: Library? = null,
    val providerName: String? = null,
    val loadFailed: Boolean = false,
    val folder: Folder? = null,
    val looksUp: Boolean = false,
    val cards: List<AbsUploadCard> = emptyList(),
    val ignoredCount: Int = 0,
    val isReading: Boolean = false,
    val isUploading: Boolean = false,
) {
    val isPodcast: Boolean
        get() = library?.mediaType == ABS_PODCAST_MEDIA_TYPE

    val folders: List<Folder>
        get() = library?.folders.orEmpty()

    val cardsLeft: List<AbsUploadCard>
        get() = cards.filter { it.isLeft }

    val canUpload: Boolean
        get() =
            folder != null &&
                cardsLeft.isNotEmpty() &&
                cardsLeft.all {
                    it.progress != AbsUploadProgress.LookingUp &&
                        it.item.directory(isPodcast).isNotEmpty()
                }
}

@HiltViewModel(assistedFactory = AbsUploadViewModel.Factory::class)
class AbsUploadViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    @param:Assisted private val navKey: AbsUploadKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsUploadKey): AbsUploadViewModel
    }

    private val _uiState = MutableStateFlow(AbsUploadUiState())
    val uiState: StateFlow<AbsUploadUiState> = _uiState.asStateFlow()

    private var nextCardId = 0

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val library = adminRepository.getLibrary(navKey.libraryId).getOrNull()
            _uiState.update {
                it.copy(
                    library = library,
                    folder = library?.folders?.firstOrNull(),
                    loadFailed = library == null,
                )
            }
            val providers = adminRepository.getBookProviders().getOrNull().orEmpty()
            _uiState.update { state ->
                state.copy(
                    providerName = providers.firstOrNull { it.value == library?.provider }?.text,
                )
            }
        }
    }

    fun setFolder(folder: Folder) = _uiState.update { it.copy(folder = folder) }

    fun setLooksUp(looksUp: Boolean) {
        _uiState.update { it.copy(looksUp = looksUp) }
        if (looksUp) {
            _uiState.value.cards
                .filter { it.progress == AbsUploadProgress.Waiting }
                .forEach { lookUp(it.id) }
        }
    }

    fun addFiles(files: List<Uri>) = add { adminRepository.describeUploadFiles(files) }

    fun addFolder(folder: Uri) = add { adminRepository.describeUploadFolder(folder) }

    private fun add(read: suspend () -> List<AbsUploadFile>) {
        _uiState.update { it.copy(isReading = true) }
        viewModelScope.launch {
            val selection = groupUploadFiles(read(), _uiState.value.isPodcast)
            val cards = selection.items.map { AbsUploadCard(id = nextCardId++, item = it) }
            _uiState.update {
                it.copy(
                    isReading = false,
                    cards = it.cards + cards,
                    ignoredCount = selection.ignored.size,
                )
            }
            if (_uiState.value.looksUp) cards.forEach { lookUp(it.id) }
        }
    }

    private fun lookUp(cardId: Int) {
        val state = _uiState.value
        val provider = state.library?.provider ?: return
        val item = state.cards.firstOrNull { it.id == cardId }?.item ?: return
        if (state.isPodcast) return
        setProgress(cardId, AbsUploadProgress.LookingUp)
        viewModelScope.launch {
            val found =
                adminRepository
                    .findMatches(
                        AbsMatchQuery(
                            itemId = "",
                            isPodcast = false,
                            provider = provider,
                            title = item.title,
                            author = item.author,
                        ),
                    )
                    .getOrNull()
                    ?.firstOrNull()
                    ?.details
            updateCard(cardId) {
                copy(
                    item =
                        if (found == null) {
                            this.item
                        } else {
                            this.item.copy(
                                title = found.title,
                                author =
                                    found.authors.joinToString(", ").ifEmpty { this.item.author },
                                series = found.series.firstOrNull()?.name ?: this.item.series,
                            )
                        },
                    progress = AbsUploadProgress.Waiting,
                )
            }
        }
    }

    fun edit(cardId: Int, change: AbsUploadItem.() -> AbsUploadItem) =
        updateCard(cardId) {
            copy(item = item.change(), progress = AbsUploadProgress.Waiting)
        }

    fun remove(cardId: Int) = _uiState.update { state ->
        state.copy(cards = state.cards.filterNot { it.id == cardId })
    }

    fun upload() {
        val state = _uiState.value
        val library = state.library ?: return
        val folder = state.folder ?: return
        if (state.isUploading || !state.canUpload) return
        _uiState.update { it.copy(isUploading = true) }
        state.cardsLeft.forEach { setProgress(it.id, AbsUploadProgress.Waiting) }
        viewModelScope.launch {
            state.cardsLeft.forEach { card ->
                setProgress(card.id, send(card, library, folder, state.isPodcast))
            }
            _uiState.update { it.copy(isUploading = false) }
        }
    }

    private suspend fun send(
        card: AbsUploadCard,
        library: Library,
        folder: Folder,
        isPodcast: Boolean,
    ): AbsUploadProgress {
        setProgress(card.id, AbsUploadProgress.Sending(sentBytes = 0))
        val item = if (isPodcast) card.item.copy(author = "", series = "") else card.item
        val size = item.sizeBytes
        var shownPercent = 0L
        val result =
            adminRepository.checkUploadPath(folder, item.directory(isPodcast)).mapCatching {
                adminRepository
                    .uploadItem(item, library, folder) { sentBytes ->
                        val percent = if (size > 0) sentBytes * FULL_PERCENT / size else 0L
                        if (percent != shownPercent) {
                            shownPercent = percent
                            setProgress(card.id, AbsUploadProgress.Sending(sentBytes))
                        }
                    }
                    .getOrThrow()
            }
        return result.fold(
            onSuccess = { AbsUploadProgress.Done },
            onFailure = { error ->
                if (error is AbsPathTakenException) {
                    AbsUploadProgress.Taken(error.itemTitle)
                } else {
                    AbsUploadProgress.Failed(error.toCommandError(R.string.abs_upload_failed))
                }
            },
        )
    }

    private fun setProgress(cardId: Int, progress: AbsUploadProgress) =
        updateCard(cardId) { copy(progress = progress) }

    private fun updateCard(cardId: Int, change: AbsUploadCard.() -> AbsUploadCard) =
        _uiState.update { state ->
            state.copy(cards = state.cards.map { if (it.id == cardId) it.change() else it })
        }
}
