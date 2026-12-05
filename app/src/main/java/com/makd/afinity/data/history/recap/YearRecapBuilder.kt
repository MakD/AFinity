package com.makd.afinity.data.history.recap

object YearRecapBuilder {

    data class Played(
        val itemId: String,
        val type: String,
        val lastPlayedAt: Long,
        val playCount: Int,
        val runtimeTicks: Long,
    )

    data class Item(
        val itemId: String,
        val name: String?,
        val seriesId: String?,
        val seriesName: String?,
        val albumId: String?,
        val artistNames: List<String>,
        val genres: List<String>,
        val productionYear: Int?,
        val imageTag: String?,
    )

    data class Series(
        val seriesId: String,
        val name: String,
        val ended: Boolean,
        val fullyPlayed: Boolean,
    )

    data class Person(val id: String, val name: String, val imageTag: String?)

    data class Cast(val titleId: String, val actors: List<Person>)

    data class Request(
        val createdAt: Long,
        val addedAt: Long?,
        val mediaStatus: Int?,
        val jellyfinItemId: String?,
    )

    const val TYPE_MOVIE = "Movie"
    const val TYPE_EPISODE = "Episode"
    const val TYPE_AUDIO = "Audio"

    private const val TICKS_PER_MS = 10_000L
    private const val DAY_MS = 86_400_000L
    private const val FORGOTTEN_AFTER_DAYS = 120
    private const val FORGOTTEN_MIN_PLAYS = 3
    private const val FORGOTTEN_PLAY_WEIGHT = 20
    private const val STATUS_PARTIALLY_AVAILABLE = 4
    private const val STATUS_AVAILABLE = 5
    private const val STATUS_PENDING = 2
    private const val STATUS_PROCESSING = 3

    fun build(
        year: Int,
        now: Long,
        played: List<Played>,
        items: Map<String, Item>,
        series: List<Series>?,
        cast: List<Cast>?,
        requests: List<Request>?,
        audiobooks: RecapAudiobooks?,
    ): YearRecap {
        val movies = played.filter { it.type == TYPE_MOVIE }
        val episodes = played.filter { it.type == TYPE_EPISODE }
        val songs = played.filter { it.type == TYPE_AUDIO }

        val episodesBySeries =
            episodes
                .mapNotNull { p -> items[p.itemId]?.seriesId?.let { it to p } }
                .groupBy({ it.first }, { it.second })
        val seriesNames =
            episodes
                .mapNotNull { p -> items[p.itemId]?.let { it.seriesId to it.seriesName } }
                .filter { it.first != null && it.second != null }
                .associate { it.first!! to it.second!! }

        val topShows =
            episodesBySeries.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<Played>>> { it.value.size }
                        .thenByDescending { e -> e.value.maxOf { it.lastPlayedAt } },
                )
                .mapNotNull { e -> seriesNames[e.key]?.let { RecapShow(e.key, it, e.value.size) } }
                .take(5)

        val topMovies =
            movies
                .sortedWith(
                    compareByDescending<Played> { it.playCount }
                        .thenByDescending { it.lastPlayedAt },
                )
                .mapNotNull { it.toTitle(items) }
                .take(4)

        val songRows = songs.mapNotNull { it.toSong(items) }
        val topSongs =
            songRows
                .sortedWith(
                    compareByDescending<RecapSong> { it.plays }
                        .thenByDescending { it.lastPlayedAt },
                )
                .take(5)

        val topArtist = topArtist(songs, items)

        val titleGenres =
            movies.mapNotNull { items[it.itemId] } +
                songs.mapNotNull { items[it.itemId] } +
                episodesBySeries.values.mapNotNull { list ->
                    list.firstNotNullOfOrNull { items[it.itemId] }
                }
        val topGenres =
            titleGenres
                .flatMap { item -> item.genres.distinct().map { it to item } }
                .groupBy({ it.first }, { it.second })
                .entries
                .sortedByDescending { it.value.size }
                .take(4)
                .map { e ->
                    RecapGenre(
                        e.key,
                        e.value.size,
                        e.value.map { it.albumId ?: it.itemId }.distinct().take(5),
                    )
                }

