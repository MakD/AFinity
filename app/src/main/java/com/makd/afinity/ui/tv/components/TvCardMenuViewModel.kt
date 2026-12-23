package com.makd.afinity.ui.tv.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.manager.OfflineModeManager
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.ui.item.delegates.ItemUserDataDelegate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TvCardMenuViewModel
@Inject
constructor(
    private val mediaRepository: MediaRepository,
    private val userDataRepository: UserDataRepository,
    private val itemUserDataDelegate: ItemUserDataDelegate,
    private val itemStore: ItemStore,
    offlineModeManager: OfflineModeManager,
) : ViewModel() {
    val isOffline: StateFlow<Boolean> = offlineModeManager.isOffline

    suspend fun playableItem(item: AfinityItem): AfinityItem? =
        if (item is AfinityShow) mediaRepository.getEpisodeToPlay(item.id) else item

    fun toggleWatched(item: AfinityItem) {
        itemStore.applyPatch(
            item.id,
            UserDataPatch(played = !item.played, playbackPositionTicks = 0),
        )
        viewModelScope.launch {
            val isSaved =
                if (item.played) userDataRepository.markUnwatched(item.id)
                else userDataRepository.markWatched(item.id)
            if (!isSaved) {
                itemStore.applyPatch(
                    item.id,
                    UserDataPatch(
                        played = item.played,
                        playbackPositionTicks = item.playbackPositionTicks,
                    ),
                )
            }
        }
    }

    fun toggleFavorite(item: AfinityItem) {
        itemUserDataDelegate.toggleFavorite(
            scope = viewModelScope,
            item = item,
            updateOptimisticUI = {
                itemStore.applyPatch(item.id, UserDataPatch(favorite = !item.favorite))
            },
            revertUI = { itemStore.applyPatch(item.id, UserDataPatch(favorite = item.favorite)) },
        )
    }

    fun toggleWatchlist(item: AfinityItem) {
        itemUserDataDelegate.toggleWatchlist(
            scope = viewModelScope,
            item = item,
            updateOptimisticUI = {
                itemStore.applyPatch(item.id, UserDataPatch(liked = !item.liked))
            },
            revertUI = { itemStore.applyPatch(item.id, UserDataPatch(liked = item.liked)) },
        )
    }
}
