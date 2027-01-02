package com.makd.afinity.ui.rewind.year

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.makd.afinity.data.history.recap.YearRecap
import com.makd.afinity.data.history.recap.YearRecapLoader
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.extensions.toAfinityTrack
import com.makd.afinity.data.models.music.AfinityTrack
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.navigation.YourYearKey
import com.makd.afinity.util.JellyfinImageUrlBuilder
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class YearCard {
    INTRO,
    HOURS,
    TOP_SHOW,
    FINISHED,
    MOVIES,
    DECADES,
    FACE,
    ARTIST,
    SONGS,
    GENRES,
    FORGOTTEN,
    REQUESTS,
    AUDIOBOOKS,
    ACROSS,
    FINALE,
}

data class WallTile(val url: String, val poster: Boolean)

class YearImages(
    private val imageBase: String,
    private val absImageBase: String?,
    private val builder: JellyfinImageUrlBuilder,
) {
    fun item(itemId: String, tag: String? = null, width: Int = POSTER_PX): String =
        builder.buildPrimaryImageUrl(
            imageBase = imageBase,
            itemId = itemId,
            tag = tag,
            maxWidth = width,
        )

    fun abs(itemId: String, width: Int = POSTER_PX): String? = absImageBase?.let {
        "$it/api/items/$itemId/cover?width=$width"
    }

    companion object {
        const val POSTER_PX = 360
    }
}

data class YourYear(
    val recap: YearRecap,
    val serverName: String,
    val images: YearImages,
    val wall: List<WallTile>,
    val cards: List<YearCard>,
)

sealed interface YourYearUiState {
    data object Loading : YourYearUiState

    data object Error : YourYearUiState

    data class Empty(val year: Int, val serverName: String) : YourYearUiState

    data class Ready(val year: YourYear) : YourYearUiState
}

