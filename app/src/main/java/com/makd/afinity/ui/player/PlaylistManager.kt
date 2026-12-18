package com.makd.afinity.ui.player

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.common.SortBy
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.PlaylistEntry
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.media.MediaRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber

data class PlaylistState(
    val queue: List<AfinityItem> = emptyList(),
    val currentIndex: Int = -1,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val currentItem: AfinityItem? = null,
    val contentStartIndex: Int = 0,
    val collectionName: String? = null,
)

@Singleton
class PlaylistManager
@Inject
constructor(
    private val mediaRepository: MediaRepository,
    private val databaseRepository: DatabaseRepository,
    private val sessionManager: SessionManager,
) {
    private val _playlistState = MutableStateFlow(PlaylistState())
    val playlistState: StateFlow<PlaylistState> = _playlistState.asStateFlow()

    private var currentQueue: MutableList<AfinityItem> = mutableListOf()
    private var currentIndex: Int = -1
    private var currentSeriesId: UUID? = null
    private var isJellyfinPlaylistQueue: Boolean = false
    private var isCollectionQueue: Boolean = false
    private var contentStartIndex: Int = 0
    private var isJumpOnlyQueue: Boolean = false
    private var collectionName: String? = null
    private var queueGeneration = 0

    suspend fun initializePlaylist(
        startingItem: AfinityItem,
        seasonId: UUID? = null,
        startPositionMs: Long = 0L,
        playlistId: UUID? = null,
        collectionId: UUID? = null,
        includeIntros: Boolean = true,
    ): Boolean {
        if (playlistId != null) {
            return initializeJellyfinPlaylistQueue(startingItem, playlistId)
        }
        if (collectionId != null) {
            return initializeCollectionQueue(startingItem, collectionId)
        }
        if (
            startingItem is AfinityEpisode &&
                currentSeriesId == startingItem.seriesId &&
                currentQueue.isNotEmpty()
        ) {
            val existingIndex = currentQueue.indexOfFirst { it.id == startingItem.id }
            if (existingIndex != -1) {
                currentIndex = existingIndex
                updatePlaylistState()
                return true
            }
        }

        return try {
            val intros =
                try {
                    if (!includeIntros) {
                        emptyList()
                    } else if (startPositionMs == 0L) {
                        mediaRepository.getIntros(startingItem.id)
                    } else {
                        Timber.d("Resuming media at ${startPositionMs}ms, skipping intros")
                        emptyList()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to fetch intros")
                    emptyList()
                }

            val result =
                when (startingItem) {
                    is AfinityEpisode -> {
                        currentSeriesId = startingItem.seriesId
                        isJellyfinPlaylistQueue = false
                        initializeEpisodeQueue(startingItem, seasonId, intros)
                    }

                    else -> {
                        currentSeriesId = null
                        isJellyfinPlaylistQueue = false
                        initializeSingleItemQueue(startingItem, intros)
                    }
                }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize playlist")
            false
        }
    }

    private suspend fun initializeJellyfinPlaylistQueue(
        startingItem: AfinityItem,
        playlistId: UUID,
    ): Boolean {
        return try {
            currentSeriesId = null
            isJellyfinPlaylistQueue = true
            val videoItems =
                withLocalSources(
                    mediaRepository
                        .getPlaylistEntries(playlistId, fields = emptyList())
                        .entries
                        .filterIsInstance<PlaylistEntry.Video>()
                        .map { it.item },
                )

            if (videoItems.isEmpty()) {
                return initializeSingleItemQueue(startingItem, emptyList())
            }

            val queue = videoItems.toMutableList()
            val foundIndex = queue.indexOfFirst { it.id == startingItem.id }
            if (foundIndex != -1) queue[foundIndex] = startingItem
            setQueue(queue, foundIndex.coerceAtLeast(0))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize playlist queue for $playlistId")
            initializeSingleItemQueue(startingItem, emptyList())
        }
    }

    private class PreparedCollection(
        val collectionId: UUID,
        val items: List<AfinityItem>,
        val loadedAtMs: Long,
    )

    @Volatile private var preparedCollection: PreparedCollection? = null

    suspend fun prepareCollectionQueue(collectionId: UUID): Result<List<AfinityItem>> =
        mediaRepository.getBoxSetPlaybackItemsResult(collectionId).map { loaded ->
            withLocalSources(loaded).also {
                preparedCollection =
                    PreparedCollection(collectionId, it, System.currentTimeMillis())
            }
        }

    private fun takePreparedCollection(collectionId: UUID): List<AfinityItem>? {
        val prepared = preparedCollection ?: return null
        preparedCollection = null
        val fresh =
            System.currentTimeMillis() - prepared.loadedAtMs < PREPARED_COLLECTION_MAX_AGE_MS
        return prepared.items.takeIf { prepared.collectionId == collectionId && fresh }
    }

    private suspend fun initializeCollectionQueue(
        startingItem: AfinityItem,
        collectionId: UUID,
    ): Boolean {
        return try {
            currentSeriesId = null
            val items =
                takePreparedCollection(collectionId)
                    ?: withLocalSources(
                        mediaRepository.getBoxSetPlaybackItemsResult(collectionId).getOrThrow(),
                    )
            if (items.isEmpty()) {
                return initializeSingleItemQueue(startingItem, emptyList())
            }
            val queue = items.toMutableList()
            var startIndex = queue.indexOfFirst { it.id == startingItem.id }
            if (startIndex == -1) {
                queue.add(0, startingItem)
                startIndex = 0
            } else {
                queue[startIndex] = startingItem
            }
            setQueue(queue, startIndex)
            isCollectionQueue = true
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize collection queue for $collectionId")
            initializeSingleItemQueue(startingItem, emptyList())
        }
    }

    private suspend fun initializeEpisodeQueue(
        startingEpisode: AfinityEpisode,
        seasonId: UUID? = null,
        intros: List<AfinityItem> = emptyList(),
    ): Boolean {
        val built = buildEpisodeQueue(startingEpisode, seasonId, intros)
        setQueue(built.items, built.startIndex, contentStart = built.contentStart)
        return true
    }

    private class EpisodeQueue(
        val items: List<AfinityItem>,
        val startIndex: Int,
        val contentStart: Int,
        val introsInserted: Boolean,
    )

    private suspend fun buildEpisodeQueue(
        startingEpisode: AfinityEpisode,
        seasonId: UUID?,
        intros: List<AfinityItem>,
    ): EpisodeQueue {
        fun fallback() =
            EpisodeQueue(
                items = intros + startingEpisode,
                startIndex = 0,
                contentStart = intros.size,
                introsInserted = true,
            )
        return try {
            if (seasonId != null) {
                Timber.d("Loading episodes for season $seasonId only")
                val episodes =
                    withLocalSources(
                        mediaRepository
                            .getEpisodes(
                                seasonId,
                                startingEpisode.seriesId,
                                fields = FieldSets.EPISODE_LIST,
                                imageTypes = QUEUE_EPISODE_IMAGE_TYPES,
                            )
                            .filter { !it.missing },
                    )

                if (episodes.isEmpty()) return fallback()

                val orderedEpisodes = episodes.toMutableList()
                var startIndex = orderedEpisodes.indexOfFirst { it.id == startingEpisode.id }

                if (startIndex == -1) {
                    orderedEpisodes.add(0, startingEpisode)
                    startIndex = 0
                } else {
                    orderedEpisodes[startIndex] = startingEpisode
                }

                val finalQueue = orderedEpisodes.map { it as AfinityItem }.toMutableList()
                if (intros.isNotEmpty()) {
                    finalQueue.addAll(startIndex, intros)
                }

                return EpisodeQueue(finalQueue, startIndex, startIndex + intros.size, true)
            }

            Timber.d("Loading episodes for entire series")
            val allEpisodes =
                withLocalSources(
                        mediaRepository
                            .getSeriesEpisodes(
                                startingEpisode.seriesId,
                                fields = FieldSets.EPISODE_LIST,
                                imageTypes = QUEUE_EPISODE_IMAGE_TYPES,
                            )
                            .filter { !it.missing },
                    )
                    .toMutableList()

            if (allEpisodes.isEmpty()) return fallback()

            var startIndex = allEpisodes.indexOfFirst { it.id == startingEpisode.id }

            if (startIndex == -1) {
                allEpisodes.add(0, startingEpisode)
                startIndex = 0
            } else {
                allEpisodes[startIndex] = startingEpisode
            }

            val finalQueue = allEpisodes.map { it as AfinityItem }.toMutableList()
            var actualContentStart = startIndex
            var introsInserted = intros.isEmpty()
            if (intros.isNotEmpty()) {
                if (!finalQueue.any { intro -> intros.any { it.id == intro.id } }) {
                    finalQueue.addAll(startIndex, intros)
                    actualContentStart = startIndex + intros.size
                    introsInserted = true
                }
            }

            EpisodeQueue(finalQueue, startIndex, actualContentStart, introsInserted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize episode queue")
            fallback()
        }
    }

    suspend fun initializeProvisionalPlaylist(
        startingItem: AfinityItem,
        startPositionMs: Long,
    ): Boolean {
        if (
            startingItem is AfinityEpisode &&
                currentSeriesId == startingItem.seriesId &&
                currentQueue.isNotEmpty()
        ) {
            val existingIndex = currentQueue.indexOfFirst { it.id == startingItem.id }
            if (existingIndex != -1) {
                currentIndex = existingIndex
                updatePlaylistState()
                return false
            }
        }

        val intros =
            try {
                if (startPositionMs == 0L) {
                    mediaRepository.getIntros(startingItem.id)
                } else {
                    Timber.d("Resuming media at ${startPositionMs}ms, skipping intros")
                    emptyList()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to fetch intros")
                emptyList()
            }

        isJellyfinPlaylistQueue = false
        currentSeriesId = (startingItem as? AfinityEpisode)?.seriesId
        initializeSingleItemQueue(startingItem, intros)
        return startingItem is AfinityEpisode
    }

    suspend fun completeEpisodeQueue(startingEpisode: AfinityEpisode, seasonId: UUID?) {
        val generation = queueGeneration
        val provisional = currentQueue.toList()
        val introCount = contentStartIndex
        if (provisional.lastOrNull()?.id != startingEpisode.id) return
        val intros = provisional.take(introCount)

        val built = buildEpisodeQueue(startingEpisode, seasonId, intros)
        if (generation != queueGeneration) {
            Timber.d("Queue changed while the episode queue was loading, keeping it")
            return
        }
        if (built.items.size <= provisional.size) return

        val playingIndex = currentIndex
        val items = built.items.toMutableList()
        val newIndex =
            if (built.introsInserted) {
                provisional.forEachIndexed { i, item -> items[built.startIndex + i] = item }
                built.startIndex + playingIndex
            } else {
                if (playingIndex < introCount) return
                items[built.startIndex] = provisional[introCount]
                built.startIndex
            }
        setQueue(items, newIndex, contentStart = built.contentStart)
    }

    suspend fun enrichWithCollectionQueue(item: AfinityItem): Boolean {
        val skipReason =
            when {
                item !is AfinityMovie -> "not a movie (${item.javaClass.simpleName})"
                isJellyfinPlaylistQueue -> "jellyfin playlist queue"
                isCollectionQueue -> "collection queue"
                currentSeriesId != null -> "series queue"
                currentQueue.size - contentStartIndex > 1 -> "content queue already has siblings"
                getCurrentItem()?.id != item.id ->
                    "current item is ${getCurrentItem()?.name} not ${item.name}"
                else -> null
            }
        if (skipReason != null) {
            Timber.d("Collection queue skipped for ${item.name}: $skipReason")
            return false
        }

        return try {
            val boxSets = mediaRepository.getBoxSetsContaining(item.id, FieldSets.MEDIA_ITEM_CARDS)
            val boxSet =
                boxSets
                    .filter { (it.itemCount ?: 0) > 1 }
                    .minByOrNull { it.itemCount ?: Int.MAX_VALUE }
            if (boxSet == null) {
                Timber.d(
                    "Collection queue: no usable boxset for ${item.name} " +
                        "(${boxSets.size} found: ${boxSets.joinToString { "${it.name}=${it.itemCount}" }})",
                )
                return false
            }

            val siblings =
                withLocalSources(
                    mediaRepository.getMovies(
                        parentId = boxSet.id,
                        sortBy = SortBy.RELEASE_DATE,
                        fields = listOf(ItemFields.OVERVIEW),
                    ),
                )

            val startIndex = siblings.indexOfFirst { it.id == item.id }
            if (siblings.size <= 1 || startIndex == -1) {
                Timber.d(
                    "Collection queue: \"${boxSet.name}\" returned ${siblings.size} movies, " +
                        "index of ${item.name} = $startIndex",
                )
                return false
            }
            if (getCurrentItem()?.id != item.id) return false

            val queue = siblings.toMutableList<AfinityItem>().apply { set(startIndex, item) }
            setQueue(queue, startIndex)
            isJumpOnlyQueue = true
            collectionName = boxSet.name
            updatePlaylistState()
            Timber.d(
                "Collection queue: ${siblings.size} items from \"${boxSet.name}\", " +
                    "current at $startIndex (jump only)",
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to build collection queue for ${item.name}")
            false
        }
    }

    private suspend fun <T : AfinityItem> withLocalSources(items: List<T>): List<T> {
        if (items.isEmpty()) return items
        val session = sessionManager.currentSession.value ?: return items
        return try {
            val downloadedIds =
                databaseRepository
                    .getDownloadsByStatusFlowScoped(
                        listOf(DownloadStatus.COMPLETED),
                        session.serverId,
                        session.userId,
                    )
                    .first()
                    .mapTo(HashSet()) { it.itemId }
            if (downloadedIds.isEmpty()) return items

            items.map { item ->
                if (
                    item.id !in downloadedIds ||
                        item.sources.any { it.type == AfinitySourceType.LOCAL }
                ) {
                    return@map item
                }
                val localSources =
                    databaseRepository.getSourcesForItem(item.id).filter {
                        it.type == AfinitySourceType.LOCAL && !it.path.endsWith(".download")
                    }
                if (localSources.isEmpty()) return@map item
                @Suppress("UNCHECKED_CAST")
                when (item) {
                    is AfinityEpisode -> item.copy(sources = localSources + item.sources) as T
                    is AfinityMovie -> item.copy(sources = localSources + item.sources) as T
                    else -> item
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to attach local sources to queue items")
            items
        }
    }

    private fun initializeSingleItemQueue(item: AfinityItem, intros: List<AfinityItem>): Boolean {
        Timber.d("Initializing single item queue for: ${item.name} with ${intros.size} intros")

        val queue = mutableListOf<AfinityItem>()
        queue.addAll(intros)
        queue.add(item)

        setQueue(queue, 0, contentStart = intros.size)
        return true
    }

    fun setQueue(queue: List<AfinityItem>, startIndex: Int = 0, contentStart: Int = 0) {
        queueGeneration++
        currentQueue.clear()
        currentQueue.addAll(queue)
        currentIndex = startIndex.coerceIn(0, queue.size - 1)
        contentStartIndex = contentStart.coerceIn(0, queue.size)
        isJumpOnlyQueue = false
        isCollectionQueue = false
        collectionName = null

        updatePlaylistState()

        Timber.d(
            "Queue set with ${queue.size} items, starting at index $currentIndex, content starts at $contentStartIndex",
        )
    }

    fun next(): AfinityItem? {
        if (!hasNext()) {
            Timber.d("No next item available (current: $currentIndex, size: ${currentQueue.size})")
            return null
        }

        currentIndex++
        updatePlaylistState()

        val nextItem = currentQueue.getOrNull(currentIndex)
        Timber.d("Moved to next item: ${nextItem?.name} (index: $currentIndex)")
        return nextItem
    }

    fun previous(): AfinityItem? {
        if (!hasPrevious()) {
            Timber.d("No previous item available (current: $currentIndex)")
            return null
        }

        currentIndex--
        updatePlaylistState()

        val previousItem = currentQueue.getOrNull(currentIndex)
        Timber.d("Moved to previous item: ${previousItem?.name} (index: $currentIndex)")
        return previousItem
    }

    fun hasNext(): Boolean {
        return currentIndex >= 0 && currentIndex < currentQueue.size - 1
    }

    fun canAutoAdvance(): Boolean {
        if (!hasNext()) return false
        return !(isJumpOnlyQueue && currentIndex >= contentStartIndex)
    }

    fun hasPrevious(): Boolean {
        return currentIndex > 0 && currentQueue.isNotEmpty()
    }

    fun getCurrentItem(): AfinityItem? {
        return currentQueue.getOrNull(currentIndex)
    }

    fun getNextItem(): AfinityItem? {
        return if (hasNext()) currentQueue.getOrNull(currentIndex + 1) else null
    }

    fun getPreviousItem(): AfinityItem? {
        return if (hasPrevious()) currentQueue.getOrNull(currentIndex - 1) else null
    }

    fun jumpToItem(itemId: UUID): AfinityItem? {
        val targetIndex = currentQueue.indexOfFirst { it.id == itemId }
        if (targetIndex == -1) {
            Timber.w("Item with ID $itemId not found in queue")
            return null
        }

        currentIndex = targetIndex
        updatePlaylistState()

        val targetItem = currentQueue.getOrNull(currentIndex)
        Timber.d("Jumped to item: ${targetItem?.name} (index: $currentIndex)")
        return targetItem
    }

    fun insertAfterCurrent(items: List<AfinityItem>) {
        if (items.isEmpty()) return
        val insertIndex = currentIndex + 1
        queueGeneration++
        currentQueue.addAll(insertIndex, items)
        updatePlaylistState()
        Timber.d("Inserted ${items.size} additional parts at index $insertIndex")
    }

    fun replaceItem(item: AfinityItem) {
        val index = currentQueue.indexOfFirst { it.id == item.id }
        if (index == -1) return
        currentQueue[index] = item
    }

    fun markCurrentItemAsPlayed() {
        val item = currentQueue.getOrNull(currentIndex) ?: return
        currentQueue[currentIndex] =
            when (item) {
                is AfinityEpisode -> item.copy(played = true, playbackPositionTicks = 0)
                is AfinityMovie -> item.copy(played = true, playbackPositionTicks = 0)
                else -> return
            }
    }

    fun clearQueue() {
        queueGeneration++
        currentQueue.clear()
        currentIndex = -1
        currentSeriesId = null
        isJellyfinPlaylistQueue = false
        isCollectionQueue = false
        contentStartIndex = 0
        isJumpOnlyQueue = false
        collectionName = null
        updatePlaylistState()
        Timber.d("Queue cleared")
    }

    fun isEmpty(): Boolean {
        return currentQueue.isEmpty()
    }

    fun shuffleQueue() {
        queueGeneration++
        if (currentQueue.size <= 1) {
            Timber.d("Queue has ${currentQueue.size} items, no shuffle needed")
            return
        }

        if (isJellyfinPlaylistQueue || isCollectionQueue) {
            currentQueue.shuffle()
            currentIndex = 0
            contentStartIndex = 0
            updatePlaylistState()
            Timber.d("Playlist queue pure shuffled (${currentQueue.size} items)")
            return
        }

        val resumableIndex = currentQueue.indexOfFirst { item ->
            item.playbackPositionTicks > 0 && item.playbackPositionTicks < item.runtimeTicks
        }

        val unwatchedIndex =
            if (resumableIndex == -1) {
                currentQueue.indexOfFirst { item ->
                    !item.played && item.playbackPositionTicks == 0L
                }
            } else {
                -1
            }

        val priorityIndex = if (resumableIndex != -1) resumableIndex else unwatchedIndex

        if (priorityIndex != -1) {
            val priorityEpisode = currentQueue[priorityIndex]
            val remainingEpisodes =
                currentQueue.toMutableList().apply {
                    removeAt(priorityIndex)
                    shuffle()
                }

            currentQueue.clear()
            currentQueue.add(priorityEpisode)
            currentQueue.addAll(remainingEpisodes)
            currentIndex = 0
            contentStartIndex = 0

            Timber.d(
                "Queue shuffled with priority episode: ${priorityEpisode.name} (${currentQueue.size} total items)",
            )
        } else {
            currentQueue.shuffle()
            currentIndex = 0
            contentStartIndex = 0

            Timber.d("Queue pure shuffled (${currentQueue.size} items)")
        }

        updatePlaylistState()
    }

    private fun updatePlaylistState() {
        _playlistState.value =
            PlaylistState(
                queue = currentQueue.toList(),
                currentIndex = currentIndex,
                hasNext = hasNext(),
                hasPrevious = hasPrevious(),
                currentItem = getCurrentItem(),
                contentStartIndex = contentStartIndex,
                collectionName = collectionName,
            )

        Timber.d(
            "Playlist state updated: index=$currentIndex, hasNext=${hasNext()}, hasPrevious=${hasPrevious()}",
        )
    }

    private companion object {
        val QUEUE_EPISODE_IMAGE_TYPES = listOf(ImageType.PRIMARY, ImageType.LOGO)
        const val PREPARED_COLLECTION_MAX_AGE_MS = 60_000L
    }
}
