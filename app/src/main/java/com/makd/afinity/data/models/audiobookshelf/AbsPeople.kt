package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AbsAuthorsResponse(@SerialName("authors") val authors: List<Author> = emptyList())

@Serializable
data class AbsAuthorChangeResponse(
    @SerialName("author") val author: Author? = null,
    @SerialName("updated") val updated: Boolean = false,
    @SerialName("merged") val merged: Boolean = false,
)

@Serializable
data class AbsNarrator(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("numBooks") val numBooks: Int = 0,
)

@Serializable
data class AbsNarratorsResponse(
    @SerialName("narrators") val narrators: List<AbsNarrator> = emptyList(),
)

@Serializable data class AbsUpdatedResponse(@SerialName("updated") val updated: Int = 0)

@Serializable
data class AbsSeriesDetails(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("description") val description: String? = null,
)
