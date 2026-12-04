package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AbsYearStats(
    @SerialName("totalListeningSessions") val totalListeningSessions: Int = 0,
    @SerialName("totalListeningTime") val totalListeningTime: Double = 0.0,
    @SerialName("totalBookListeningTime") val totalBookListeningTime: Double? = null,
    @SerialName("totalPodcastListeningTime") val totalPodcastListeningTime: Double? = null,
    @SerialName("topAuthors") val topAuthors: List<AbsYearAuthor>? = null,
    @SerialName("topGenres") val topGenres: List<AbsYearGenre>? = null,
    @SerialName("mostListenedNarrator") val mostListenedNarrator: AbsYearNarrator? = null,
    @SerialName("mostListenedMonth") val mostListenedMonth: AbsYearMonth? = null,
    @SerialName("numBooksFinished") val numBooksFinished: Int = 0,
    @SerialName("numBooksListened") val numBooksListened: Int = 0,
    @SerialName("longestAudiobookFinished")
    val longestAudiobookFinished: AbsYearLongestBook? = null,
    @SerialName("booksWithCovers") val booksWithCovers: List<String> = emptyList(),
    @SerialName("finishedBooksWithCovers") val finishedBooksWithCovers: List<String> = emptyList(),
)

@Serializable
data class AbsYearAuthor(
    @SerialName("name") val name: String,
    @SerialName("time") val time: Double = 0.0,
)

@Serializable
data class AbsYearGenre(
    @SerialName("genre") val genre: String,
    @SerialName("time") val time: Double = 0.0,
)

@Serializable
data class AbsYearNarrator(
    @SerialName("name") val name: String,
    @SerialName("time") val time: Double = 0.0,
)

@Serializable
data class AbsYearMonth(
    @SerialName("month") val month: Int,
    @SerialName("time") val time: Double = 0.0,
)

@Serializable
data class AbsYearLongestBook(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String? = null,
    @SerialName("duration") val duration: Double = 0.0,
    @SerialName("finishedAt") val finishedAt: String? = null,
)
