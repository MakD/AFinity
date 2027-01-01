package com.makd.afinity.ui.admin.abs

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_AUDIOBOOK_COVERS
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_GOOGLE
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_ITUNES
import com.makd.afinity.data.models.audiobookshelf.AbsCoverQuery
import com.makd.afinity.data.models.audiobookshelf.AbsCoverSearchEvent
import com.makd.afinity.data.models.audiobookshelf.AbsEditableItem
import com.makd.afinity.data.models.audiobookshelf.AbsImageFile
import com.makd.afinity.data.models.audiobookshelf.AbsSearchProvider
import com.makd.afinity.data.models.audiobookshelf.coverFileExtension
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.data.repository.admin.ImageBounds
import com.makd.afinity.data.repository.admin.PickedImage
import com.makd.afinity.data.repository.admin.imageBounds
import com.makd.afinity.data.repository.admin.readPickedImage
import com.makd.afinity.data.websocket.AbsSocketEvent
import com.makd.afinity.data.websocket.AudiobookshelfSocketManager
import com.makd.afinity.navigation.AbsCoverKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private val RELOAD_DELAY = 500.milliseconds

data class AbsCoverMessage(@param:StringRes val textRes: Int, val serverText: String? = null)

data class AbsFoundCover(val url: String, val provider: String)

sealed interface AbsCoverPreview {
    data object Current : AbsCoverPreview

    data class Web(val url: String, val provider: String?) : AbsCoverPreview

    data class OwnFile(val file: AbsImageFile) : AbsCoverPreview

    data class Upload(val image: PickedImage, val bounds: ImageBounds) : AbsCoverPreview
}

