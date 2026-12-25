package com.makd.afinity.ui.playlist

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.manager.DownloadPermissions
import com.makd.afinity.data.models.download.DownloadInfo
import com.makd.afinity.data.models.download.DownloadQuality
import com.makd.afinity.data.models.download.DownloadStatus
import com.makd.afinity.data.models.download.PlaylistDownloadFilter
import com.makd.afinity.data.models.download.combinedSecondsLeft
import com.makd.afinity.data.models.download.expectedTotalBytes
import com.makd.afinity.data.models.download.hasEstimatedTotal
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.PlaylistEntry
import com.makd.afinity.data.models.media.UserDataPatch
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.models.player.MusicQuality
import com.makd.afinity.data.repository.AppDataRepository
import com.makd.afinity.data.repository.FieldSets
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.store.ItemStore
import com.makd.afinity.data.store.QueryInvalidator
import com.makd.afinity.data.store.QueryKey
import com.makd.afinity.navigation.PlaylistKey
import com.makd.afinity.ui.components.DownloadConfirm
import com.makd.afinity.ui.components.DownloadConfirmKind
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

private const val ARTIST_LOOKUP_CHUNK = 100

data class PlaylistArtistEntry(val name: String, val imageUrl: String?)

sealed interface PlaylistDownloadMessage {
    data class PartiallyStarted(val started: Int, val expected: Int) : PlaylistDownloadMessage

    data class Failed(val reason: String?) : PlaylistDownloadMessage
}

data class VideoPlaybackRequest(
    val itemId: UUID,
    val mediaSourceId: String,
    val startPositionMs: Long,
    val playlistId: UUID,
    val shuffle: Boolean,
)

private fun AfinityPlaylist.withEntryTotals(entries: List<PlaylistEntry>): AfinityPlaylist =
    copy(
        songCount = entries.size,
        runtimeTicks =
            entries.sumOf {
                when (it) {
                    is PlaylistEntry.Audio -> it.track.runtimeTicks
                    is PlaylistEntry.Video -> it.item.runtimeTicks
                }
            },
    )

data class PlaylistUiState(
    val playlist: AfinityPlaylist? = null,
    val entries: List<PlaylistEntry> = emptyList(),
    val artistEntries: List<PlaylistArtistEntry> = emptyList(),
    val audioCount: Int = 0,
    val videoCount: Int = 0,
    val audioOnly: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val deleted: Boolean = false,
    val playlistDownloadInfo: DownloadInfo? = null,
    val trackDownloadInfos: Map<UUID, DownloadInfo> = emptyMap(),
) {
    val tracks: List<AfinityTrack>
        get() = entries.filterIsInstance<PlaylistEntry.Audio>().map { it.track }

    val hiddenItemCount: Int
        get() = if (audioOnly) videoCount else 0

    val isMixed: Boolean
        get() = !audioOnly && audioCount > 0 && videoCount > 0

    val entryKeys: List<String> =
        HashMap<String, Int>().let { seen ->
            entries.map { entry ->
                val base = entry.playlistItemId ?: entry.id.toString()
                val occurrence = seen.merge(base, 1, Int::plus)!! - 1
                if (occurrence == 0) base else "$base#$occurrence"
            }
        }

    val canReorder: Boolean
        get() =
            entries.size == audioCount + videoCount &&
                entries.all { it.playlistItemId != null } &&
                entries.mapTo(HashSet()) { it.playlistItemId }.size == entries.size
}

