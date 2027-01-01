package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsAccountType
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.AbsUserAccess
import com.makd.afinity.data.models.audiobookshelf.Library
import com.makd.afinity.data.models.audiobookshelf.UserPermissions
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import com.makd.afinity.navigation.AbsAdminUserPermissionsKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AbsUserPermissionsUiState(
    val saved: AbsUserAccess? = null,
    val access: AbsUserAccess? = null,
    val libraries: List<Library> = emptyList(),
    val tags: List<String> = emptyList(),
    val isSelf: Boolean = false,
    val isSaving: Boolean = false,
    val failed: Boolean = false,
) {
    val isDirty: Boolean
        get() = access != saved

    val needsLibrary: Boolean
        get() =
            access != null &&
                access.permissions.accessAllLibraries != true &&
                access.libraryIds.isEmpty()

    val needsTag: Boolean
        get() = access != null && access.permissions.accessAllTags != true && access.tags.isEmpty()

    val canSave: Boolean
        get() = isDirty && !needsLibrary && !needsTag
}

@HiltViewModel(assistedFactory = AbsUserPermissionsViewModel.Factory::class)
class AbsUserPermissionsViewModel
@AssistedInject
constructor(
    private val adminRepository: AbsAdminRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    @Assisted navKey: AbsAdminUserPermissionsKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AbsAdminUserPermissionsKey): AbsUserPermissionsViewModel
    }

    private val userId = navKey.userId

    private val _state = MutableStateFlow(AbsUserPermissionsUiState())
    val state: StateFlow<AbsUserPermissionsUiState> = _state.asStateFlow()

    private val _commandError = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val commandError: SharedFlow<String?> = _commandError.asSharedFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        viewModelScope.launch {
            val userRequest = async { adminRepository.getUser(userId) }
            val librariesRequest = async { adminRepository.getLibraries() }
            val tagsRequest = async { adminRepository.getTags() }
            val user = userRequest.await().getOrNull()
            val libraries = librariesRequest.await().getOrNull()
            val tags = tagsRequest.await().getOrNull()
            if (user == null || libraries == null || tags == null) {
                _state.update { it.copy(failed = true) }
                return@launch
            }
            val access = user.toAccess()
            _state.update {
                it.copy(
                    saved = access,
                    access = access,
                    libraries = libraries.sortedBy { library -> library.displayOrder },
                    tags = tags.sortedBy { tag -> tag.lowercase() },
                    isSelf = audiobookshelfRepository.currentAccount.value?.absUserId == userId,
                )
            }
        }
    }

    fun setType(type: AbsAccountType) {
        if (_state.value.isSelf) return
        edit { access ->
            if (access.type == type) {
                access
            } else {
                AbsUserAccess(
                    type = type,
                    permissions = type.defaultPermissions,
                    libraryIds = emptySet(),
                    tags = emptyList(),
                )
            }
        }
    }

    fun setPermissions(change: (UserPermissions) -> UserPermissions) {
        edit { it.copy(permissions = change(it.permissions)) }
    }

    fun setAllLibraries(enabled: Boolean) {
        val everyLibrary = _state.value.libraries.map { it.id }.toSet()
        edit {
            it.copy(
                permissions = it.permissions.copy(accessAllLibraries = enabled),
                libraryIds = if (enabled) emptySet() else everyLibrary,
            )
        }
    }

    fun setLibraryEnabled(libraryId: String, enabled: Boolean) {
        edit {
            it.copy(
                libraryIds = if (enabled) it.libraryIds + libraryId else it.libraryIds - libraryId,
            )
        }
    }

    fun setAllTags(enabled: Boolean) {
        edit {
            it.copy(
                permissions =
                    it.permissions.copy(accessAllTags = enabled, selectedTagsNotAccessible = false),
                tags = emptyList(),
            )
        }
    }

    fun addTag(tag: String) {
        edit { if (tag in it.tags) it else it.copy(tags = it.tags + tag) }
    }

    fun removeTag(tag: String) {
        edit { it.copy(tags = it.tags - tag) }
    }

    fun clearTags() {
        edit { it.copy(tags = emptyList()) }
    }

    fun save() {
        val current = _state.value
        val access = current.access ?: return
        if (!current.canSave || current.isSaving) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                adminRepository
                    .setUserAccess(userId, access)
                    .onSuccess { user ->
                        val saved = user.toAccess()
                        _state.update { it.copy(saved = saved, access = saved) }
                    }
                    .onFailure { _commandError.tryEmit(it.absServerMessage()) }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun edit(change: (AbsUserAccess) -> AbsUserAccess) {
        _state.update { state ->
            if (state.isSaving || state.access == null) state
            else state.copy(access = change(state.access))
        }
    }

    private fun AbsUser.toAccess(): AbsUserAccess {
        val allLibraries = permissions.accessAllLibraries == true
        val allTags = permissions.accessAllTags == true
        return AbsUserAccess(
            type = accountType,
            permissions =
                UserPermissions(
                    download = permissions.download == true,
                    update = permissions.update == true,
                    delete = permissions.delete == true,
                    upload = permissions.upload == true,
                    createEreader = permissions.createEreader == true,
                    accessAllLibraries = allLibraries,
                    accessAllTags = allTags,
                    accessExplicitContent = permissions.accessExplicitContent == true,
                    selectedTagsNotAccessible =
                        !allTags && permissions.selectedTagsNotAccessible == true,
                ),
            libraryIds = if (allLibraries) emptySet() else librariesAccessible.toSet(),
            tags = if (allTags) emptyList() else itemTagsSelected,
        )
    }
}
