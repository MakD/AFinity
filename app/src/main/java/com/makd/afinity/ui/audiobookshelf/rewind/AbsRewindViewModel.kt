package com.makd.afinity.ui.audiobookshelf.rewind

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
import com.makd.afinity.data.database.dao.PlayHistoryDao
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.audiobookshelf.AbsRewindExtras
import com.makd.afinity.data.models.audiobookshelf.AbsRewindItemFacts
import com.makd.afinity.data.models.audiobookshelf.AbsYearAuthor
import com.makd.afinity.data.models.audiobookshelf.AbsYearGenre
import com.makd.afinity.data.models.audiobookshelf.AbsYearLongestBook
import com.makd.afinity.data.models.audiobookshelf.AbsYearMonth
import com.makd.afinity.data.models.audiobookshelf.AbsYearNarrator
import com.makd.afinity.data.models.audiobookshelf.AbsYearStats
import com.makd.afinity.data.models.audiobookshelf.LibraryItem
import com.makd.afinity.data.models.audiobookshelf.toRewindFacts
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsRewindStore
import com.makd.afinity.navigation.AudiobookshelfRewindKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

enum class RewindCard {
    INTRO,
    HOURS,
    MIX,
    AUTHOR,
    NARRATOR,
    MONTH,
    RHYTHM,
    LONGEST,
    GENRES,
    FINALE,
}

data class RewindRhythm(
    val monthSeconds: List<Double>,
    val activeDays: Int,
    val longestStreak: Int,
    val weekLevels: List<Int>,
    val averagePerActiveDay: Double,
    val topMonths: List<Int>,
    val topMonthsShare: Float,
    val biggestDay: LocalDate?,
    val biggestDaySeconds: Double,
)

data class AbsRewind(
    val year: Int,
    val totalSeconds: Double,
    val sessions: Int,
    val booksListened: Int,
    val booksFinished: Int,
    val bookSeconds: Double,
    val podcastSeconds: Double,
    val authors: List<AbsYearAuthor>,
    val narrator: AbsYearNarrator?,
    val month: AbsYearMonth?,
    val monthDailySeconds: Double,
    val longest: AbsYearLongestBook?,
    val longestCoverUrl: String?,
    val finishedCoverUrls: List<String>,
    val genres: List<AbsYearGenre>,
    val wallCoverUrls: List<String>,
    val rhythm: RewindRhythm?,
    val authorCovers: Map<String, List<String>>,
    val narratorCovers: List<String>,
    val genreCovers: Map<String, List<String>>,
    val cards: List<RewindCard>,
)

sealed interface AbsRewindUiState {
    data object Loading : AbsRewindUiState

    data object Error : AbsRewindUiState

    data class Empty(val year: Int) : AbsRewindUiState

    data class Ready(val rewind: AbsRewind) : AbsRewindUiState
}