@HiltViewModel(assistedFactory = YourYearViewModel.Factory::class)
class YourYearViewModel
@AssistedInject
constructor(
    @ApplicationContext private val appContext: Context,
    private val loader: YearRecapLoader,
    private val sessionManager: SessionManager,
    private val mediaRepository: MediaRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val imageUrlBuilder: JellyfinImageUrlBuilder,
    @param:Assisted private val navKey: YourYearKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: YourYearKey): YourYearViewModel
    }

    val year: Int = navKey.year

    private val _state = MutableStateFlow<YourYearUiState>(YourYearUiState.Loading)
    val state: StateFlow<YourYearUiState> = _state.asStateFlow()

    private val _shareCovers = MutableStateFlow<Map<String, ImageBitmap>?>(null)
    val shareCovers: StateFlow<Map<String, ImageBitmap>?> = _shareCovers.asStateFlow()
    private var coversJob: Job? = null

    private var loadJob: Job? = null
    private var hasStoryStarted = false

    init {
        load()
    }

    fun load() {
        _state.value = YourYearUiState.Loading
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val serverName = sessionManager.currentSession.value?.server?.name.orEmpty()
            loader.load(year).collect { result ->
                result
                    .onSuccess { show(it, serverName) }
                    .onFailure { _state.value = YourYearUiState.Error }
            }
        }
    }

    fun onStoryStarted() {
        hasStoryStarted = true
    }

    private fun show(recap: YearRecap, serverName: String) {
        val shown = (_state.value as? YourYearUiState.Ready)?.year
        if (shown != null && (hasStoryStarted || shown.recap == recap)) return
        if (recap.jellyfinMs <= 0L && recap.audiobooks == null) {
            _state.value = YourYearUiState.Empty(year, serverName)
            return
        }
        val images =
            YearImages(
                imageBase = mediaRepository.getImageBase(),
                absImageBase = audiobookshelfRepository.currentConfig.value?.imageBase,
                builder = imageUrlBuilder,
            )
        val ready =
            YourYear(
                recap = recap,
                serverName = serverName,
                images = images,
                wall = wall(recap, images),
                cards = cards(recap),
            )
        _state.value = YourYearUiState.Ready(ready)
        if (shown?.wall != ready.wall) preloadShareCovers(ready.wall)
    }

    fun playForgotten(onReady: (List<AfinityTrack>) -> Unit) {
        val ready = (_state.value as? YourYearUiState.Ready)?.year ?: return
        val ids = ready.recap.forgotten.mapNotNull { it.itemId.toUuidOrNull() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val baseUrl = mediaRepository.getBaseUrl()
            val byId =
                mediaRepository
                    .getItemsByIdsResult(ids, null, enableUserData = true)
                    .getOrNull()
                    .orEmpty()
                    .associateBy { it.id }
            val tracks = ids.mapNotNull { byId[it]?.toAfinityTrack(baseUrl) }
            if (tracks.isNotEmpty()) onReady(tracks)
        }
    }

    private fun String.toUuidOrNull(): UUID? =
        try {
            UUID.fromString(this)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun cards(recap: YearRecap): List<YearCard> = buildList {
        add(YearCard.INTRO)
        if (recap.jellyfinMs > 0L) add(YearCard.HOURS)
        if (recap.topShows.isNotEmpty()) add(YearCard.TOP_SHOW)
        recap.finished?.let { if (it.ended.isNotEmpty() || it.caughtUp > 0) add(YearCard.FINISHED) }
        if (recap.topMovies.isNotEmpty()) add(YearCard.MOVIES)
        if (recap.decades.size >= 2) add(YearCard.DECADES)
        if (recap.face != null) add(YearCard.FACE)
        if (recap.topArtist != null) add(YearCard.ARTIST)
        if (recap.topSongs.size >= 3) add(YearCard.SONGS)
        if (recap.topGenres.isNotEmpty()) add(YearCard.GENRES)
        if (recap.forgotten.size >= 2) add(YearCard.FORGOTTEN)
        if (recap.requests != null) add(YearCard.REQUESTS)
        if (recap.audiobooks != null) add(YearCard.AUDIOBOOKS)
        if (recap.audiobooks != null && recap.jellyfinMs > 0L) add(YearCard.ACROSS)
        add(YearCard.FINALE)
    }

    private fun wall(recap: YearRecap, images: YearImages): List<WallTile> {
        val shows = recap.topShows.map { WallTile(images.item(it.seriesId), poster = true) }
        val movies =
            recap.topMovies.map { WallTile(images.item(it.itemId, it.imageTag), poster = true) }
        val music =
            recap.topSongs.mapNotNull { song ->
                (song.albumId ?: song.itemId).let { WallTile(images.item(it), poster = false) }
            }
        val books =
            recap.audiobooks?.coverIds.orEmpty().mapNotNull { id ->
                images.abs(id)?.let { WallTile(it, poster = false) }
            }
        val lanes = listOf(books, shows, music, movies).filter { it.isNotEmpty() }
        if (lanes.isEmpty()) return emptyList()
        val longest = lanes.maxOf { it.size }
        return buildList {
            for (i in 0 until longest) {
                lanes.forEach { lane -> lane.getOrNull(i)?.let { add(it) } }
            }
        }
            .distinctBy { it.url }
    }

    private fun preloadShareCovers(wall: List<WallTile>) {
        coversJob?.cancel()
        _shareCovers.value = null
        coversJob = viewModelScope.launch {
            val imageLoader = SingletonImageLoader.get(appContext)
            val loaded = coroutineScope {
                wall
                    .map { tile -> async { tile.url to loadCover(imageLoader, tile.url) } }
                    .awaitAll()
                    .mapNotNull { (url, bitmap) -> bitmap?.let { url to it } }
                    .toMap()
            }
            _shareCovers.value = loaded
        }
    }

    private suspend fun loadCover(imageLoader: ImageLoader, url: String): ImageBitmap? {
        val request =
            ImageRequest.Builder(appContext)
                .data(url)
                .size(SHARE_COVER_PX, SHARE_COVER_PX)
                .allowHardware(false)
                .build()
        val result = imageLoader.execute(request) as? SuccessResult ?: return null
        val decoded = result.image.asDrawable(appContext.resources).toBitmap()
        val bitmap =
            if (decoded.config == Bitmap.Config.HARDWARE) {
                decoded.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                decoded
            }
        return bitmap.asImageBitmap()
    }

    companion object {
        private const val SHARE_COVER_PX = 240
    }
}
