package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityUserDataOwner
import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.LibraryFeature
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.LibraryLanguageOption
import com.makd.afinity.data.models.media.PersonRoleFilter
import com.makd.afinity.data.models.media.VideoTypeFilter
import com.makd.afinity.data.models.media.toItemFilterCriteria
import com.makd.afinity.data.models.music.AfinityPlaylist
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.ui.player.toLocalizedLanguageName
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber

data class ItemFacts(
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val officialRating: String? = null,
    val year: Int? = null,
    val status: String? = null,
)

data class MediaTypeFacts(
    val items: Map<UUID, ItemFacts> = emptyMap(),
    val features: Map<LibraryFeature, Set<UUID>> = emptyMap(),
    val videoTypes: Map<VideoTypeFilter, Set<UUID>> = emptyMap(),
    val roles: Map<PersonRoleFilter, Set<UUID>> = emptyMap(),
    val audio: Map<String, Set<UUID>> = emptyMap(),
    val subtitles: Map<String, Set<UUID>> = emptyMap(),
    val audioLanguages: List<LibraryLanguageOption> = emptyList(),
    val subtitleLanguages: List<LibraryLanguageOption> = emptyList(),
    val loaded: Set<FactTask> = emptySet(),
) {
    fun of(item: Any): ItemFacts? {
        val known = serverIdsOf(item).mapNotNull { items[it] }
        if (known.size < 2) return known.firstOrNull()
        return known
            .first()
            .copy(
                genres = known.flatMap { it.genres }.distinct(),
                tags = known.flatMap { it.tags }.distinct(),
                studios = known.flatMap { it.studios }.distinct(),
            )
    }

    fun matches(item: Any, filters: LibraryFilters): Boolean {
        val ids = serverIdsOf(item)
        fun <K> Map<K, Set<UUID>>.has(key: K): Boolean {
            val matching = this[key] ?: return false
            return ids.any { it in matching }
        }
        val known = if (filters.tags.isEmpty() && filters.studios.isEmpty()) null else of(item)
        return (filters.tags.isEmpty() || known?.tags.orEmpty().any { it in filters.tags }) &&
            (filters.studios.isEmpty() || known?.studios.orEmpty().any { it in filters.studios }) &&
            filters.features.all { features.has(it) } &&
            (filters.roles.isEmpty() || filters.roles.any { roles.has(it) }) &&
            VideoTypeGroups.all { group ->
                val wanted = filters.videoTypes intersect group
                wanted.isEmpty() || wanted.any { videoTypes.has(it) }
            } &&
            (filters.audioLanguages.isEmpty() || filters.audioLanguages.any { audio.has(it) }) &&
            (filters.subtitleLanguages.isEmpty() ||
                filters.subtitleLanguages.any { subtitles.has(it) })
    }
}

sealed interface FactTask {
    data object Details : FactTask

    data object Streams : FactTask

    data object ShowLanguages : FactTask

    data class Feature(val feature: LibraryFeature) : FactTask

    data class Video(val type: VideoTypeFilter) : FactTask

    data class Audio(val code: String) : FactTask

    data class Subtitles(val code: String) : FactTask

    data class Role(val role: PersonRoleFilter) : FactTask
}

private val StreamVideoTypes = setOf(VideoTypeFilter.HD, VideoTypeFilter.UHD_4K, VideoTypeFilter.SD)

private val MediaTypeChip.holdsEpisodes: Boolean
    get() = this == MediaTypeChip.SHOWS || this == MediaTypeChip.SEASONS

private val MediaTypeChip.readsStreams: Boolean
    get() = filters?.languages == true && !holdsEpisodes

internal fun MediaTypeChip.taskFor(feature: LibraryFeature): FactTask =
    if (readsStreams && feature == LibraryFeature.SUBTITLES) FactTask.Streams
    else FactTask.Feature(feature)

internal fun MediaTypeChip.taskFor(videoType: VideoTypeFilter): FactTask =
    if (readsStreams && videoType in StreamVideoTypes) FactTask.Streams
    else FactTask.Video(videoType)

