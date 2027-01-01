package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val ABS_MEDIA_TYPE_BOOK = "book"
const val ABS_MEDIA_TYPE_PODCAST = "podcast"

data class AbsMatchRules(
    val providerName: String,
    val replacesDetails: Boolean,
    val skipsAsin: Boolean,
    val skipsIsbn: Boolean,
)

data class AbsLibraryFormOptions(
    val providers: AbsSearchProviders,
    val isWatcherDisabled: Boolean,
    val timeZone: String?,
)

data class AbsGeneralSettings(
    val settings: ServerSettings,
    val coverProviders: List<AbsSearchProvider>,
)

data class AbsCreatedLibrary(val libraryId: String, val isScheduleMissing: Boolean)

@Serializable
data class AbsServerDirectory(
    @SerialName("path") val path: String,
    @SerialName("dirname") val dirname: String = "",
)

@Serializable
data class AbsServerDirectoriesResponse(
    @SerialName("directories") val directories: List<AbsServerDirectory> = emptyList(),
)

@Serializable
data class AbsLibraryOrderEntry(
    @SerialName("id") val id: String,
    @SerialName("newOrder") val newOrder: Int,
)

@Serializable
data class AbsSearchProvider(
    @SerialName("value") val value: String,
    @SerialName("text") val text: String,
)

@Serializable
data class AbsSearchProviders(
    @SerialName("books") val books: List<AbsSearchProvider> = emptyList(),
    @SerialName("booksCovers") val bookCovers: List<AbsSearchProvider> = emptyList(),
    @SerialName("podcasts") val podcasts: List<AbsSearchProvider> = emptyList(),
)

@Serializable
data class AbsSearchProvidersResponse(
    @SerialName("providers") val providers: AbsSearchProviders = AbsSearchProviders(),
)
