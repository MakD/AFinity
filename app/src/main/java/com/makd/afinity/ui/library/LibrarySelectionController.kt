package com.makd.afinity.ui.library

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.manager.DeviceFeatures
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.manager.Session
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.admin.AdminRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.ui.item.DeleteOutcome
import com.makd.afinity.ui.item.components.resolutionLabel
import com.makd.afinity.ui.item.toDeleteOutcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber

enum class LibrarySelectionPanel {
    PLAYLIST,
    COLLECTION,
    GROUP,
    REFRESH,
    DELETE,
}

data class LibrarySelectionMessage(@param:StringRes val textRes: Int, val itemCount: Int? = null)

private data class SelectionWork(
    val selected: Map<UUID, AfinityItem>? = null,
    val canDelete: Boolean? = null,
    val panel: LibrarySelectionPanel? = null,
    val resolutions: Map<UUID, String> = emptyMap(),
    val isBusy: Boolean = false,
    val errorRes: Int? = null,
    val message: LibrarySelectionMessage? = null,
)

data class LibrarySelectionState(
    val selected: Map<UUID, AfinityItem>? = null,
    val panel: LibrarySelectionPanel? = null,
    val resolutions: Map<UUID, String> = emptyMap(),
    val isBusy: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    val message: LibrarySelectionMessage? = null,
    val canSelect: Boolean = false,
    val isAdmin: Boolean = false,
    val canManageCollections: Boolean = false,
    val showsDelete: Boolean = false,
    val canDelete: Boolean = false,
)

