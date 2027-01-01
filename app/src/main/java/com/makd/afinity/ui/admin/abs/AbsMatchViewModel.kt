package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_GOOGLE
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_ITUNES
import com.makd.afinity.data.models.audiobookshelf.AbsDetailField
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsItemDetails
import com.makd.afinity.data.models.audiobookshelf.AbsMatchQuery
import com.makd.afinity.data.models.audiobookshelf.AbsMatchResult
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.FilterDataResponse
import com.makd.afinity.data.models.audiobookshelf.changesFrom
import com.makd.afinity.data.models.audiobookshelf.hasSameValue
import com.makd.afinity.data.models.audiobookshelf.isAudibleProvider
import com.makd.afinity.data.models.audiobookshelf.names
import com.makd.afinity.data.models.audiobookshelf.withFieldsFrom
import com.makd.afinity.data.models.audiobookshelf.withNames
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsMatchKey
import com.makd.afinity.ui.components.richtext.RichText
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toHtml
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val COVER_URL_KEY = "url"
private val RELOAD_DELAY = 500.milliseconds

data class AbsMatchMessage(val serverText: String?)

data class AbsMatchDraft(
    val field: AbsDetailField,
    val details: AbsItemDetails,
    val description: RichText,
    val pendingName: String = "",
)

data class AbsMatchChoice(
    val result: AbsMatchResult,
    val resultDescription: RichText,
    val details: AbsItemDetails,
    val description: RichText,
    val coverUrl: String?,
    val skippedFields: Set<AbsDetailField>,
    val draft: AbsMatchDraft? = null,
)

