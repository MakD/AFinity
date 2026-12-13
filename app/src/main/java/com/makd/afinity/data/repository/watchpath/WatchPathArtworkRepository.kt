package com.makd.afinity.data.repository.watchpath

import androidx.core.net.toUri
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.watchpath.WatchPathNode
import com.makd.afinity.data.models.watchpath.WatchPathNodeType
import com.makd.afinity.data.network.TmdbApiService
import com.makd.afinity.data.repository.JellyseerrRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.data.repository.media.MediaRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

data class WatchPathArt(val posterUrl: String?, val backdropUrl: String?, val overview: String?)

@Singleton
class WatchPathArtworkRepository
@Inject
constructor(
    private val jellyseerrRepository: JellyseerrRepository,
    private val tmdbApiService: TmdbApiService,
    private val securePreferencesRepository: SecurePreferencesRepository,
    private val sessionManager: SessionManager,
    private val mediaRepository: MediaRepository,
) {
    private val details = ConcurrentHashMap<String, TitleArt>()
    private val portraits = ConcurrentHashMap<String, AfinityPersonImage>()
    private val portraitMisses: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun clear() {
        details.clear()
        portraits.clear()
        portraitMisses.clear()
    }

    suspend fun portraitsFor(actors: Collection<String>): Map<String, AfinityPersonImage> {
        val session =
            sessionManager.currentSession.value?.let { "${it.serverId}_${it.userId}" }
                ?: return emptyMap()
        val names =
            actors.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val wanted = names.filter {
            val key = portraitKey(session, it)
            !portraits.containsKey(key) && key !in portraitMisses
        }
        if (wanted.isNotEmpty()) {
            val apiKey = if (jellyseerrRepository.isAuthenticated.value) null else tmdbApiKey()
            coroutineScope {
                val permits = Semaphore(CONCURRENCY)
                wanted
                    .map { name ->
                        async {
                            permits.withPermit {
                                val key = portraitKey(session, name)
                                val found = findPortrait(name, apiKey)
                                if (found != null) portraits[key] = found else portraitMisses += key
                            }
                        }
                    }
                    .awaitAll()
            }
        }
        return names
            .mapNotNull { name ->
                portraits[portraitKey(session, name)]?.let { name.lowercase() to it }
            }
            .toMap()
    }

    private fun portraitKey(session: String, name: String) = "${session}_${name.lowercase()}"

    private suspend fun findPortrait(name: String, tmdbApiKey: String?): AfinityPersonImage? =
        try {
            mediaRepository.findPersonImage(name)
                ?: if (tmdbApiKey == null) seerrPortrait(name) else tmdbPortrait(name, tmdbApiKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to find a portrait for $name")
            null
        }

    private suspend fun seerrPortrait(name: String): AfinityPersonImage? {
        if (!jellyseerrRepository.isAuthenticated.value) return null
        val person =
            jellyseerrRepository.searchMedia(name).getOrNull()?.results.orEmpty().firstOrNull {
                it.mediaType == "person" &&
                    !it.profilePath.isNullOrBlank() &&
                    it.name.equals(name, ignoreCase = true)
            } ?: return null
        return AfinityPersonImage(uri = (PROFILE + person.profilePath).toUri(), blurHash = null)
    }

    private suspend fun tmdbPortrait(name: String, apiKey: String): AfinityPersonImage? {
        val person =
            tmdbApiService.searchPerson(name, apiKey).results.firstOrNull {
                !it.profile_path.isNullOrBlank() && it.name.equals(name, ignoreCase = true)
            } ?: return null
        return AfinityPersonImage(uri = (PROFILE + person.profile_path).toUri(), blurHash = null)
    }

    suspend fun artworkFor(nodes: List<WatchPathNode>): Map<String, WatchPathArt> {
        val titles = nodes.distinctBy { titleKey(it) }
        val wanted = titles.filterNot { details.containsKey(titleKey(it)) }
        if (wanted.isNotEmpty()) {
            val apiKey = if (jellyseerrRepository.isAuthenticated.value) null else tmdbApiKey()
            if (jellyseerrRepository.isAuthenticated.value || apiKey != null) {
                coroutineScope {
                    val permits = Semaphore(CONCURRENCY)
                    wanted
                        .map { node ->
                            async {
                                permits.withPermit {
                                    fetch(node, apiKey)?.let { details[titleKey(node)] = it }
                                }
                            }
                        }
                        .awaitAll()
                }
            }
        }
        return nodes
            .mapNotNull { node ->
                val title = details[titleKey(node)] ?: return@mapNotNull null
                val season = node.seasons?.singleOrNull()?.let { title.seasons[it] }
                node.key to
                    WatchPathArt(
                        posterUrl = (season?.posterPath ?: title.posterPath)?.let { POSTER + it },
                        backdropUrl = title.backdropPath?.let { BACKDROP + it },
                        overview =
                            season?.overview?.takeIf { it.isNotBlank() }
                                ?: title.overview?.takeIf { it.isNotBlank() },
                    )
            }
            .toMap()
    }

    private suspend fun fetch(node: WatchPathNode, tmdbApiKey: String?): TitleArt? =
        try {
            if (tmdbApiKey == null) fromSeerr(node) else fromTmdb(node, tmdbApiKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load watch path artwork for ${titleKey(node)}")
            null
        }

    private suspend fun fromSeerr(node: WatchPathNode): TitleArt? {
        val result =
            if (node.type == WatchPathNodeType.TV) jellyseerrRepository.getTvDetails(node.tmdb)
            else jellyseerrRepository.getMovieDetails(node.tmdb)
        val media = result.getOrNull() ?: return null
        return TitleArt(
            posterPath = media.posterPath,
            backdropPath = media.backdropPath,
            overview = media.overview,
            seasons =
                media.seasons
                    .orEmpty()
                    .mapNotNull { season ->
                        season.seasonNumber?.let {
                            it to SeasonArt(season.posterPath, season.overview)
                        }
                    }
                    .toMap(),
        )
    }

    private suspend fun fromTmdb(node: WatchPathNode, apiKey: String): TitleArt {
        val media =
            if (node.type == WatchPathNodeType.TV)
                tmdbApiService.getSeriesDetails(
                    node.tmdb.toString(),
                    apiKey,
                    appendToResponse = "",
                )
            else tmdbApiService.getMovieDetails(node.tmdb.toString(), apiKey, appendToResponse = "")
        return TitleArt(
            posterPath = media.posterPath,
            backdropPath = media.backdropPath,
            overview = media.overview,
            seasons =
                media.seasons
                    .mapNotNull { season ->
                        season.seasonNumber?.let {
                            it to SeasonArt(season.posterPath, season.overview)
                        }
                    }
                    .toMap(),
        )
    }

    private suspend fun tmdbApiKey(): String? {
        val session = sessionManager.currentSession.value ?: return null
        return securePreferencesRepository
            .getTmdbApiKey(session.serverId, session.userId.toString())
            ?.takeIf { it.isNotBlank() }
    }

    private fun titleKey(node: WatchPathNode): String =
        (if (node.type == WatchPathNodeType.TV) "tv:" else "movie:") + node.tmdb

    private data class SeasonArt(val posterPath: String?, val overview: String?)

    private data class TitleArt(
        val posterPath: String?,
        val backdropPath: String?,
        val overview: String?,
        val seasons: Map<Int, SeasonArt>,
    )

    private companion object {
        const val CONCURRENCY = 4
        const val POSTER = "https://image.tmdb.org/t/p/w342"
        const val BACKDROP = "https://image.tmdb.org/t/p/w1280"
        const val PROFILE = "https://image.tmdb.org/t/p/w185"
    }
}
