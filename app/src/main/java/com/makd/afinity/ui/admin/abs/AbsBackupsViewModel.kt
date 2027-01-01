package com.makd.afinity.ui.admin.abs

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ServerFolder
import com.makd.afinity.data.models.audiobookshelf.AbsBackup
import com.makd.afinity.data.models.audiobookshelf.AbsBackupFileException
import com.makd.afinity.data.models.audiobookshelf.AbsBackupJob
import com.makd.afinity.data.models.audiobookshelf.AbsBackupSetup
import com.makd.afinity.data.models.audiobookshelf.AbsItemFilesInUseException
import com.makd.afinity.data.models.audiobookshelf.AbsTask
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsBackupsUiState(
    val setup: AbsBackupSetup? = null,
    val failed: Boolean = false,
    val job: AbsBackupJob? = null,
    val itemFilesTask: AbsTask? = null,
    val isSaving: Boolean = false,
) {
    val canChange: Boolean
        get() = job == null && !isSaving
}

data class AbsBackupMessage(@param:StringRes val textRes: Int, val serverText: String? = null)

private data class BackupLoad(
    val setup: AbsBackupSetup? = null,
    val failed: Boolean = false,
    val isSaving: Boolean = false,
)

@HiltViewModel
class AbsBackupsViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private val loadState = MutableStateFlow(BackupLoad())

    private val _messages = MutableSharedFlow<AbsBackupMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsBackupMessage> = _messages.asSharedFlow()

    val state: StateFlow<AbsBackupsUiState> =
        combine(
                loadState,
                adminRepository.backupJob,
                adminRepository.itemFilesTask,
            ) { loaded, job, itemFilesTask ->
                AbsBackupsUiState(
                    setup = loaded.setup,
                    failed = loaded.failed,
                    job = job,
                    itemFilesTask = itemFilesTask,
                    isSaving = loaded.isSaving,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsBackupsUiState(job = adminRepository.backupJob.value),
            )

    init {
        load()
        viewModelScope.launch { adminRepository.serverResyncs.collect { fetch() } }
        viewModelScope.launch {
            adminRepository.backupJob.drop(1).filter { it == null }.collect { fetch() }
        }
    }

    fun load() {
        loadState.update { it.copy(failed = false) }
        viewModelScope.launch { fetch() }
    }

    fun create() {
        viewModelScope.launch {
            adminRepository
                .createBackup()
                .report(
                    done = R.string.abs_backup_created,
                    failed = R.string.abs_backup_create_failed,
                    unconfirmed = R.string.server_backup_no_answer,
                )
        }
    }

    fun upload(source: Uri) {
        viewModelScope.launch {
            adminRepository
                .uploadBackup(source)
                .report(
                    done = R.string.abs_backup_uploaded,
                    failed = R.string.abs_backup_upload_failed,
                    unconfirmed = R.string.server_backup_no_answer,
                )
        }
    }

    fun download(backupId: String, target: Uri) {
        viewModelScope.launch {
            val setup = loadState.mapNotNull { it.setup }.first()
            val backup = setup.backups.firstOrNull { it.id == backupId } ?: AbsBackup(id = backupId)
            adminRepository
                .downloadBackup(backup, target)
                .report(
                    done = R.string.abs_backup_downloaded,
                    failed = R.string.abs_backup_download_failed,
                )
        }
    }

    fun restore(backupId: String) {
        viewModelScope.launch {
            adminRepository
                .restoreBackup(backupId)
                .report(
                    done = R.string.abs_backup_restored,
                    failed = R.string.abs_backup_restore_failed,
                    unconfirmed = R.string.abs_backup_restore_no_answer,
                )
        }
    }

    fun delete(backupId: String) {
        save {
            adminRepository
                .deleteBackup(backupId)
                .report(
                    done = R.string.abs_backup_deleted,
                    failed = R.string.abs_backup_delete_failed,
                )
        }
    }

    fun setSchedule(expression: String) {
        updateSettings(
            buildJsonObject {
                if (expression.isBlank()) put("backupSchedule", false)
                else put("backupSchedule", expression)
            },
        )
    }

    fun setBackupsToKeep(count: Int) {
        updateSettings(buildJsonObject { put("backupsToKeep", count) })
    }

    fun setMaxSize(gigabytes: Int) {
        updateSettings(buildJsonObject { put("maxBackupSize", gigabytes) })
    }

    fun setFolder(path: String) {
        save {
            adminRepository.setBackupFolder(path).onFailure {
                _messages.tryEmit(
                    AbsBackupMessage(R.string.session_command_failed, it.absServerMessage()),
                )
            }
        }
    }

    suspend fun validateSchedule(expression: String): Result<Unit> =
        adminRepository.validateSchedule(expression)

    suspend fun browseFolders(path: String?): Result<List<ServerFolder>> =
        adminRepository.getServerFolders(path)

    private fun updateSettings(changes: JsonObject) {
        save {
            adminRepository.updateBackupSettings(changes).onFailure {
                _messages.tryEmit(
                    AbsBackupMessage(R.string.session_command_failed, it.absServerMessage()),
                )
            }
        }
    }

    private fun save(change: suspend () -> Unit) {
        if (loadState.value.isSaving) return
        loadState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            change()
            fetch()
            loadState.update { it.copy(isSaving = false) }
        }
    }

    private suspend fun fetch() {
        adminRepository
            .getBackupSetup()
            .onSuccess { setup -> loadState.update { it.copy(setup = setup, failed = false) } }
            .onFailure { loadState.update { it.copy(failed = it.setup == null) } }
    }

    private fun Result<Unit>.report(
        @StringRes done: Int,
        @StringRes failed: Int,
        @StringRes unconfirmed: Int = failed,
    ) {
        val message =
            fold(
                onSuccess = { AbsBackupMessage(done) },
                onFailure = { error ->
                    when (error) {
                        is AbsUnconfirmedException -> AbsBackupMessage(unconfirmed)
                        is AbsItemFilesInUseException ->
                            AbsBackupMessage(R.string.abs_item_files_in_use)
                        is AbsBackupFileException ->
                            AbsBackupMessage(R.string.abs_backup_not_a_backup)
                        else -> AbsBackupMessage(failed, error.absServerMessage())
                    }
                },
            )
        _messages.tryEmit(message)
    }
}
