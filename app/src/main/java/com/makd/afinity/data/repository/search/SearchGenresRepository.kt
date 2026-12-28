package com.makd.afinity.data.repository.search

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.GenreCount
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.media.AfinityCollection
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.audiobookshelf.AbsGenreScope
import com.makd.afinity.data.repository.home.HomeCacheRepository
import com.makd.afinity.data.repository.media.MediaRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

enum class SearchGenreKind(val itemType: String) {
    MOVIES("MOVIE"),
    SHOWS("SERIES"),
    BOOKS("BOOK"),
    MUSIC_VIDEOS("MUSIC_VIDEO"),
}

@Serializable private data class SavedGenres(val fetchedAt: Long, val genres: List<GenreCount>)

@Serializable private data class SavedSources(val sources: Map<String, SavedGenres> = emptyMap())

@Singleton
class SearchGenresRepository
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val mediaRepository: MediaRepository,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val homeCache: HomeCacheRepository,
) {
    private class Source(val id: String, val fetch: suspend () -> Result<List<GenreCount>>)

    private data class AccountGenres(val account: String, val saved: SavedSources)

    private val punctuation = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val plainestName =
        compareBy<String> { name -> name.count { !it.isLetterOrDigit() && it != ' ' } }
            .thenBy { it }

    private val biggestFirst = compareByDescending<GenreCount> { it.titles }.thenBy { it.name }

    private val json = Json { ignoreUnknownKeys = true }
    private val restoreLock = Mutex()
    private val refreshLock = Mutex()
    private val current = MutableStateFlow<AccountGenres?>(null)

    val changes: Flow<Unit> = current.map {}

    fun genres(
        libraries: List<AfinityCollection>,
        kinds: Set<SearchGenreKind>,
    ): List<GenreCount> =
        libraries
            .flatMap { library ->
                library.type
                    .genreKinds()
                    .filter { it in kinds }
                    .flatMap { kind ->
                        genresOfSource(libraryId(library, kind)).mergeSpellings { it.max() }
                    }
            }
            .mergeSpellings { it.sum() }
            .sortedWith(biggestFirst)

    fun audiobookshelfGenres(scope: AbsGenreScope): List<GenreCount> =
        genresOfSource(audiobookshelfId(scope))

    suspend fun restore() {
        val account = currentAccount() ?: return
        restoreLock.withLock {
            if (current.value?.account == account) return
            val saved = readSaved(account) ?: SavedSources()
            if (currentAccount() == account) current.value = AccountGenres(account, saved)
        }
    }

    suspend fun refreshLibraries(libraries: List<AfinityCollection>, maxAge: Duration) {
        val sources = libraries.flatMap { library ->
            library.type.genreKinds().map { kind ->
                Source(libraryId(library, kind)) {
                    mediaRepository.getGenreCountsResult(
                        parentId = library.id,
                        includeItemTypes = listOf(kind.itemType),
                    )
                }
            }
        }
        refresh(sources, maxAge)
    }

    suspend fun refreshAudiobookshelf(scope: AbsGenreScope, maxAge: Duration) {
        val source =
            Source(audiobookshelfId(scope)) {
                audiobookshelfCounts(scope.libraryIds)?.let { Result.success(it) }
                    ?: audiobookshelfNames(scope.libraryIds)
            }
        refresh(listOf(source), maxAge)
    }

    private suspend fun audiobookshelfCounts(libraryIds: List<String>): List<GenreCount>? {
        val genres = coroutineScope {
            libraryIds
                .map { id ->
                    async {
                        audiobookshelfRepository.getLibraryStats(id).getOrNull()?.genresWithCount
                    }
                }
                .awaitAll()
        }
        if (genres.any { it == null }) return null
        return genres
            .filterNotNull()
            .flatten()
            .filterNot { it.genre.isNullOrBlank() }
            .groupBy { it.genre.orEmpty() }
            .map { (name, counts) -> GenreCount(name, counts.sumOf { it.count }) }
            .sortedWith(biggestFirst)
            .ifEmpty { null }
    }

    private suspend fun audiobookshelfNames(libraryIds: List<String>): Result<List<GenreCount>> =
        audiobookshelfRepository.getGenres(libraryIds).mapCatching { names ->
            check(names.isNotEmpty()) { "No Audiobookshelf genres returned" }
            names.map { GenreCount(it) }
        }

    private suspend fun refresh(sources: List<Source>, maxAge: Duration) {
        restore()
        refreshLock.withLock {
            val before = current.value?.takeIf { it.account == currentAccount() } ?: return
            val now = System.currentTimeMillis()
            val stale = sources.filterNot { source ->
                val fetchedAt = before.saved.sources[source.id]?.fetchedAt ?: return@filterNot false
                now - fetchedAt in 0 until maxAge.inWholeMilliseconds
            }
            if (stale.isEmpty()) return

            val fetched = coroutineScope {
                stale.map { source -> async { source.id to source.fetch() } }.awaitAll()
            }
            val fresh =
                fetched
                    .mapNotNull { (id, result) ->
                        result
                            .onFailure { Timber.w(it, "Failed to load search genres") }
                            .getOrNull()
                            ?.let { id to SavedGenres(now, it) }
                    }
                    .toMap()
            if (fresh.isEmpty() || currentAccount() != before.account) return

            val saved = SavedSources(before.saved.sources + fresh)
            current.value = AccountGenres(before.account, saved)
            writeSaved(before.account, saved)
        }
    }

    private fun List<GenreCount>.mergeSpellings(
        combine: (List<Int>) -> Int,
    ): List<GenreCount> = groupBy {
        it.name.spellingKey()
    }
        .map { (_, spellings) ->
            GenreCount(
                name = spellings.map { it.name }.minWith(plainestName),
                titles = combine(spellings.map { it.titles }),
            )
        }

    private fun String.spellingKey(): String =
        lowercase().replace(punctuation, " ").trim().ifEmpty { this }

    private fun genresOfSource(id: String): List<GenreCount> =
        current.value
            ?.takeIf { it.account == currentAccount() }
            ?.saved
            ?.sources
            ?.get(id)
            ?.genres
            .orEmpty()

    private fun currentAccount(): String? =
        sessionManager.currentSession.value?.let { "${it.serverId}_${it.userId}" }

    private suspend fun readSaved(account: String): SavedSources? =
        try {
            homeCache.getRaw(cacheKey(account))?.let {
                json.decodeFromString(SavedSources.serializer(), it)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Ignoring unreadable saved search genres")
            null
        }

    private suspend fun writeSaved(account: String, saved: SavedSources) {
        try {
            homeCache.putRaw(
                cacheKey(account),
                json.encodeToString(SavedSources.serializer(), saved),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to save search genres")
        }
    }

    private fun cacheKey(account: String) = "search_genres_$account"

    private fun libraryId(library: AfinityCollection, kind: SearchGenreKind) =
        "${library.id}_${kind.name}"

    private fun audiobookshelfId(scope: AbsGenreScope) = "abs_counts_${scope.key}"

    private fun CollectionType.genreKinds(): List<SearchGenreKind> =
        when (this) {
            CollectionType.Movies -> listOf(SearchGenreKind.MOVIES)
            CollectionType.TvShows -> listOf(SearchGenreKind.SHOWS)
            CollectionType.Books -> listOf(SearchGenreKind.BOOKS)
            CollectionType.MusicVideos -> listOf(SearchGenreKind.MUSIC_VIDEOS)
            CollectionType.Mixed,
            CollectionType.Unknown -> listOf(SearchGenreKind.MOVIES, SearchGenreKind.SHOWS)
            else -> emptyList()
        }
}
