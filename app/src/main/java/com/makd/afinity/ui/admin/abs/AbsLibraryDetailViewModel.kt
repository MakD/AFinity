package com.makd.afinity.ui.admin.abs

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.data.models.audiobookshelf.ABS_MEDIA_TYPE_PODCAST
import com.makd.afinity.data.models.audiobookshelf.AbsEpisodeDownloads
import com.makd.afinity.data.models.audiobookshelf.AbsLibraryFormOptions
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.UserPermissions
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminLibraryKey
import com.makd.afinity.ui.admin.config.ConfigFormEditor
import com.makd.afinity.ui.admin.config.LoadedConfigForm
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsLibraryDetailUiState(
    val library: Library? = null,
    val failed: Boolean = false,
    val missing: Boolean = false,
    val timeZone: String? = null,
    val task: AbsTask? = null,
    val isStopping: Boolean = false,
    val isRemoving: Boolean = false,
    val isChangingFolders: Boolean = false,
    val isExporting: Boolean = false,
    val episodeDownloads: AbsEpisodeDownloads? = null,
) {
    val folderPaths: List<String>
        get() = library?.folders.orEmpty().map { it.fullPath }
}

data class AbsPeopleCounts(val authors: Int, val narrators: Int)

private data class LoadedLibrary(
    val library: Library? = null,
    val failed: Boolean = false,
    val missing: Boolean = false,
    val stoppingTaskId: String? = null,
    val isChangingFolders: Boolean = false,
    val isExporting: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = AbsLibraryDetailViewModel.Factory::class)
class AbsLibraryDetailViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    audiobookshelfRepository: AudiobookshelfRepository,
    @Assisted private val navKey: AbsAdminLibraryKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminLibraryKey): AbsLibraryDetailViewModel
    }

    val isScheduleMissing: Boolean = navKey.isScheduleMissing

    private val formOptions = MutableStateFlow<AbsLibraryFormOptions?>(null)

    private val loaded =
        MutableStateFlow(
            LoadedLibrary(library = findLibrary(adminRepository.libraries.value?.getOrNull())),
        )

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    private val _exportMessages = MutableSharedFlow<AbsLibraryMessage>(extraBufferCapacity = 1)
    val exportMessages: SharedFlow<AbsLibraryMessage> = _exportMessages.asSharedFlow()

    val permissions: StateFlow<UserPermissions?> =
        audiobookshelfRepository.currentAccount
            .map { it?.permissions }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                audiobookshelfRepository.currentAccount.value?.permissions,
            )

    private val episodeDownloads: Flow<AbsEpisodeDownloads?> =
        loaded
            .map { it.library?.mediaType == ABS_MEDIA_TYPE_PODCAST }
            .distinctUntilChanged()
            .flatMapLatest { isPodcast ->
                if (isPodcast) {
                    adminRepository
                        .observeEpisodeDownloads(navKey.libraryId)
                        .map { it.getOrNull() }
                        .onStart { emit(null) }
                } else {
                    flowOf(null)
                }
            }

    val people: StateFlow<AbsPeopleCounts?> =
        loaded
            .map { it.library?.mediaType }
            .distinctUntilChanged()
            .flatMapLatest { mediaType ->
                if (mediaType == null || mediaType == ABS_MEDIA_TYPE_PODCAST) {
                    flowOf(null)
                } else {
                    flow { emit(adminRepository.getKnownNames(navKey.libraryId).getOrNull()) }
                        .map { names ->
                            names?.let { AbsPeopleCounts(it.authors.size, it.narrators.size) }
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val state: StateFlow<AbsLibraryDetailUiState> =
        combine(
                loaded,
                formOptions,
                adminRepository.tasks,
                adminRepository.removingLibraryIds,
                episodeDownloads,
                ::toUiState,
            )
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                toUiState(
                    loaded.value,
                    formOptions.value,
                    adminRepository.tasks.value,
                    adminRepository.removingLibraryIds.value,
                    null,
                ),
            )

    val editor =
        ConfigFormEditor(
            scope = viewModelScope,
            loadForm = ::loadForm,
            saveChanges = ::saveChanges,
        )

    init {
        if (loaded.value.library == null) load()
        viewModelScope.launch {
            adminRepository.libraries.collect { result ->
                result?.getOrNull()?.let(::onLibrariesChanged)
            }
        }
    }

    fun load() {
        loaded.update { it.copy(failed = false) }
        viewModelScope.launch {
            adminRepository
                .getLibraries()
                .onSuccess { libraries ->
                    val library = findLibrary(libraries)
                    if (library != null) showLibrary(library)
                    else loaded.update { it.copy(missing = true) }
                }
                .onFailure { loaded.update { it.copy(failed = it.library == null) } }
        }
    }

    fun scan() {
        viewModelScope.launch {
            adminRepository.scanLibrary(navKey.libraryId).onFailure(::reportFailure)
        }
    }

    fun exportPodcasts(target: Uri) {
        if (loaded.value.isExporting) return
        loaded.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val message =
                adminRepository
                    .exportPodcastList(navKey.libraryId, target)
                    .fold(
                        onSuccess = { AbsLibraryMessage(R.string.abs_podcast_list_exported) },
                        onFailure = { error ->
                            AbsLibraryMessage(
                                R.string.abs_podcast_list_export_failed,
                                serverText = error.absServerMessage(),
                            )
                        },
                    )
            loaded.update { it.copy(isExporting = false) }
            _exportMessages.tryEmit(message)
        }
    }

    fun stop(task: AbsTask) {
        val libraryId = task.cancellableLibraryId ?: return
        if (adminRepository.cancelScan(libraryId)) {
            loaded.update { it.copy(stoppingTaskId = task.id) }
        } else {
            _commandError.tryEmit(null)
        }
    }

    suspend fun browseFolders(path: String?): Result<List<ServerFolder>> =
        adminRepository.getServerFolders(path)

    suspend fun validateSchedule(expression: String): Result<Unit> =
        adminRepository.validateSchedule(expression)

    fun addFolder(path: String) {
        changeFolders { adminRepository.addLibraryFolder(navKey.libraryId, path) }
    }

    fun removeFolder(path: String) {
        val folder =
            loaded.value.library?.folders.orEmpty().firstOrNull { it.fullPath == path } ?: return
        changeFolders { adminRepository.removeLibraryFolder(navKey.libraryId, folder.id) }
    }

    private fun changeFolders(command: suspend () -> Result<Unit>) {
        if (loaded.value.isChangingFolders) return
        loaded.update { it.copy(isChangingFolders = true) }
        viewModelScope.launch {
            try {
                command().onFailure(::reportFailure)
                adminRepository.getLibraries().onSuccess { libraries ->
                    findLibrary(libraries)?.let(::showLibrary)
                }
            } finally {
                loaded.update { it.copy(isChangingFolders = false) }
            }
        }
    }

    private suspend fun loadForm(): Result<LoadedConfigForm> {
        val library = loaded.mapNotNull { it.library }.first()
        val options =
            formOptions.value
                ?: adminRepository.getLibraryFormOptions().getOrElse {
                    return Result.failure(it)
                }
        formOptions.value = options
        return Result.success(
            LoadedConfigForm(
                spec = absLibraryForm(library.mediaType, options),
                document = absLibraryDocument(loaded.value.library ?: library),
            ),
        )
    }

    private suspend fun saveChanges(changes: Map<String, JsonElement>): Result<Unit> {
        val library = checkNotNull(loaded.value.library)
        val document = checkNotNull(editor.state.value.document)
        return adminRepository
            .updateLibrary(library.id, absLibraryChanges(document, changes, library.mediaType))
            .onSuccess { updated -> loaded.update { it.copy(library = updated) } }
            .onFailure(::reportFailure)
            .map {}
    }

    private fun onLibrariesChanged(libraries: List<Library>) {
        val library = findLibrary(libraries)
        if (library != null) {
            showLibrary(library)
        } else {
            loaded.update { it.copy(missing = it.missing || it.library != null) }
        }
    }

    private fun showLibrary(library: Library) {
        val previous = loaded.value.library
        loaded.update { it.copy(library = library, failed = false, missing = false) }
        val form = editor.state.value
        if (previous != null && previous != library && !form.isDirty && !form.isSaving) {
            editor.load()
        }
    }

    private fun findLibrary(libraries: List<Library>?): Library? =
        libraries.orEmpty().firstOrNull { it.id == navKey.libraryId }

    private fun reportFailure(error: Throwable) {
        _commandError.tryEmit(error.absServerMessage())
    }

    private fun toUiState(
        loaded: LoadedLibrary,
        options: AbsLibraryFormOptions?,
        tasks: Result<List<AbsTask>>?,
        removingIds: Set<String>,
        episodeDownloads: AbsEpisodeDownloads?,
    ): AbsLibraryDetailUiState {
        val task =
            tasks?.getOrNull().orEmpty().firstOrNull {
                it.cancellableLibraryId == navKey.libraryId
            }
        return AbsLibraryDetailUiState(
            library = loaded.library,
            failed = loaded.failed,
            missing = loaded.missing,
            timeZone = options?.timeZone,
            task = task,
            isStopping = task != null && task.id == loaded.stoppingTaskId,
            isRemoving = navKey.libraryId in removingIds,
            isChangingFolders = loaded.isChangingFolders,
            isExporting = loaded.isExporting,
            episodeDownloads = episodeDownloads,
        )
    }
}