data class AbsMatchUiState(
    val loadFailed: Boolean = false,
    val item: AbsEditableItem? = null,
    val itemDescription: RichText = RichText(),
    val canChangeCover: Boolean = false,
    val providers: List<AbsSearchProvider> = emptyList(),
    val provider: String = ABS_PROVIDER_GOOGLE,
    val title: String = "",
    val author: String = "",
    val searching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFailed: Boolean = false,
    val results: List<AbsMatchResult> = emptyList(),
    val known: FilterDataResponse = FilterDataResponse(),
    val choice: AbsMatchChoice? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val message: AbsMatchMessage? = null,
) {
    val isPodcast: Boolean
        get() = item?.details?.isPodcast == true

    val showAuthor: Boolean
        get() = !isPodcast && provider != ABS_PROVIDER_ITUNES

    val canSearch: Boolean
        get() = !searching && title.isNotBlank()

    val changedFields: List<AbsDetailField>
        get() = choice?.result?.fields.orEmpty().sorted().filter { isChanged(it) }

    val sameFields: List<AbsDetailField>
        get() =
            choice?.result?.fields.orEmpty().sorted().filter {
                it != AbsDetailField.COVER && !isChanged(it)
            }

    val pickedFields: List<AbsDetailField>
        get() = changedFields - choice?.skippedFields.orEmpty()

    private fun isChanged(field: AbsDetailField): Boolean {
        val choice = choice ?: return false
        val current = item?.details ?: return false
        return when (field) {
            AbsDetailField.COVER -> canChangeCover
            AbsDetailField.DESCRIPTION -> choice.resultDescription != itemDescription
            else -> !choice.result.details.hasSameValue(field, current)
        }
    }
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsMatchViewModel.Factory::class)
class AbsMatchViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val preferencesRepository: PreferencesRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:Assisted private val navKey: AbsMatchKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsMatchKey): AbsMatchViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    private val _uiState = MutableStateFlow(AbsMatchUiState())
    val uiState: StateFlow<AbsMatchUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        load()
        viewModelScope.launch { socketManager.keepConnected() }
        viewModelScope.launch {
            socketManager.events
                .filter { it is AbsSocketEvent.ItemsChanged && it.affects(navKey.itemId) }
                .debounce(RELOAD_DELAY)
                .collect {
                    val state = _uiState.value
                    if (!state.saving && !state.saved) load()
                }
        }
        viewModelScope.launch {
            adminRepository.metadataProviderChanges.collect { reloadProviders() }
        }
    }

    private suspend fun reloadProviders() {
        if (_uiState.value.providers.isEmpty()) return
        val providers = adminRepository.getBookProviders().getOrNull().orEmpty()
        if (providers.isEmpty()) return
        val replacement = startProvider(providers)
        _uiState.update { state ->
            val isStillThere = providers.any { it.value == state.provider }
            state.copy(
                providers = providers,
                provider = if (isStillThere) state.provider else replacement,
            )
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadFailed = false) }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val isFirstLoad = _uiState.value.item == null
            val item = adminRepository.getEditableItem(navKey.itemId).getOrNull()
            when {
                item == null -> _uiState.update { it.copy(loadFailed = isFirstLoad) }
                isFirstLoad -> start(item)
                else -> _uiState.update { it.withItem(item) }
            }
        }
    }

    private suspend fun start(item: AbsEditableItem) {
        val details = item.details
        val providers =
            if (details.isPodcast) emptyList()
            else adminRepository.getBookProviders().getOrNull().orEmpty()
        if (!details.isPodcast && providers.isEmpty()) {
            _uiState.update { it.copy(loadFailed = true) }
            return
        }
        val provider = startProvider(providers)
        val searchesByAsin =
            !details.isPodcast && provider.isAudibleProvider && details.asin.isNotBlank()
        val canChangeCover =
            audiobookshelfRepository.currentAccount.value?.permissions?.upload == true
        _uiState.update {
            it.withItem(item)
                .copy(
                    canChangeCover = canChangeCover,
                    providers = providers,
                    provider = provider,
                    title = if (searchesByAsin) details.asin else details.title,
                    author = if (searchesByAsin) "" else details.authors.joinToString(", "),
                )
        }
        search()
        viewModelScope.launch {
            adminRepository.getKnownNames(item.libraryId).onSuccess { known ->
                _uiState.update { it.copy(known = known) }
            }
        }
    }

    private suspend fun startProvider(providers: List<AbsSearchProvider>): String {
        val names = providers.map { it.value }
        val lastUsed = preferencesRepository.getAbsMatchProvider()
        return lastUsed?.takeIf { it in names }
            ?: names.firstOrNull { it == ABS_PROVIDER_GOOGLE }
            ?: names.firstOrNull()
            ?: ABS_PROVIDER_GOOGLE
    }

    private fun AbsMatchUiState.withItem(item: AbsEditableItem): AbsMatchUiState =
        copy(
            loadFailed = false,
            item = item,
            itemDescription = richTextFromHtml(item.description),
        )

    fun setProvider(provider: String) = _uiState.update { it.copy(provider = provider) }

    fun setTitle(title: String) = _uiState.update { it.copy(title = title) }

    fun setAuthor(author: String) = _uiState.update { it.copy(author = author) }

    fun search() {
        val state = _uiState.value
        if (!state.canSearch) return
        val query =
            AbsMatchQuery(
                itemId = navKey.itemId,
                isPodcast = state.isPodcast,
                provider = state.provider,
                title = state.title.trim(),
                author = if (state.showAuthor) state.author.trim() else "",
            )
        _uiState.update {
            it.copy(
                searching = true,
                hasSearched = true,
                searchFailed = false,
                results = emptyList(),
            )
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (!query.isPodcast) preferencesRepository.setAbsMatchProvider(query.provider)
            val result = adminRepository.findMatches(query)
            _uiState.update {
                it.copy(
                    searching = false,
                    searchFailed = result.isFailure,
                    results = result.getOrNull().orEmpty(),
                )
            }
        }
    }

    fun choose(result: AbsMatchResult) {
        viewModelScope.launch {
            val skippedNames = preferencesRepository.getAbsMatchSkippedFields()
            val description = richTextFromHtml(result.description)
            _uiState.update {
                it.copy(
                    choice =
                        AbsMatchChoice(
                            result = result,
                            resultDescription = description,
                            details = result.details,
                            description = description,
                            coverUrl = result.covers.firstOrNull(),
                            skippedFields =
                                AbsDetailField.entries.filterTo(mutableSetOf()) { field ->
                                    field.name in skippedNames
                                },
                        ),
                )
            }
        }
    }

    fun closeChoice() = _uiState.update { if (it.saving) it else it.copy(choice = null) }

    fun toggle(field: AbsDetailField) = updateChoice {
        copy(
            skippedFields =
                if (field in skippedFields) skippedFields - field else skippedFields + field,
        )
    }

    fun toggleAll() {
        val state = _uiState.value
        val fields = state.changedFields.toSet()
        val areAllPicked = state.pickedFields.size == fields.size
        updateChoice {
            copy(
                skippedFields =
                    if (areAllPicked) skippedFields + fields else skippedFields - fields,
            )
        }
    }

    fun setCover(url: String) = updateChoice { copy(coverUrl = url) }

    fun openDraft(field: AbsDetailField) = updateChoice {
        copy(draft = AbsMatchDraft(field, details, description))
    }

    fun editDraft(change: AbsMatchDraft.() -> AbsMatchDraft) = updateChoice {
        copy(draft = draft?.change())
    }

    fun addDraftNames(text: String) {
        val known = _uiState.value.known
        editDraft { withNamesAdded(text, known) }
    }

    fun finishDraft() {
        val known = _uiState.value.known
        updateChoice {
            val finished = draft?.withNamesAdded(draft.pendingName, known)
            when {
                finished == null -> this
                finished.details == details && finished.description == description ->
                    copy(draft = null)

                else ->
                    copy(
                        details = finished.details,
                        description = finished.description,
                        skippedFields = skippedFields - finished.field,
                        draft = null,
                    )
            }
        }
    }

    fun dismissDraft() = updateChoice { copy(draft = null) }

    private fun AbsMatchDraft.withNamesAdded(
        text: String,
        known: FilterDataResponse,
    ): AbsMatchDraft {
        val names = details.names(field) ?: return this
        return copy(
            details = details.withNames(field, names.withTypedNames(text, known.knownNames(field))),
            pendingName = "",
        )
    }

    private fun updateChoice(change: AbsMatchChoice.() -> AbsMatchChoice) = _uiState.update {
        if (it.saving) it else it.copy(choice = it.choice?.change())
    }

    fun save() {
        val state = _uiState.value
        val item = state.item ?: return
        val choice = state.choice ?: return
        val picked = state.pickedFields
        if (state.saving || picked.isEmpty()) return
        val changes = changes(item, choice, picked)
        _uiState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            preferencesRepository.setAbsMatchSkippedFields(
                choice.skippedFields.mapTo(mutableSetOf()) { it.name },
            )
            val result =
                if (changes.isEmpty()) Result.success(Unit)
                else adminRepository.updateItem(item.id, changes)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { current.copy(saving = false, saved = true) },
                    onFailure = { error ->
                        current.copy(
                            saving = false,
                            message = AbsMatchMessage(error.absServerMessage()),
                        )
                    },
                )
            }
        }
    }

    private fun changes(
        item: AbsEditableItem,
        choice: AbsMatchChoice,
        picked: List<AbsDetailField>,
    ): JsonObject {
        val description =
            when {
                AbsDetailField.DESCRIPTION !in picked -> null
                choice.description == choice.resultDescription -> choice.result.description
                else -> choice.description.toHtml()
            }
        val cover = choice.coverUrl.takeIf { AbsDetailField.COVER in picked }
        val details = item.details.withFieldsFrom(choice.details, picked)
        val changes = details.changesFrom(item.details, description)
        return if (cover == null) changes
        else JsonObject(changes + (COVER_URL_KEY to JsonPrimitive(cover)))
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