data class AbsCoverUiState(
    val loadFailed: Boolean = false,
    val item: AbsEditableItem? = null,
    val canUpload: Boolean = false,
    val canDelete: Boolean = false,
    val providers: List<AbsSearchProvider> = emptyList(),
    val provider: String = ABS_PROVIDER_GOOGLE,
    val title: String = "",
    val author: String = "",
    val searching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFailed: Boolean = false,
    val providersFailed: Boolean = false,
    val results: List<AbsFoundCover> = emptyList(),
    val preview: AbsCoverPreview? = null,
    val busy: Boolean = false,
    val message: AbsCoverMessage? = null,
) {
    val isPodcast: Boolean
        get() = item?.details?.isPodcast == true

    val showAuthor: Boolean
        get() =
            !isPodcast &&
                provider != ABS_PROVIDER_ITUNES &&
                provider != ABS_PROVIDER_AUDIOBOOK_COVERS

    val canSearch: Boolean
        get() = canUpload && !searching && title.isNotBlank()

    val ownFiles: List<AbsImageFile>
        get() {
            val files = item?.imageFiles.orEmpty()
            return if (files.any { !isCurrent(it) }) files else emptyList()
        }

    fun isCurrent(file: AbsImageFile): Boolean = file.path == item?.coverPath

    fun providerName(provider: String): String =
        providers.firstOrNull { it.value == provider }?.text ?: provider
}

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = AbsCoverViewModel.Factory::class)
class AbsCoverViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val preferencesRepository: PreferencesRepository,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val socketManager: AudiobookshelfSocketManager,
    @param:ApplicationContext private val context: Context,
    @param:Assisted private val navKey: AbsCoverKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsCoverKey): AbsCoverViewModel
    }

    val imageBase: String
        get() = audiobookshelfRepository.currentConfig.value?.imageBase.orEmpty()

    val fileAuthorization: String?
        get() = securePreferencesRepository.getCachedAudiobookshelfToken()?.let { "Bearer $it" }

    private val _uiState = MutableStateFlow(AbsCoverUiState())
    val uiState: StateFlow<AbsCoverUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            audiobookshelfRepository.currentAccount
                .map { it?.permissions }
                .distinctUntilChanged()
                .collect { permissions ->
                    _uiState.update {
                        it.copy(
                            canUpload = permissions?.upload == true,
                            canDelete = permissions?.delete == true,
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
            adminRepository.metadataProviderChanges.collect { reloadProviders() }
        }
    }

    private suspend fun reloadProviders() {
        val current = _uiState.value
        if (current.isPodcast || current.providers.isEmpty()) return
        val providers = adminRepository.getCoverProviders(isPodcast = false).getOrNull().orEmpty()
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

    private fun load(): Job {
        loadJob?.cancel()
        val job = viewModelScope.launch {
            val isFirstLoad = _uiState.value.item == null
            val item = adminRepository.getEditableItem(navKey.itemId).getOrNull()
            when {
                item == null -> _uiState.update { it.copy(loadFailed = isFirstLoad) }
                isFirstLoad -> start(item)
                else -> _uiState.update { it.copy(item = item) }
            }
        }
        loadJob = job
        return job
    }

    private suspend fun start(item: AbsEditableItem) {
        val details = item.details
        val providers = adminRepository.getCoverProviders(details.isPodcast).getOrNull().orEmpty()
        if (providers.isEmpty() && !details.isPodcast && _uiState.value.canUpload) {
            _uiState.update { it.copy(loadFailed = true) }
            return
        }
        val provider = if (details.isPodcast) ABS_PROVIDER_ITUNES else startProvider(providers)
        _uiState.update {
            it.copy(
                loadFailed = false,
                item = item,
                providers = providers,
                provider = provider,
                title = details.title,
                author = details.authors.joinToString(", "),
            )
        }
    }

    private suspend fun startProvider(providers: List<AbsSearchProvider>): String {
        val names = providers.map { it.value }
        return listOf(
                preferencesRepository.getAbsCoverProvider(),
                preferencesRepository.getAbsMatchProvider(),
                ABS_PROVIDER_GOOGLE,
            )
            .firstOrNull { it in names } ?: names.firstOrNull() ?: ABS_PROVIDER_GOOGLE
    }

    fun setProvider(provider: String) = _uiState.update { it.copy(provider = provider) }

    fun setTitle(title: String) = _uiState.update { it.copy(title = title) }

    fun setAuthor(author: String) = _uiState.update { it.copy(author = author) }

    fun search() {
        val state = _uiState.value
        if (!state.canSearch) return
        val query =
            AbsCoverQuery(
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
                providersFailed = false,
                results = emptyList(),
            )
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (!query.isPodcast) preferencesRepository.setAbsCoverProvider(query.provider)
            val isComplete =
                try {
                    adminRepository.searchCovers(query).collect { event ->
                        _uiState.update { it.withSearchEvent(event) }
                    }
                    true
                } catch (e: IOException) {
                    Timber.w(e, "Cover search failed")
                    false
                }
            _uiState.update { it.copy(searching = false, searchFailed = !isComplete) }
        }
    }

    private fun AbsCoverUiState.withSearchEvent(event: AbsCoverSearchEvent): AbsCoverUiState =
        when (event) {
            is AbsCoverSearchEvent.ProviderFailed -> copy(providersFailed = true)
            is AbsCoverSearchEvent.Found ->
                copy(
                    results =
                        (results + event.urls.map { AbsFoundCover(it, event.provider) })
                            .distinctBy { it.url },
                )
        }

    fun stopSearch() {
        searchJob?.cancel()
        _uiState.update { it.copy(searching = false, hasSearched = it.results.isNotEmpty()) }
    }

    fun openPreview(preview: AbsCoverPreview) = _uiState.update {
        if (it.busy) it else it.copy(preview = preview)
    }

    fun closePreview() = _uiState.update { it.copy(preview = null) }

    fun pick(uri: Uri) {
        viewModelScope.launch {
            val image = context.contentResolver.readPickedImage(uri)
            val bounds = image?.let {
                withContext(Dispatchers.Default) {
                    imageBounds { options ->
                        BitmapFactory.decodeByteArray(it.bytes, 0, it.bytes.size, options)
                    }
                }
            }
            val mimeType = bounds?.mimeType
            when {
                image == null -> show(AbsCoverMessage(R.string.admin_image_file_unreadable))
                bounds == null || mimeType == null || coverFileExtension(mimeType) == null ->
                    show(AbsCoverMessage(R.string.abs_cover_wrong_type))

                else ->
                    openPreview(
                        AbsCoverPreview.Upload(PickedImage(image.bytes, mimeType), bounds),
                    )
            }
        }
    }

    fun usePreview() {
        val itemId = navKey.itemId
        when (val preview = _uiState.value.preview) {
            is AbsCoverPreview.Web ->
                runAction(R.string.admin_image_updated) {
                    adminRepository.setCoverFromAddress(itemId, preview.url)
                }

            is AbsCoverPreview.OwnFile ->
                runAction(R.string.admin_image_updated) {
                    adminRepository.setCoverFromFile(itemId, preview.file)
                }

            is AbsCoverPreview.Upload ->
                runAction(R.string.admin_image_updated) {
                    adminRepository.uploadCover(itemId, preview.image)
                }

            AbsCoverPreview.Current,
            null -> Unit
        }
    }

    fun remove() =
        runAction(R.string.admin_image_removed) { adminRepository.removeCover(navKey.itemId) }

    private fun runAction(@StringRes doneRes: Int, action: suspend () -> Result<Unit>) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, preview = null, message = null) }
        viewModelScope.launch {
            val result = action()
            if (result.isSuccess) load().join()
            _uiState.update { it.copy(busy = false) }
            show(
                result.fold(
                    onSuccess = { AbsCoverMessage(doneRes) },
                    onFailure = {
                        AbsCoverMessage(R.string.admin_image_action_failed, it.absServerMessage())
                    },
                ),
            )
        }
    }

    private fun show(message: AbsCoverMessage) = _uiState.update { it.copy(message = message) }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}
