package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class AbsSession(
    @SerialName("id") val id: String,
    @SerialName("userId") val userId: String? = null,
    @SerialName("libraryItemId") val libraryItemId: String? = null,
    @SerialName("episodeId") val episodeId: String? = null,
    @SerialName("mediaMetadata") val mediaMetadata: MediaMetadataCompact? = null,
    @SerialName("displayTitle") val displayTitle: String? = null,
    @SerialName("displayAuthor") val displayAuthor: String? = null,
    @SerialName("duration") val duration: Double? = null,
    @SerialName("startTime") val startTime: Double? = null,
    @SerialName("currentTime") val currentTime: Double? = null,
    @SerialName("timeListening") val timeListening: Double? = null,
    @SerialName("playMethod") val playMethod: Int? = null,
    @SerialName("mediaPlayer") val mediaPlayer: String? = null,
    @SerialName("deviceInfo") val deviceInfo: AbsSessionDevice? = null,
    @SerialName("user") val user: AbsSessionUser? = null,
    @SerialName("startedAt") val startedAt: Long? = null,
    @SerialName("updatedAt") val updatedAt: Long? = null,
    @Transient val isListening: Boolean = false,
) {
    val isSharedLink: Boolean
        get() = mediaPlayer == SHARED_LINK_PLAYER

    companion object {
        private const val SHARED_LINK_PLAYER = "web-share"
    }
}

@Serializable
data class AbsSessionUser(
    @SerialName("id") val id: String? = null,
    @SerialName("username") val username: String? = null,
)

@Serializable
data class AbsSessionDevice(
    @SerialName("clientName") val clientName: String? = null,
    @SerialName("clientVersion") val clientVersion: String? = null,
    @SerialName("deviceName") val deviceName: String? = null,
    @SerialName("ipAddress") val ipAddress: String? = null,
)

@Serializable
data class AbsOpenSessionsResponse(
    @SerialName("sessions") val sessions: List<AbsSession> = emptyList(),
    @SerialName("shareSessions") val shareSessions: List<AbsSession> = emptyList(),
)

@Serializable
data class AbsSessionsPage(
    @SerialName("total") val total: Int = 0,
    @SerialName("numPages") val numPages: Int = 0,
    @SerialName("sessions") val sessions: List<AbsSession> = emptyList(),
)

@Serializable
data class AbsDeleteSessionsRequest(@SerialName("sessions") val sessions: List<String>)

enum class AbsSessionSort(val key: String) {
    LAST_UPDATE("updatedAt"),
    TITLE("displayTitle"),
    TIME_LISTENED("timeListening"),
    POSITION("currentTime"),
    PLAY_METHOD("playMethod"),
}

data class AbsSessionQuery(
    val userId: String? = null,
    val sort: AbsSessionSort = AbsSessionSort.LAST_UPDATE,
    val descending: Boolean = true,
)