        val yearTitles =
            movies.mapNotNull { p -> items[p.itemId]?.let { it to p } } +
                songs.mapNotNull { p -> items[p.itemId]?.let { it to p } } +
                episodesBySeries.values.mapNotNull { list ->
                    list.firstNotNullOfOrNull { p -> items[p.itemId]?.let { it to p } }
                }
        val years = yearTitles.mapNotNull { it.first.productionYear }
        val decades =
            years
                .groupingBy { (it / 10) * 10 }
                .eachCount()
                .toSortedMap()
                .map { RecapDecade(it.key, it.value) }
        val oldest =
            yearTitles
                .filter { it.first.productionYear != null }
                .minByOrNull { it.first.productionYear!! }
                ?.let { (item, p) ->
                    RecapTitle(
                        itemId = item.itemId,
                        name =
                            item.seriesName?.takeIf { p.type == TYPE_EPISODE }
                                ?: item.name
                                ?: return@let null,
                        imageTag = item.imageTag,
                        plays = p.playCount,
                        year = item.productionYear,
                    )
                }

        val forgottenCutoff = now - FORGOTTEN_AFTER_DAYS * DAY_MS
        val forgotten =
            songRows
                .filter { it.plays >= FORGOTTEN_MIN_PLAYS && it.lastPlayedAt < forgottenCutoff }
                .sortedByDescending {
                    (now - it.lastPlayedAt) / DAY_MS + FORGOTTEN_PLAY_WEIGHT * it.plays
                }
                .take(4)

