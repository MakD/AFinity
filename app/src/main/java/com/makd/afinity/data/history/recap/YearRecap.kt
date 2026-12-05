package com.makd.afinity.data.history.recap

data class YearRecap(
    val year: Int,
    val memorySince: Long?,
    val movieMs: Long,
    val showMs: Long,
    val musicMs: Long,
    val episodes: Int,
    val movies: Int,
    val songs: Int,
    val topShows: List<RecapShow>,
    val topMovies: List<RecapTitle>,
    val topArtist: RecapArtist?,
    val topSongs: List<RecapSong>,
    val topGenres: List<RecapGenre>,
    val decades: List<RecapDecade>,
    val averageYear: Int?,
    val oldest: RecapTitle?,
    val fromThisYear: Int,
    val forgotten: List<RecapSong>,
    val finished: RecapFinished?,
    val face: RecapFace?,
    val requests: RecapRequests?,
    val audiobooks: RecapAudiobooks?,
) {
    val jellyfinMs: Long
        get() = movieMs + showMs + musicMs
}

data class RecapShow(val seriesId: String, val name: String, val episodes: Int)

data class RecapTitle(
    val itemId: String,
    val name: String,
    val imageTag: String?,
    val plays: Int,
    val year: Int?,
)

data class RecapSong(
    val itemId: String,
    val name: String,
    val artist: String?,
    val albumId: String?,
    val imageTag: String?,
    val plays: Int,
    val lastPlayedAt: Long,
)

data class RecapArtist(
    val name: String,
    val plays: Int,
    val songs: Int,
    val albumIds: List<String>,
)

data class RecapGenre(val name: String, val titles: Int, val coverIds: List<String>)

data class RecapDecade(val startYear: Int, val count: Int)

data class RecapFinished(val ended: List<RecapShow>, val caughtUp: Int)

data class RecapPerson(val id: String, val name: String, val imageTag: String?, val titles: Int)

data class RecapFace(
    val top: RecapPerson,
    val titleIds: List<String>,
    val others: List<RecapPerson>,
)

data class RecapRequests(
    val total: Int,
    val arrived: Int,
    val onTheWay: Int,
    val fastestMs: Long?,
    val arrivedItemIds: List<String>,
)

data class RecapAudiobooks(
    val bookMs: Long,
    val podcastMs: Long,
    val topAuthor: String?,
    val booksListened: Int,
    val booksFinished: Int,
    val coverIds: List<String>,
)
