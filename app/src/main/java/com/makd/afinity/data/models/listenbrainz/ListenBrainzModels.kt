package com.makd.afinity.data.models.listenbrainz

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ListenBrainzRecording(
    @SerialName("recording_name") val name: String? = null,
    @SerialName("total_user_count") val listeners: Long? = null,
)

@Serializable data class ListenBrainzTokenStatus(val valid: Boolean = false)