        return YearRecap(
            year = year,
            memorySince = played.minOfOrNull { it.lastPlayedAt },
            movieMs = movies.sumOf { it.runtimeTicks } / TICKS_PER_MS,
            showMs = episodes.sumOf { it.runtimeTicks } / TICKS_PER_MS,
            musicMs = songs.sumOf { it.runtimeTicks } / TICKS_PER_MS,
            episodes = episodes.size,
            movies = movies.size,
            songs = songs.size,
            topShows = topShows,
            topMovies = topMovies,
            topArtist = topArtist,
            topSongs = topSongs,
            topGenres = topGenres,
            decades = decades,
            averageYear = if (years.isEmpty()) null else Math.round(years.average()).toInt(),
            oldest = oldest,
            fromThisYear = years.count { it == year },
            forgotten = forgotten,
            finished = series?.let { finished(it, episodesBySeries) },
            face = cast?.let { face(it, played, items, episodesBySeries) },
            requests = requests?.let { requests(it, year) },
            audiobooks = audiobooks,
        )
    }

    private fun Played.toTitle(items: Map<String, Item>): RecapTitle? {
        val item = items[itemId] ?: return null
        val name = item.name ?: return null
        return RecapTitle(itemId, name, item.imageTag, playCount, item.productionYear)
    }

    private fun Played.toSong(items: Map<String, Item>): RecapSong? {
        val item = items[itemId] ?: return null
        val name = item.name ?: return null
        return RecapSong(
            itemId = itemId,
            name = name,
            artist = item.artistNames.firstOrNull(),
            albumId = item.albumId,
            imageTag = item.imageTag,
            plays = playCount,
            lastPlayedAt = lastPlayedAt,
        )
    }

    private fun topArtist(songs: List<Played>, items: Map<String, Item>): RecapArtist? {
        val byArtist = HashMap<String, MutableList<Pair<Played, Item>>>()
        for (song in songs) {
            val item = items[song.itemId] ?: continue
            for (artist in item.artistNames.distinct()) {
                byArtist.getOrPut(artist) { mutableListOf() } += song to item
            }
        }
        val best =
            byArtist.entries.maxWithOrNull(
                compareBy<Map.Entry<String, MutableList<Pair<Played, Item>>>> { e ->
                        e.value.sumOf { it.first.playCount }
                    }
                    .thenBy { it.value.size },
            ) ?: return null
        return RecapArtist(
            name = best.key,
            plays = best.value.sumOf { it.first.playCount },
            songs = best.value.size,
            albumIds = best.value.mapNotNull { it.second.albumId }.distinct().take(4),
        )
    }

    private fun finished(
        series: List<Series>,
        episodesBySeries: Map<String, List<Played>>,
    ): RecapFinished {
        val watched = series.filter { it.fullyPlayed && episodesBySeries.containsKey(it.seriesId) }
        val ended =
            watched
                .filter { it.ended }
                .map { RecapShow(it.seriesId, it.name, episodesBySeries[it.seriesId]?.size ?: 0) }
                .sortedByDescending { it.episodes }
        return RecapFinished(ended = ended, caughtUp = watched.count { !it.ended })
    }

    private fun face(
        cast: List<Cast>,
        played: List<Played>,
        items: Map<String, Item>,
        episodesBySeries: Map<String, List<Played>>,
    ): RecapFace? {
        val msByTitle = HashMap<String, Long>()
        for (p in played) {
            val key =
                if (p.type == TYPE_EPISODE) items[p.itemId]?.seriesId ?: continue else p.itemId
            msByTitle[key] = (msByTitle[key] ?: 0L) + p.runtimeTicks / TICKS_PER_MS
        }
        val people = HashMap<String, Person>()
        val titlesByPerson = HashMap<String, MutableSet<String>>()
        for (entry in cast) {
            if (entry.titleId !in msByTitle && entry.titleId !in episodesBySeries) continue
            for (actor in entry.actors.distinctBy { it.id }) {
                people.putIfAbsent(actor.id, actor)
                titlesByPerson.getOrPut(actor.id) { linkedSetOf() } += entry.titleId
            }
        }
        val ranked =
            titlesByPerson.entries.sortedWith(
                compareByDescending<Map.Entry<String, MutableSet<String>>> { it.value.size }
                    .thenByDescending { e -> e.value.sumOf { msByTitle[it] ?: 0L } }
                    .thenBy { people[it.key]?.name.orEmpty() },
            )
        val top = ranked.firstOrNull() ?: return null
        if (top.value.size < 2) return null
        fun person(e: Map.Entry<String, MutableSet<String>>): RecapPerson {
            val p = people.getValue(e.key)
            return RecapPerson(p.id, p.name, p.imageTag, e.value.size)
        }
        return RecapFace(
            top = person(top),
            titleIds = top.value.sortedByDescending { msByTitle[it] ?: 0L },
            others = ranked.drop(1).take(3).map { person(it) },
        )
    }

    private fun requests(requests: List<Request>, year: Int): RecapRequests? {
        val inYear = requests.filter {
            java.time.Instant.ofEpochMilli(it.createdAt)
                .atZone(java.time.ZoneId.systemDefault())
                .year == year
        }
        if (inYear.isEmpty()) return null
        val arrived = inYear.filter {
            it.mediaStatus == STATUS_AVAILABLE || it.mediaStatus == STATUS_PARTIALLY_AVAILABLE
        }
        return RecapRequests(
            total = inYear.size,
            arrived = arrived.size,
            onTheWay =
                inYear.count {
                    it.mediaStatus == STATUS_PENDING || it.mediaStatus == STATUS_PROCESSING
                },
            fastestMs =
                arrived
                    .mapNotNull { r -> r.addedAt?.let { it - r.createdAt } }
                    .filter { it >= 0 }
                    .minOrNull(),
            arrivedItemIds =
                arrived
                    .sortedBy { it.addedAt ?: Long.MAX_VALUE }
                    .mapNotNull { it.jellyfinItemId }
                    .take(5),
        )
    }
}
