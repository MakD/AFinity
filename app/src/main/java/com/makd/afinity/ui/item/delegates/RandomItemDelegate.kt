package com.makd.afinity.ui.item.delegates

import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.extensions.toAfinityItem
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.repository.media.MediaRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

class RandomItemDelegate @Inject constructor(private val mediaRepository: MediaRepository) {

    private val _isFetching = MutableStateFlow(false)
    val isFetching: StateFlow<Boolean> = _isFetching.asStateFlow()

    suspend fun getUnwatchedItem(
        itemTypes: List<String> = PLAYABLE_TYPES,
        libraryId: UUID? = null,
    ): AfinityItem? {
        if (!_isFetching.compareAndSet(expect = false, update = true)) return null

        return try {
            mediaRepository
                .getItems(
                    parentId = libraryId,
                    includeItemTypes = itemTypes,
                    sortBy = SortBy.RANDOM,
                    limit = 1,
                    recursive = true,
                    criteria = ItemFilterCriteria(isPlayed = false),
                )
                .items
                .firstOrNull()
                ?.toAfinityItem(mediaRepository.getBaseUrl())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to fetch random unwatched item")
            null
        } finally {
            _isFetching.value = false
        }
    }

    companion object {
        const val MOVIE_TYPE = "Movie"
        const val SERIES_TYPE = "Series"
        val PLAYABLE_TYPES = listOf(MOVIE_TYPE, SERIES_TYPE)
    }
}