internal fun LibraryFilters.factTasks(type: MediaTypeChip): Set<FactTask> = buildSet {
    if (
        tags.isNotEmpty() ||
            studios.isNotEmpty() ||
            (type.asksServerForGenres && genres.isNotEmpty()) ||
            (type.asksServerForRatings && officialRatings.isNotEmpty()) ||
            (type.asksServerForYears && years.isNotEmpty())
    ) {
        add(FactTask.Details)
    }
    features.mapTo(this) { type.taskFor(it) }
    videoTypes.mapTo(this) { type.taskFor(it) }
    roles.mapTo(this) { FactTask.Role(it) }
    if (type.readsStreams) {
        if (audioLanguages.isNotEmpty() || subtitleLanguages.isNotEmpty()) add(FactTask.Streams)
    } else {
        audioLanguages.mapTo(this) { FactTask.Audio(it) }
        subtitleLanguages.mapTo(this) { FactTask.Subtitles(it) }
    }
}

internal val MediaTypeChip.sheetTasks: Set<FactTask>
    get() {
        val shown = filters ?: return emptySet()
        if (shown.roles)
            return PersonRoleFilter.entries.mapTo(LinkedHashSet()) { FactTask.Role(it) }
        return buildSet {
            add(FactTask.Details)
            if (shown.features) LibraryFeature.entries.mapTo(this) { taskFor(it) }
            if (shown.videoType) VideoTypeFilter.entries.mapTo(this) { taskFor(it) }
            if (shown.languages) {
                add(if (holdsEpisodes) FactTask.ShowLanguages else FactTask.Streams)
            }
        }
    }

private fun serverIdsOf(item: Any): List<UUID> =
    when (item) {
        is AfinityAudiobook -> item.parts.map { it.id }.ifEmpty { listOf(item.id) }
        is AfinityUserDataOwner -> listOf(item.id)
        is AfinityPlaylist -> listOf(item.id)
        is AfinityPersonDetail -> listOf(item.id)
        else -> emptyList()
    }

private val VideoTypeGroups =
    listOf(
        setOf(VideoTypeFilter.BLU_RAY, VideoTypeFilter.DVD),
        setOf(VideoTypeFilter.HD, VideoTypeFilter.UHD_4K, VideoTypeFilter.SD),
        setOf(VideoTypeFilter.THREE_D),
    )

data class MediaTypeFactsEntry(
    val facts: MediaTypeFacts = MediaTypeFacts(),
    val isLoading: Boolean = false,
    val failed: Set<FactTask> = emptySet(),
)

internal val LibraryFilters.needsServerFacts: Boolean
    get() =
        tags.isNotEmpty() ||
            studios.isNotEmpty() ||
            features.isNotEmpty() ||
            videoTypes.isNotEmpty() ||
            roles.isNotEmpty() ||
            audioLanguages.isNotEmpty() ||
            subtitleLanguages.isNotEmpty()

internal val MediaTypeChip.asksServerForGenres: Boolean
    get() =
        this == MediaTypeChip.EPISODES ||
            this == MediaTypeChip.TRACKS ||
            this == MediaTypeChip.PLAYLISTS

internal val MediaTypeChip.asksServerForRatings: Boolean
    get() = this == MediaTypeChip.EPISODES || this == MediaTypeChip.BOOKS

internal val MediaTypeChip.asksServerForYears: Boolean
    get() = this == MediaTypeChip.EPISODES

internal fun List<Any>.itemIds(): Set<UUID> = flatMapTo(HashSet()) { serverIdsOf(it) }