class LibrarySelectionController
@AssistedInject
constructor(
    private val adminRepository: AdminRepository,
    private val mediaRepository: MediaRepository,
    private val userDataRepository: UserDataRepository,
    private val sessionManager: SessionManager,
    private val offlineModeManager: OfflineModeManager,
    deviceFeatures: DeviceFeatures,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    @param:Assisted private val scope: CoroutineScope,
) {

    @AssistedFactory
    interface Factory {
        fun create(scope: CoroutineScope): LibrarySelectionController
    }

    private val isTelevision = deviceFeatures.tvPlayback

    private val work = MutableStateFlow(SelectionWork())

    val state: StateFlow<LibrarySelectionState> =
        combine(work, sessionManager.currentSession, offlineModeManager.isOffline, ::toState)
            .stateIn(
                scope,
                SharingStarted.WhileSubscribed(5000),
                toState(
                    work.value,
                    sessionManager.currentSession.value,
                    offlineModeManager.isOffline.value,
                ),
            )

    private fun toState(
        current: SelectionWork,
        session: Session?,
        isOffline: Boolean,
    ): LibrarySelectionState {
        val canSelect = !isTelevision && !isOffline && session != null
        return LibrarySelectionState(
            selected = current.selected.takeIf { canSelect },
            panel = current.panel,
            resolutions = current.resolutions,
            isBusy = current.isBusy,
            errorRes = current.errorRes,
            message = current.message,
            canSelect = canSelect,
            isAdmin = session?.isAdmin == true,
            canManageCollections =
                session?.isAdmin == true || session?.canManageCollections == true,
            showsDelete = session.mayDelete() && current.canDelete != false,
            canDelete = session.mayDelete() && current.canDelete == true,
        )
    }

    private fun Session?.mayDelete(): Boolean =
        this?.isAdmin == true || this?.canDeleteMedia == true

    fun start(item: AfinityItem) {
        work.update { it.copy(selected = mapOf(item.id to item)) }
        if (!sessionManager.currentSession.value.mayDelete()) return
        scope.launch {
            val canDelete = adminRepository.canDeleteItem(item.id.toString())
            work.update { it.copy(canDelete = canDelete) }
        }
    }

    fun toggle(item: AfinityItem) = work.update { current ->
        val selected = current.selected ?: return@update current
        current.copy(
            selected =
                if (item.id in selected) selected - item.id else selected + (item.id to item),
        )
    }

    fun selectAll(items: List<AfinityItem>) = work.update { current ->
        current.copy(selected = current.selected.orEmpty() + items.associateBy { it.id })
    }

    fun end() = work.update { it.copy(selected = null, panel = null, errorRes = null) }

    fun forget(itemIds: Set<UUID>) = work.update { current ->
        val selected = current.selected
        if (selected == null || current.isBusy || selected.keys.none { it in itemIds }) {
            return@update current
        }
        val remaining = selected - itemIds
        if (remaining.isEmpty()) {
            current.copy(selected = null, panel = null, errorRes = null)
        } else {
            current.copy(selected = remaining)
        }
    }

    fun open(panel: LibrarySelectionPanel) {
        val selected = work.value.selected.orEmpty()
        if (selected.isEmpty()) return
        work.update { it.copy(panel = panel, errorRes = null) }
        if (panel == LibrarySelectionPanel.GROUP) loadResolutions(selected.keys.toList())
    }

    fun dismiss() = work.update {
        if (it.isBusy) it else it.copy(panel = null, errorRes = null)
    }

    fun consumeMessage() = work.update { it.copy(message = null) }

    private fun loadResolutions(itemIds: List<UUID>) {
        scope.launch {
            val resolutions = buildMap {
                mediaRepository.getItemsByIds(itemIds, FieldSets.MEDIA_INFO).forEach { item ->
                    val height =
                        item.sources
                            .firstOrNull()
                            ?.mediaStreams
                            ?.firstOrNull { it.type == MediaStreamType.VIDEO }
                            ?.height
                    if (height != null && height > 0) put(item.id, resolutionLabel(height))
                }
            }
            work.update { it.copy(resolutions = resolutions) }
        }
    }

    fun setWatched(isWatched: Boolean) {
        val itemIds = work.value.selected?.keys.orEmpty().toList()
        end()
        applicationScope.launch {
            val failed = itemIds.count { itemId ->
                val isDone =
                    if (isWatched) userDataRepository.markWatched(itemId)
                    else userDataRepository.markUnwatched(itemId)
                !isDone
            }
            if (failed > 0) {
                Timber.w("Changing the watched state failed for $failed of ${itemIds.size} items")
                work.update {
                    it.copy(message = LibrarySelectionMessage(R.string.library_mark_failed))
                }
            }
        }
    }

    fun group() {
        val itemIds = work.value.selected?.keys.orEmpty().map { it.toString() }
        if (work.value.isBusy || itemIds.size < 2) return
        work.update { it.copy(isBusy = true, errorRes = null) }
        scope.launch {
            adminRepository
                .mergeVersions(itemIds)
                .onSuccess { finish(LibrarySelectionMessage(R.string.versions_group_done)) }
                .onFailure {
                    work.update {
                        it.copy(isBusy = false, errorRes = R.string.versions_group_failed)
                    }
                }
        }
    }

    fun delete() {
        val items = work.value.selected?.values.orEmpty().toList()
        if (work.value.isBusy || items.isEmpty()) return
        work.update { it.copy(isBusy = true, errorRes = null) }
        scope.launch {
            var remaining = items.associateBy { it.id }
            var isStillRunning = false
            var errorRes: Int? = null
            for (item in items) {
                val outcome = delete(item)
                when (outcome) {
                    DeleteOutcome.DELETED -> remaining = remaining - item.id
                    DeleteOutcome.STILL_RUNNING -> {
                        remaining = remaining - item.id
                        isStillRunning = true
                    }
                    DeleteOutcome.NOT_ALLOWED -> errorRes = R.string.abs_batch_delete_not_allowed
                    DeleteOutcome.FAILED -> errorRes = R.string.abs_batch_delete_failed
                }
                if (outcome == DeleteOutcome.FAILED) break
                if (remaining.isNotEmpty()) work.update { it.copy(selected = remaining) }
            }
            if (remaining.isNotEmpty()) {
                work.update {
                    it.copy(isBusy = false, selected = remaining, errorRes = errorRes)
                }
            } else {
                finish(
                    if (isStillRunning) {
                        LibrarySelectionMessage(R.string.abs_batch_delete_running)
                    } else {
                        LibrarySelectionMessage(R.string.abs_batch_deleted_fmt, items.size)
                    },
                )
            }
        }
    }

    private suspend fun delete(item: AfinityItem): DeleteOutcome {
        val isMovie =
            when (item) {
                is AfinityMovie -> true
                is AfinityShow -> false
                else -> null
            }
        val tmdbId = if (isMovie != null) item.providerIds?.get("Tmdb")?.toIntOrNull() else null
        return adminRepository.deleteItem(item.id.toString(), tmdbId, isMovie).toDeleteOutcome()
    }

    private fun finish(message: LibrarySelectionMessage) = work.update {
        it.copy(
            selected = null,
            panel = null,
            isBusy = false,
            errorRes = null,
            message = message,
        )
    }
}