@HiltViewModel(assistedFactory = AbsRewindViewModel.Factory::class)
class AbsRewindViewModel
@AssistedInject
constructor(
    @ApplicationContext private val appContext: Context,
    private val store: AbsRewindStore,
    private val repository: AudiobookshelfRepository,
    sessionManager: SessionManager,
    playHistoryDao: PlayHistoryDao,
    @param:Assisted private val navKey: AudiobookshelfRewindKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AudiobookshelfRewindKey): AbsRewindViewModel
    }

    val year: Int = navKey.year

    @OptIn(ExperimentalCoroutinesApi::class)
    val yourYearServerName: StateFlow<String?> =
        sessionManager.currentSession
            .flatMapLatest { session ->
                if (session == null) {
                    flowOf(null)
                } else {
                    playHistoryDao.estimateFlow(session.serverId, session.userId, year).map {
                        if (it.isEmpty()) null else session.server?.name.orEmpty()
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _state = MutableStateFlow<AbsRewindUiState>(AbsRewindUiState.Loading)
    val state: StateFlow<AbsRewindUiState> = _state.asStateFlow()

    private val _shareCovers = MutableStateFlow<Map<String, ImageBitmap>?>(null)
    val shareCovers: StateFlow<Map<String, ImageBitmap>?> = _shareCovers.asStateFlow()
    private var coversJob: Job? = null

    private var loadJob: Job? = null
    private var hasStoryStarted = false

    init {
        load()
    }

    fun load() {
        val config = repository.currentConfig.value
        if (config == null) {
            _state.value = AbsRewindUiState.Error
            return
        }
        _state.value = AbsRewindUiState.Loading
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val absUserId = config.absUserId
            val savedStats = store.savedStats(absUserId, year)
            val savedExtras = store.savedExtras(absUserId, year)
            if (savedStats != null && savedExtras != null) {
                show(savedStats.value, savedExtras.value, config.imageBase)
            }

            val stats =
                if (savedStats != null && !savedStats.isOutdated) {
                    savedStats.value
                } else {
                    store.refreshStats(absUserId, year).getOrNull() ?: savedStats?.value
                }
            if (stats == null) {
                _state.value = AbsRewindUiState.Error
                return@launch
            }
            if (stats.totalListeningTime < MIN_LISTENING_SECONDS) {
                show(stats, AbsRewindExtras(), config.imageBase)
                return@launch
            }

            val coverIds = stats.coverIds()
            val extras =
                savedExtras?.takeIf { !it.isOutdated && it.value.coverIds == coverIds }?.value
                    ?: refreshExtras(absUserId, coverIds, savedExtras?.value)
            show(stats, extras, config.imageBase)
        }
    }

    fun onStoryStarted() {
        hasStoryStarted = true
    }

    private fun AbsYearStats.coverIds(): List<String> =
        (booksWithCovers + finishedBooksWithCovers).distinct()

    private fun show(stats: AbsYearStats, extras: AbsRewindExtras, imageBase: String) {
        val shown = (_state.value as? AbsRewindUiState.Ready)?.rewind
        if (shown != null && hasStoryStarted) return
        if (stats.totalListeningTime < MIN_LISTENING_SECONDS) {
            _state.value = AbsRewindUiState.Empty(year)
            return
        }
        val rewind = stats.toRewind(year, imageBase, stats.coverIds(), extras.days, extras.items)
        if (rewind == shown) return
        _state.value = AbsRewindUiState.Ready(rewind)
        val hasSameCovers =
            shown != null &&
                shown.wallCoverUrls == rewind.wallCoverUrls &&
                shown.longestCoverUrl == rewind.longestCoverUrl
        if (!hasSameCovers) preloadShareCovers(rewind)
    }

    private suspend fun refreshExtras(
        absUserId: String,
        coverIds: List<String>,
        saved: AbsRewindExtras?,
    ): AbsRewindExtras = coroutineScope {
        val daysAsync = async {
            repository.getListeningStats().getOrNull()?.days?.filterKeys {
                it.startsWith("$year-")
            }
        }
        val itemsAsync = async { coverItems(coverIds).map { it.toRewindFacts() } }
        val fresh =
            AbsRewindExtras(
                coverIds = coverIds,
                days = daysAsync.await(),
                items = itemsAsync.await(),
            )
        if (fresh.days != null) {
            store.saveExtras(absUserId, year, fresh)
            fresh
        } else {
            fresh.copy(days = saved?.days)
        }
    }

    private suspend fun coverItems(coverIds: List<String>): List<LibraryItem> {
        val cached = repository.getCachedItems(coverIds)
        val cachedIds = cached.map { it.id }.toSet()
        val missing = coverIds.filterNot { it in cachedIds }
        if (missing.isEmpty()) return cached
        val fetched = coroutineScope {
            missing
                .map { id -> async { repository.getItemDetails(id).getOrNull() } }
                .awaitAll()
                .filterNotNull()
        }
        return cached + fetched
    }

    private fun preloadShareCovers(rewind: AbsRewind) {
        coversJob?.cancel()
        _shareCovers.value = null
        coversJob = viewModelScope.launch {
            val loader = SingletonImageLoader.get(appContext)
            val urls = (rewind.wallCoverUrls + listOfNotNull(rewind.longestCoverUrl)).distinct()
            val loaded = coroutineScope {
                urls
                    .map { url -> async { url to loadCover(loader, url) } }
                    .awaitAll()
                    .mapNotNull { (url, bitmap) -> bitmap?.let { url to it } }
                    .toMap()
            }
            _shareCovers.value = loaded
        }
    }

    private suspend fun loadCover(loader: ImageLoader, url: String): ImageBitmap? {
        val request =
            ImageRequest.Builder(appContext)
                .data(url)
                .size(SHARE_COVER_PX, SHARE_COVER_PX)
                .allowHardware(false)
                .build()
        val result = loader.execute(request) as? SuccessResult ?: return null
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
        private const val MIN_LISTENING_SECONDS = 60.0
        private const val WALL_COVER_PX = 240
        private const val LONGEST_COVER_PX = 720
        private const val FAN_SIDE_COVERS = 4
        private const val SHARE_COVER_PX = 240
        private const val MIN_ACTIVE_DAYS = 2
        private const val WEEKS = 52
        private const val DAYS_PER_WEEK = 7
        private const val SECONDS_PER_HOUR = 3600.0
        private const val SECONDS_PER_DAY = 86_400.0
        private val WEEK_LEVEL_HOURS = listOf(2.0, 6.0, 15.0)
    }

    private fun AbsYearStats.toRewind(
        year: Int,
        imageBase: String,
        coverIds: List<String>,
        days: Map<String, JsonElement>?,
        items: List<AbsRewindItemFacts>,
    ): AbsRewind {
        val books = totalBookListeningTime ?: 0.0
        val podcasts = totalPodcastListeningTime ?: 0.0
        val authors = topAuthors.orEmpty().filter { it.time > 0 }.take(3)
        val genres = topGenres.orEmpty().filter { it.time > 0 }.take(3)
        val narrator = mostListenedNarrator?.takeIf { it.time > 0 && it.name.isNotBlank() }
        val month = mostListenedMonth?.takeIf { it.time > 0 && it.month in 0..11 }
        val monthDaily =
            month?.let { it.time / YearMonth.of(year, it.month + 1).lengthOfMonth() } ?: 0.0
        val rhythm = rhythmFor(year, days)
        val orderedItems = coverIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
        fun urlsWhere(match: (AbsRewindItemFacts) -> Boolean): List<String> =
            orderedItems.filter(match).map { coverUrl(imageBase, it.id, WALL_COVER_PX) }
        val cards = buildList {
            add(RewindCard.INTRO)
            add(RewindCard.HOURS)
            if (books > 0 && podcasts > 0) add(RewindCard.MIX)
            if (authors.isNotEmpty()) add(RewindCard.AUTHOR)
            if (narrator != null) add(RewindCard.NARRATOR)
            if (month != null) add(RewindCard.MONTH)
            if (rhythm != null) add(RewindCard.RHYTHM)
            if (longestAudiobookFinished != null) add(RewindCard.LONGEST)
            if (genres.isNotEmpty()) add(RewindCard.GENRES)
            add(RewindCard.FINALE)
        }
        return AbsRewind(
            year = year,
            totalSeconds = totalListeningTime,
            sessions = totalListeningSessions,
            booksListened = numBooksListened,
            booksFinished = numBooksFinished,
            bookSeconds = books,
            podcastSeconds = podcasts,
            authors = authors,
            narrator = narrator,
            month = month,
            monthDailySeconds = monthDaily,
            longest = longestAudiobookFinished,
            longestCoverUrl =
                longestAudiobookFinished?.let { coverUrl(imageBase, it.id, LONGEST_COVER_PX) },
            finishedCoverUrls =
                finishedBooksWithCovers
                    .filter { it != longestAudiobookFinished?.id }
                    .take(FAN_SIDE_COVERS)
                    .map { coverUrl(imageBase, it, WALL_COVER_PX) },
            genres = genres,
            wallCoverUrls = coverIds.map { coverUrl(imageBase, it, WALL_COVER_PX) },
            rhythm = rhythm,
            authorCovers =
                authors.associate { author ->
                    author.name to urlsWhere { item -> item.hasAuthor(author.name) }
                },
            narratorCovers =
                narrator
                    ?.let { voice ->
                        urlsWhere { item -> item.hasNarrator(voice.name) }
                    }
                    .orEmpty(),
            genreCovers =
                genres.associate { genre ->
                    genre.genre to
                        urlsWhere { item ->
                            item.genres.any { it.equals(genre.genre, ignoreCase = true) }
                        }
                },
            cards = cards,
        )
    }

    private fun rhythmFor(year: Int, days: Map<String, JsonElement>?): RewindRhythm? {
        val prefix = "$year-"
        val perDay =
            days
                .orEmpty()
                .mapNotNull { (key, value) ->
                    if (!key.startsWith(prefix)) return@mapNotNull null
                    val date = parseDate(key) ?: return@mapNotNull null
                    val seconds = (value as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
                    if (seconds > 0) date to seconds else null
                }
                .toMap()
        if (perDay.size < MIN_ACTIVE_DAYS) return null
        val months = MutableList(12) { 0.0 }
        val weeks = MutableList(WEEKS) { 0.0 }
        perDay.forEach { (date, seconds) ->
            months[date.monthValue - 1] += seconds
            weeks[((date.dayOfYear - 1) / DAYS_PER_WEEK).coerceAtMost(WEEKS - 1)] += seconds
        }
        val sorted = perDay.keys.sorted()
        var longest = 1
        var current = 1
        for (index in 1 until sorted.size) {
            current = if (sorted[index - 1].plusDays(1) == sorted[index]) current + 1 else 1
            longest = maxOf(longest, current)
        }
        val total = months.sum()
        val topMonths =
            months.indices.filter { months[it] > 0 }.sortedByDescending { months[it] }.take(2)
        val biggest = perDay.maxByOrNull { it.value }?.takeIf { it.value <= SECONDS_PER_DAY }
        return RewindRhythm(
            monthSeconds = months,
            activeDays = perDay.size,
            longestStreak = longest,
            weekLevels =
                weeks.map { seconds ->
                    if (seconds <= 0) {
                        0
                    } else {
                        1 + WEEK_LEVEL_HOURS.count { seconds / SECONDS_PER_HOUR >= it }
                    }
                },
            averagePerActiveDay = total / perDay.size,
            topMonths = topMonths.sorted(),
            topMonthsShare =
                if (total > 0) (topMonths.sumOf { months[it] } / total).toFloat() else 0f,
            biggestDay = biggest?.key,
            biggestDaySeconds = biggest?.value ?: 0.0,
        )
    }

    private fun AbsRewindItemFacts.hasAuthor(name: String): Boolean = authors.any {
        it.equals(name, ignoreCase = true)
    }

    private fun AbsRewindItemFacts.hasNarrator(name: String): Boolean = narrators.any {
        it.equals(name, ignoreCase = true)
    }

    private fun parseDate(value: String): LocalDate? =
        try {
            LocalDate.parse(value)
        } catch (e: DateTimeParseException) {
            null
        }

    private fun coverUrl(imageBase: String, itemId: String, width: Int): String =
        "$imageBase/api/items/$itemId/cover?width=$width"
}
