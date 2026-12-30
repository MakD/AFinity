package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AbsServerYear(
    @SerialName("numListeningSessions") val listeningSessions: Int = 0,
    @SerialName("totalListeningTime") val listenedSeconds: Double = 0.0,
    @SerialName("numBooksAdded") val booksAdded: Int = 0,
    @SerialName("numAuthorsAdded") val authorsAdded: Int = 0,
    @SerialName("totalBooksAddedDuration") val addedSeconds: Double = 0.0,
    @SerialName("totalBooksAddedSize") val addedBytes: Double = 0.0,
    @SerialName("numBooks") val books: Int = 0,
    @SerialName("totalBooksDuration") val totalSeconds: Double = 0.0,
    @SerialName("totalBooksSize") val totalBytes: Double = 0.0,
    @SerialName("topAuthors") val topAuthors: List<AbsYearAuthor> = emptyList(),
    @SerialName("topNarrators") val topNarrators: List<AbsYearNarrator> = emptyList(),
    @SerialName("topGenres") val topGenres: List<AbsYearGenre> = emptyList(),
)