class MediaTypeFactsState(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val membership: ItemFilterCriteria,
) {
    private val _entries = MutableStateFlow<Map<MediaTypeChip, MediaTypeFactsEntry>>(emptyMap())
    val entries: StateFlow<Map<MediaTypeChip, MediaTypeFactsEntry>> = _entries.asStateFlow()

    private class Round(val ids: Set<UUID>) {
        val startedAt = TimeSource.Monotonic.markNow()
        val done = HashSet<FactTask>()
        val running = HashMap<FactTask, Job>()
    }

    private val rounds = mutableMapOf<MediaTypeChip, Round>()
    private val permits = Semaphore(MAX_PARALLEL_REQUESTS)

    fun loadFor(type: MediaTypeChip, ids: Set<UUID>, filters: LibraryFilters) =
        load(type, ids, filters.factTasks(type))

    fun loadForSheet(type: MediaTypeChip, ids: Set<UUID>, filters: LibraryFilters) =
        load(type, ids, type.sheetTasks + filters.factTasks(type))

    private fun load(type: MediaTypeChip, ids: Set<UUID>, wanted: Set<FactTask>) {
        if (wanted.isEmpty()) return
        val round = roundFor(type, ids)
        val missing = wanted.filter { it !in round.done && it !in round.running }
        if (missing.isEmpty()) return
        update(type) { it.copy(isLoading = true, failed = it.failed - missing.toSet()) }
        missing.forEach { task ->
            val job = scope.launch(start = CoroutineStart.LAZY) { run(type, round, task) }
            round.running[task] = job
            job.start()
        }
    }

    private fun roundFor(type: MediaTypeChip, ids: Set<UUID>): Round {
        val current = rounds[type]
        if (
            current != null &&
                current.startedAt.elapsedNow() < MaxAge &&
                current.ids.containsAll(ids)
        ) {
            return current
        }
        current?.running?.values?.toList()?.forEach { it.cancel() }
        return Round(ids).also { rounds[type] = it }
    }

    private suspend fun run(type: MediaTypeChip, round: Round, task: FactTask) {
        try {
            val change = permits.withPermit {
                withContext(Dispatchers.Default) { fetch(type, task) }
            }
            round.done += task
            round.running -= task
            update(type) {
                val facts = change(it.facts)
                it.copy(
                    facts = facts.copy(loaded = facts.loaded + task),
                    isLoading = round.running.isNotEmpty(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Failed to load $task for $type")
            round.running -= task
            update(type) {
                it.copy(isLoading = round.running.isNotEmpty(), failed = it.failed + task)
            }
        }
    }

    private fun update(type: MediaTypeChip, change: (MediaTypeFactsEntry) -> MediaTypeFactsEntry) {
        _entries.update { it + (type to change(it[type] ?: MediaTypeFactsEntry())) }
    }

    private suspend fun fetch(
        type: MediaTypeChip,
        task: FactTask,
    ): (MediaTypeFacts) -> MediaTypeFacts {
        val kinds = type.itemKinds
        return when (task) {
            FactTask.Details -> {
                val fields = buildList {
                    add(ItemFields.GENRES)
                    add(ItemFields.TAGS)
                    if (type.filters?.studios == true) add(ItemFields.STUDIOS)
                }
                val items = query(kinds, membership, fields).associate { it.id to it.toFacts() }
                ({ it.copy(items = items) })
            }
            FactTask.Streams -> {
                val streams =
                    query(kinds, membership, listOf(ItemFields.MEDIA_SOURCES)).streamFacts()
                ({
                    it.copy(
                        audio = streams.audio,
                        subtitles = streams.subtitles,
                        audioLanguages = streams.audioLanguages,
                        subtitleLanguages = streams.subtitleLanguages,
                        features = it.features + streams.features,
                        videoTypes = it.videoTypes + streams.videoTypes,
                    )
                })
            }
            FactTask.ShowLanguages -> {
                val languages = mediaRepository.getShowLanguagesResult().getOrThrow()
                ({
                    it.copy(
                        audioLanguages = languages.audioLanguages,
                        subtitleLanguages = languages.subtitleLanguages,
                    )
                })
            }
            is FactTask.Feature -> {
                val ids = idsMatching(kinds, LibraryFilters(features = setOf(task.feature)))
                ({ it.copy(features = it.features + (task.feature to ids)) })
            }
            is FactTask.Video -> {
                val ids = idsMatching(kinds, LibraryFilters(videoTypes = setOf(task.type)))
                ({ it.copy(videoTypes = it.videoTypes + (task.type to ids)) })
            }
            is FactTask.Audio -> {
                val ids = idsMatching(kinds, LibraryFilters(audioLanguages = setOf(task.code)))
                ({ it.copy(audio = it.audio + (task.code to ids)) })
            }
            is FactTask.Subtitles -> {
                val ids = idsMatching(kinds, LibraryFilters(subtitleLanguages = setOf(task.code)))
                ({ it.copy(subtitles = it.subtitles + (task.code to ids)) })
            }
            is FactTask.Role -> {
                val ids = mediaRepository.getFavoritePeopleIdsResult(task.role).getOrThrow()
                ({ it.copy(roles = it.roles + (task.role to ids)) })
            }
        }
    }

    private suspend fun idsMatching(kinds: List<String>, filters: LibraryFilters): Set<UUID> {
        val criteria =
            filters
                .toItemFilterCriteria()
                .copy(isFavorite = membership.isFavorite, isLiked = membership.isLiked)
        return query(kinds, criteria, emptyList()).mapTo(HashSet()) { it.id }
    }

    private suspend fun query(
        kinds: List<String>,
        criteria: ItemFilterCriteria,
        fields: List<ItemFields>,
    ): List<BaseItemDto> =
        mediaRepository
            .getItemsResult(
                includeItemTypes = kinds,
                criteria = criteria,
                fields = fields,
                enableImages = false,
                enableUserData = false,
            )
            .getOrThrow()
            .items

    private companion object {
        const val MAX_PARALLEL_REQUESTS = 4
        val MaxAge = 5.minutes
    }
}

private val MediaTypeChip.itemKinds: List<String>
    get() =
        when (this) {
            MediaTypeChip.BOXSETS -> listOf("BOX_SET")
            MediaTypeChip.MOVIES -> listOf("MOVIE")
            MediaTypeChip.SHOWS -> listOf("SERIES")
            MediaTypeChip.SEASONS -> listOf("SEASON")
            MediaTypeChip.EPISODES -> listOf("EPISODE")
            MediaTypeChip.BOOKS -> listOf("BOOK")
            MediaTypeChip.AUDIOBOOKS -> listOf("AUDIO_BOOK")
            MediaTypeChip.VIDEOS -> listOf("VIDEO", "MUSIC_VIDEO")
            MediaTypeChip.PHOTOS -> listOf("PHOTO", "PHOTO_ALBUM")
            MediaTypeChip.CHANNELS -> listOf("LIVE_TV_CHANNEL")
            MediaTypeChip.ALBUMS -> listOf("MUSIC_ALBUM")
            MediaTypeChip.ARTISTS -> listOf("MUSIC_ARTIST")
            MediaTypeChip.TRACKS -> listOf("AUDIO")
            MediaTypeChip.PLAYLISTS -> listOf("PLAYLIST")
            MediaTypeChip.PEOPLE,
            MediaTypeChip.NOT_IN_LIBRARY -> emptyList()
        }

private fun BaseItemDto.toFacts() =
    ItemFacts(
        genres = genres.orEmpty(),
        tags = tags.orEmpty(),
        studios = studios.orEmpty().mapNotNull { it.name?.ifBlank { null } },
        officialRating = officialRating,
        year = productionYear,
        status = status,
    )

private class LanguageUse(val name: String, val ids: MutableSet<UUID> = HashSet())

private fun List<BaseItemDto>.streamFacts(): MediaTypeFacts {
    val audio = HashMap<String, LanguageUse>()
    val subtitles = HashMap<String, LanguageUse>()
    val withSubtitles = HashSet<UUID>()
    val byQuality = StreamVideoTypes.associateWith { HashSet<UUID>() }
    for (item in this) {
        val streams = item.mediaSources.orEmpty().flatMap { it.mediaStreams.orEmpty() }
        for (stream in streams) {
            val uses =
                when (stream.type) {
                    MediaStreamType.AUDIO -> audio
                    MediaStreamType.SUBTITLE -> subtitles.also { withSubtitles += item.id }
                    else -> continue
                }
            val code = stream.language?.ifBlank { null } ?: continue
            uses.getOrPut(code) { LanguageUse(stream.languageName(code)) }.ids += item.id
        }
        streams.bestQuality()?.let { byQuality.getValue(it) += item.id }
    }
    return MediaTypeFacts(
        features = mapOf(LibraryFeature.SUBTITLES to withSubtitles),
        videoTypes = byQuality,
        audio = audio.mapValues { it.value.ids },
        subtitles = subtitles.mapValues { it.value.ids },
        audioLanguages = audio.toOptions(),
        subtitleLanguages = subtitles.toOptions(),
    )
}

private fun List<MediaStream>.bestQuality(): VideoTypeFilter? {
    val videos = filter { it.type == MediaStreamType.VIDEO }
    val width = videos.maxOfOrNull { it.width ?: 0 } ?: return null
    val height = videos.maxOf { it.height ?: 0 }
    return when {
        width >= UHD_WIDTH || height >= UHD_HEIGHT -> VideoTypeFilter.UHD_4K
        width >= HD_WIDTH -> VideoTypeFilter.HD
        width > 0 -> VideoTypeFilter.SD
        else -> null
    }
}

private const val HD_WIDTH = 1200
private const val UHD_WIDTH = 3800
private const val UHD_HEIGHT = 2100

private fun MediaStream.languageName(code: String): String =
    localizedLanguage?.ifBlank { null } ?: code.toLocalizedLanguageName() ?: code

private fun Map<String, LanguageUse>.toOptions(): List<LibraryLanguageOption> = map { (code, use) ->
    LibraryLanguageOption(name = use.name, code = code)
}
    .sortedBy { it.name.lowercase() }
