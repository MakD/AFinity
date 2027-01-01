package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminAuthorKey
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val AUDIBLE_PROVIDER_PREFIX = "audible."
private const val DEFAULT_REGION = "us"

enum class AbsAuthorWork {
    SAVING,
    FINDING,
    CHANGING_PICTURE,
    REMOVING,
}

data class AbsEditAuthorUiState(
    val author: Author? = null,
    val otherNames: Set<String> = emptySet(),
    val loadFailed: Boolean = false,
    val isMissing: Boolean = false,
    val name: String = "",
    val asin: String = "",
    val originalDescription: RichText = RichText(),
    val description: RichText = RichText(),
    val loadCount: Int = 0,
    val canChangePicture: Boolean = false,
    val canDelete: Boolean = false,
    val work: AbsAuthorWork? = null,
    val isDone: Boolean = false,
    val message: AbsCommandError? = null,
) {
    val newName: String
        get() = name.trim()

    val isDirty: Boolean
        get() =
            author != null &&
                (newName != author.name ||
                    asin.trim() != author.asin.orEmpty() ||
                    description != originalDescription)

    val joinsAnother: Boolean
        get() = newName != author?.name && newName in otherNames
}

@HiltViewModel(assistedFactory = AbsEditAuthorViewModel.Factory::class)
class AbsEditAuthorViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @param:Assisted private val navKey: AbsAdminAuthorKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminAuthorKey): AbsEditAuthorViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState =
        MutableStateFlow(
            AbsEditAuthorUiState(
                canChangePicture =
                    audiobookshelfRepository.currentAccount.value?.permissions?.upload == true,
                canDelete =
                    audiobookshelfRepository.currentAccount.value?.permissions?.delete == true,
            ),
        )
    val uiState: StateFlow<AbsEditAuthorUiState> = _uiState.asStateFlow()

    private var region = DEFAULT_REGION

    init {
        load()
        viewModelScope.launch {
            merge(adminRepository.authorChanges, adminRepository.contentChanges).collect {
                if (_uiState.value.work == null) refresh()
            }
        }
    }

    fun load() {
        _uiState.update { it.copy(loadFailed = false) }
        viewModelScope.launch {
            val library = async { adminRepository.getLibrary(navKey.libraryId).getOrNull() }
            refresh()
            region =
                library
                    .await()
                    ?.provider
                    ?.takeIf { it.startsWith(AUDIBLE_PROVIDER_PREFIX) }
                    ?.removePrefix(AUDIBLE_PROVIDER_PREFIX) ?: DEFAULT_REGION
        }
    }

    private suspend fun refresh() {
        val authors = adminRepository.getAuthors(navKey.libraryId).getOrNull()
        val author = authors?.firstOrNull { it.id == navKey.authorId }
        _uiState.update { state ->
            when {
                state.isDone -> state
                authors == null -> state.copy(loadFailed = state.author == null)
                author == null -> state.copy(isMissing = true)
                else ->
                    state
                        .copy(
                            otherNames =
                                authors.filter { it.id != author.id }.mapTo(HashSet()) { it.name },
                        )
                        .withAuthor(author)
            }
        }
    }

    fun setName(name: String) = _uiState.update { it.copy(name = name) }

    fun setAsin(asin: String) = _uiState.update { it.copy(asin = asin) }

    fun setDescription(description: RichText) = _uiState.update {
        it.copy(description = description)
    }

    fun save() {
        val state = _uiState.value
        val changes = state.changes()
        if (changes.isEmpty() || state.newName.isEmpty()) return
        run(AbsAuthorWork.SAVING, R.string.abs_author_save_failed) {
            adminRepository.updateAuthor(navKey.authorId, changes).onSuccess { finish() }
        }
    }

    fun findDetails() {
        val state = _uiState.value
        val author = state.author ?: return
        val typedAsin = state.asin.trim()
        val searchesByName = state.newName != author.name && typedAsin == author.asin.orEmpty()
        run(AbsAuthorWork.FINDING, R.string.abs_author_find_failed) {
            adminRepository
                .matchAuthor(
                    authorId = navKey.authorId,
                    asin = if (searchesByName) "" else typedAsin,
                    name = state.newName.ifEmpty { author.name },
                    region = region,
                )
                .onSuccess { found ->
                    _uiState.update {
                        it.withFoundDetails(found.author)
                            .copy(
                                message =
                                    AbsCommandError(
                                        if (found.updated) R.string.abs_author_found
                                        else R.string.abs_author_found_nothing_new,
                                    ),
                            )
                    }
                }
                .recoverCatching { error ->
                    val status = (error as? AbsRequestException)?.status
                    if (status != HttpURLConnection.HTTP_NOT_FOUND) throw error
                    _uiState.update {
                        it.copy(message = AbsCommandError(R.string.abs_author_not_found))
                    }
                }
        }
    }

    fun setPicture(address: String) =
        run(AbsAuthorWork.CHANGING_PICTURE, R.string.abs_author_picture_failed) {
            adminRepository.setAuthorPicture(navKey.authorId, address)
        }

    fun removePicture() =
        run(AbsAuthorWork.CHANGING_PICTURE, R.string.abs_author_picture_failed) {
            adminRepository.removeAuthorPicture(navKey.authorId)
        }

    fun remove() =
        run(AbsAuthorWork.REMOVING, R.string.abs_author_remove_failed) {
            adminRepository.deleteAuthor(navKey.authorId).onSuccess { finish() }
        }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun finish() = _uiState.update { it.copy(isDone = true) }

    private fun run(work: AbsAuthorWork, failureRes: Int, command: suspend () -> Result<*>) {
        if (_uiState.value.work != null) return
        _uiState.update { it.copy(work = work, message = null) }
        viewModelScope.launch {
            command().onFailure { error ->
                _uiState.update { it.copy(message = error.toCommandError(failureRes)) }
            }
            refresh()
            _uiState.update { it.copy(work = null) }
        }
    }

    private fun AbsEditAuthorUiState.changes(): JsonObject = buildJsonObject {
        val current = author ?: return@buildJsonObject
        if (newName != current.name) put("name", newName)
        val newAsin = asin.trim()
        if (newAsin != current.asin.orEmpty()) put("asin", newAsin.ifEmpty { null })
        if (description != originalDescription) {
            put("description", description.toHtml().ifEmpty { null })
        }
    }

    private fun AbsEditAuthorUiState.withFoundDetails(found: Author?): AbsEditAuthorUiState {
        val current = author ?: return this
        if (found == null) return this
        val foundDescription = richTextFromHtml(found.description.orEmpty())
        return copy(
            author = found.copy(name = current.name, numBooks = found.numBooks ?: current.numBooks),
            asin = found.asin.orEmpty(),
            originalDescription = foundDescription,
            description = foundDescription,
            loadCount = loadCount + 1,
        )
    }

    private fun AbsEditAuthorUiState.withAuthor(latest: Author): AbsEditAuthorUiState {
        val latestDescription = richTextFromHtml(latest.description.orEmpty())
        val keepsDescription = author != null && description != originalDescription
        val isDescriptionNew = !keepsDescription && description != latestDescription
        return copy(
            author = latest,
            loadFailed = false,
            isMissing = false,
            name = if (author == null || newName == author.name) latest.name else name,
            asin =
                if (author == null || asin.trim() == author.asin.orEmpty()) latest.asin.orEmpty()
                else asin,
            originalDescription = latestDescription,
            description = if (keepsDescription) description else latestDescription,
            loadCount = if (isDescriptionNew) loadCount + 1 else loadCount,
        )
    }
}