@HiltViewModel(assistedFactory = PlaylistViewModel.Factory::class)
class PlaylistViewModel
@AssistedInject
constructor(
    @param:ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val mediaRepository: MediaRepository,
    private val downloadRepository: DownloadRepository,
    private val appDataRepository: AppDataRepository,
    private val downloadPermissions: DownloadPermissions,
    private val itemStore: ItemStore,
    private val queryInvalidator: QueryInvalidator,
    preferencesRepository: PreferencesRepository,
    @param:Assisted private val navKey: PlaylistKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: PlaylistKey): PlaylistViewModel
    }

    val playlistId: UUID = UUID.fromString(navKey.playlistId)

    val defaultMusicDownloadQuality: StateFlow<Int> =
        preferencesRepository
            .getMusicDownloadQualityFlow()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                MusicQuality.ORIGINAL_BITRATE,
            )

    val isDownloadAllowedByServer: StateFlow<Boolean> = downloadPermissions.isAllowedByServer

    val canDownloadOnNetwork: StateFlow<Boolean> = downloadPermissions.isAllowedOnNetwork

    private val audioOnly: Boolean = navKey.audioOnly

    private val _uiState = MutableStateFlow(PlaylistUiState(audioOnly = audioOnly))

    private val artistImageUrls = mutableMapOf<UUID, String?>()
    private var artistImageJob: Job? = null

    private val _videoPlaybackRequests = MutableSharedFlow<VideoPlaybackRequest>()
    val videoPlaybackRequests = _videoPlaybackRequests.asSharedFlow()

    private val _downloadMessages = MutableSharedFlow<PlaylistDownloadMessage>()
    val downloadMessages = _downloadMessages.asSharedFlow()
    val uiState: StateFlow<PlaylistUiState> =
        itemStore.project(viewModelScope, _uiState) { state ->
            val entries =
                liveEach(
                    state.entries,
                    inner = { entry ->
                        when (entry) {
                            is PlaylistEntry.Video -> entry.item
                            is PlaylistEntry.Audio -> entry.track
                        }
                    },
                    rebuild = { entry, owner ->
                        when (entry) {
                            is PlaylistEntry.Video ->
                                (owner as? AfinityItem)?.let { entry.copy(item = it) } ?: entry
                            is PlaylistEntry.Audio ->
                                (owner as? AfinityTrack)?.let { entry.copy(track = it) } ?: entry
                        }
                    },
                )
            if (entries === state.entries) state else state.copy(entries = entries)
        }

    init {
        load()
        observeDownloads()
        viewModelScope.launch {
            queryInvalidator.invalidations.collect { keys ->
                if (QueryKey.PlaylistEntries(playlistId) in keys) reload()
            }
        }
    }

    fun toggleTrackFavorite(trackId: UUID) {
        val track = uiState.value.tracks.find { it.id == trackId } ?: return
        val newFavorite = !track.favorite
        itemStore.applyPatch(trackId, UserDataPatch(favorite = newFavorite))
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(trackId, newFavorite) }
                .onSuccess { appDataRepository.updateTrackFavoriteStatus(track, newFavorite) }
                .onFailure {
                    itemStore.applyPatch(trackId, UserDataPatch(favorite = track.favorite))
                }
        }
    }

    fun toggleFavorite() {
        val playlist = _uiState.value.playlist ?: return
        val newFavorite = !playlist.favorite
        _uiState.update { it.copy(playlist = playlist.copy(favorite = newFavorite)) }
        viewModelScope.launch {
            runCatching { musicRepository.setFavorite(playlist.id, newFavorite) }
                .onSuccess { appDataRepository.updatePlaylistFavoriteStatus(playlist, newFavorite) }
                .onFailure {
                    _uiState.update {
                        it.copy(playlist = playlist.copy(favorite = playlist.favorite))
                    }
                }
        }
    }

    fun removeEntry(entry: PlaylistEntry, index: Int) {
        val entryId = entry.playlistItemId ?: return
        val currentEntries = _uiState.value.entries
        val removedIndex =
            index.takeIf { currentEntries.getOrNull(it) == entry }
                ?: currentEntries.indexOfFirst { it.playlistItemId == entryId }
        if (removedIndex < 0) return
        val remaining = currentEntries.filterIndexed { i, _ -> i != removedIndex }
        val survivors = remaining.withIndex().filter { it.value.playlistItemId == entryId }
        _uiState.update { state ->
            state.copy(
                entries = remaining,
                audioCount = remaining.count { it is PlaylistEntry.Audio },
                videoCount =
                    if (state.audioOnly) state.videoCount
                    else remaining.count { it is PlaylistEntry.Video },
                playlist = state.playlist?.withEntryTotals(remaining),
            )
        }
        viewModelScope.launch {
            runCatching { musicRepository.removeTracksFromPlaylist(playlistId, listOf(entryId)) }
                .onSuccess {
                    if (survivors.isNotEmpty()) {
                        restoreSharedEntryCopies(
                            itemId = entry.id,
                            copies = survivors.size,
                            firstPosition = if (audioOnly) null else survivors.first().index,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(
                            entries = currentEntries,
                            audioCount = currentEntries.count { it is PlaylistEntry.Audio },
                            videoCount =
                                if (state.audioOnly) state.videoCount
                                else currentEntries.count { it is PlaylistEntry.Video },
                            playlist = state.playlist?.withEntryTotals(currentEntries),
                        )
                    }
                }
        }
    }

    private suspend fun restoreSharedEntryCopies(itemId: UUID, copies: Int, firstPosition: Int?) {
        try {
            val present =
                mediaRepository.getPlaylistEntries(playlistId).entries.count { it.id == itemId }
            val missing = copies - present
            if (missing > 0) {
                repeat(missing) { musicRepository.addTracksToPlaylist(playlistId, listOf(itemId)) }
                if (firstPosition != null && present == 0) {
                    val readded =
                        mediaRepository
                            .getPlaylistEntries(playlistId)
                            .entries
                            .withIndex()
                            .firstOrNull { it.value.id == itemId }
                    val newItemId = readded?.value?.playlistItemId
                    if (newItemId != null && readded.index != firstPosition) {
                        mediaRepository.movePlaylistItem(playlistId, newItemId, firstPosition)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to restore duplicate playlist entries in $playlistId")
        }
        reload()
    }

    fun moveEntry(fromKey: String, toKey: String) {
        val current = _uiState.value.entries
        val from = current.indexOfFirst { it.playlistItemId == fromKey }
        val to = current.indexOfFirst { it.playlistItemId == toKey }
        if (from == -1 || to == -1 || from == to) return
        _uiState.update {
            it.copy(entries = current.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    fun moveEntryBy(key: String, steps: Int) {
        val entries = _uiState.value.entries
        val from = entries.indexOfFirst { it.playlistItemId == key }
        val neighbourKey = entries.getOrNull(from + steps)?.playlistItemId
        if (from == -1 || neighbourKey == null) return
        moveEntry(key, neighbourKey)
        commitEntryMove(key)
    }

    fun commitEntryMove(movedKey: String) {
        val newIndex = _uiState.value.entries.indexOfFirst { it.playlistItemId == movedKey }
        if (newIndex == -1) return
        viewModelScope.launch {
            val moved = mediaRepository.movePlaylistItem(playlistId, movedKey, newIndex)
            if (!moved) {
                Timber.w("Move rejected by server, reloading playlist $playlistId")
                reload()
            }
        }
    }

    fun playVideoEntry(item: AfinityItem, shuffle: Boolean = false) {
        viewModelScope.launch {
            val sourceId =
                item.sources.firstOrNull()?.id
                    ?: mediaRepository
                        .getItem(item.id, FieldSets.PLAYABLE_EPISODE)
                        ?.mediaSources
                        ?.firstOrNull()
                        ?.id
            if (sourceId == null) {
                Timber.w("Playlist entry has no playable source: ${item.name}")
                return@launch
            }
            _videoPlaybackRequests.emit(
                VideoPlaybackRequest(
                    itemId = item.id,
                    mediaSourceId = sourceId,
                    startPositionMs =
                        if (item.playbackPositionTicks > 0) item.playbackPositionTicks / 10000
                        else 0L,
                    playlistId = playlistId,
                    shuffle = shuffle,
                ),
            )
        }
    }

    fun deletePlaylist() {
        viewModelScope.launch {
            runCatching { musicRepository.deletePlaylist(playlistId) }
                .onSuccess { _uiState.update { it.copy(deleted = true) } }
                .onFailure { Timber.e(it, "Failed to delete playlist $playlistId") }
        }
    }

    fun downloadPlaylist(
        filter: PlaylistDownloadFilter = defaultDownloadFilter(),
        quality: DownloadQuality? = null,
        volumeId: String? = null,
    ) {
        val expected =
            _uiState.value.let { state ->
                when (filter) {
                    PlaylistDownloadFilter.AUDIO -> state.audioCount
                    PlaylistDownloadFilter.VIDEO -> state.videoCount
                    PlaylistDownloadFilter.ALL -> state.audioCount + state.videoCount
                }
            }
        viewModelScope.launch {
            downloadRepository
                .startPlaylistDownload(
                    playlistId,
                    volumeId = volumeId,
                    filter = filter,
                    quality = quality,
                )
                .onSuccess { started ->
                    if (started < expected) {
                        _downloadMessages.emit(
                            PlaylistDownloadMessage.PartiallyStarted(started, expected),
                        )
                    }
                }
                .onFailure {
                    Timber.e(it, "Failed to start playlist download")
                    _downloadMessages.emit(PlaylistDownloadMessage.Failed(it.message))
                }
        }
    }

    fun defaultDownloadFilter(): PlaylistDownloadFilter =
        when {
            _uiState.value.audioOnly -> PlaylistDownloadFilter.AUDIO
            _uiState.value.videoCount == 0 -> PlaylistDownloadFilter.AUDIO
            _uiState.value.audioCount == 0 -> PlaylistDownloadFilter.VIDEO
            else -> PlaylistDownloadFilter.ALL
        }

    private fun playlistDownloadTargets(deleteCompleted: Boolean): List<DownloadInfo> =
        _uiState.value.trackDownloadInfos.values.filter {
            (it.status == DownloadStatus.COMPLETED) == deleteCompleted
        }

    fun playlistDownloadConfirm(): DownloadConfirm? {
        val isDelete = _uiState.value.playlistDownloadInfo?.status == DownloadStatus.COMPLETED
        val targets = playlistDownloadTargets(isDelete)
        if (targets.isEmpty()) return null
        return DownloadConfirm(
            kind = if (isDelete) DownloadConfirmKind.DELETE else DownloadConfirmKind.CANCEL,
            title = _uiState.value.playlist?.name.orEmpty(),
            count = targets.size,
            bytes = targets.sumOf { it.totalBytes },
        )
    }

    fun cancelPlaylistDownload(deleteCompleted: Boolean) {
        viewModelScope.launch {
            playlistDownloadTargets(deleteCompleted).forEach {
                downloadRepository.cancelDownload(it.id)
            }
        }
    }

    private var lastAllDownloads: List<DownloadInfo> = emptyList()

    private fun observeDownloads() {
        viewModelScope.launch {
            downloadRepository.getAllDownloadsFlow().collect { allDownloads ->
                lastAllDownloads = allDownloads
                updateDownloadState(allDownloads)
            }
        }
    }

    private fun updateDownloadState(allDownloads: List<DownloadInfo>) {
        val entries = _uiState.value.entries
        val entryIds = entries.map { it.id }.toSet()
        val playlistIdStr = playlistId.toString()
        val stamped = allDownloads.filter { it.playlistId == playlistIdStr }
        val playlistDownloads = allDownloads.filter {
            it.itemId in entryIds || it.playlistId == playlistIdStr
        }
        val expected = if (stamped.isNotEmpty()) stamped.size else entries.size
        _uiState.update {
            it.copy(
                playlistDownloadInfo = aggregatePlaylistDownloadInfo(playlistDownloads, expected),
                trackDownloadInfos = playlistDownloads.associateBy { info -> info.itemId },
            )
        }
    }

    private fun aggregatePlaylistDownloadInfo(
        downloads: List<DownloadInfo>,
        totalTracks: Int,
    ): DownloadInfo? {
        if (downloads.isEmpty()) return null
        val hasActive = downloads.any {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }
        val allComplete = downloads.all { it.status == DownloadStatus.COMPLETED }
        if (!hasActive && !(allComplete && totalTracks > 0 && downloads.size >= totalTracks))
            return null
        val status =
            when {
                downloads.any { it.status == DownloadStatus.DOWNLOADING } ->
                    DownloadStatus.DOWNLOADING
                downloads.any { it.status == DownloadStatus.QUEUED } -> DownloadStatus.QUEUED
                downloads.all { it.status == DownloadStatus.COMPLETED } -> DownloadStatus.COMPLETED
                downloads.any { it.status == DownloadStatus.FAILED } -> DownloadStatus.FAILED
                else -> DownloadStatus.PAUSED
            }
        val first = downloads.first()
        return DownloadInfo(
            id = playlistId,
            itemId = playlistId,
            itemName = _uiState.value.playlist?.name ?: first.itemName,
            itemType = "Playlist",
            sourceId = "",
            sourceName = "",
            status = status,
            progress = downloads.map { it.progress }.average().toFloat(),
            bytesDownloaded = downloads.sumOf { it.bytesDownloaded },
            totalBytes = downloads.expectedTotalBytes(),
            filePath = null,
            error = null,
            createdAt = downloads.minOf { it.createdAt },
            updatedAt = downloads.maxOf { it.updatedAt },
            serverId = first.serverId,
            userId = first.userId,
            isTotalEstimated = downloads.hasEstimatedTotal(),
            secondsLeft = downloads.combinedSecondsLeft(),
        )
    }

    fun downloadTrack(trackId: UUID, volumeId: String? = null) {
        viewModelScope.launch {
            downloadRepository.startDownload(trackId, "", volumeId = volumeId).onFailure {
                Timber.e(it, "Failed to download track $trackId")
            }
        }
    }

    fun cancelTrackDownload(trackId: UUID) {
        val info = _uiState.value.trackDownloadInfos[trackId] ?: return
        viewModelScope.launch { downloadRepository.cancelDownload(info.id) }
    }

    fun reload() {
        viewModelScope.launch {
            try {
                val contentsDeferred = async { mediaRepository.getPlaylistEntries(playlistId) }
                val playlistDeferred = async { musicRepository.getPlaylistById(playlistId) }
                val contents = contentsDeferred.await()
                val entries = contents.entries.applyLens()
                _uiState.update {
                    it.copy(
                        playlist = playlistDeferred.await()?.withEntryTotals(entries),
                        entries = entries,
                        audioCount = contents.audioCount,
                        videoCount = contents.videoCount,
                        artistEntries = buildArtistEntries(entries),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to reload playlist $playlistId")
            }
        }
    }

    fun retry() {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val playlistDeferred = async { musicRepository.getPlaylistByIdResult(playlistId) }
                val contentsDeferred = async { mediaRepository.getPlaylistEntries(playlistId) }
                val contents = contentsDeferred.await()
                val entries = contents.entries.applyLens()
                val playlist =
                    playlistDeferred.await().getOrElse { e ->
                        if (e is CancellationException) throw e
                        Timber.e(e, "Failed to load playlist $playlistId")
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error =
                                    context.getString(R.string.error_content_unavailable_server),
                            )
                        }
                        return@launch
                    }
                _uiState.update {
                    it.copy(
                        playlist = playlist?.withEntryTotals(entries),
                        entries = entries,
                        audioCount = contents.audioCount,
                        videoCount = contents.videoCount,
                        artistEntries = buildArtistEntries(entries),
                        isLoading = false,
                        error = null,
                    )
                }
                updateDownloadState(lastAllDownloads)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load playlist $playlistId")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = context.getString(R.string.error_content_unavailable_server),
                    )
                }
            }
        }
    }

    private fun List<PlaylistEntry>.applyLens(): List<PlaylistEntry> =
        if (audioOnly) filterIsInstance<PlaylistEntry.Audio>() else this

    private fun buildArtistEntries(entries: List<PlaylistEntry>): List<PlaylistArtistEntry> {
        val grouped =
            entries
                .filterIsInstance<PlaylistEntry.Audio>()
                .map { it.track }
                .filter { it.artistId != null && it.artist != null }
                .groupBy { it.artistId!! }
                .entries
                .sortedByDescending { it.value.size }
        resolveArtistImages(grouped.map { it.key }, entries)
        return grouped.mapNotNull { (artistId, group) ->
            val name = group.first().artist ?: return@mapNotNull null
            PlaylistArtistEntry(name = name, imageUrl = artistImageUrls[artistId])
        }
    }

    private fun resolveArtistImages(artistIds: List<UUID>, entries: List<PlaylistEntry>) {
        val missing = artistIds.filterNot { it in artistImageUrls }
        if (missing.isEmpty()) return
        artistImageJob?.cancel()
        artistImageJob = viewModelScope.launch {
            val found =
                missing
                    .chunked(ARTIST_LOOKUP_CHUNK)
                    .flatMap { chunk -> musicRepository.getArtistsByIds(chunk) }
                    .associateBy { it.id }
            missing.forEach { id -> artistImageUrls[id] = found[id]?.images?.primary?.toString() }
            _uiState.update { it.copy(artistEntries = buildArtistEntries(entries)) }
        }
    }
}
