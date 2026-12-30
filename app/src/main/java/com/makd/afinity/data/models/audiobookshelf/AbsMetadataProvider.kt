package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val CUSTOM_PROVIDER_PREFIX = "custom-"

@Serializable
data class AbsMetadataProvider(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("url") val address: String = "",
    @SerialName("mediaType") val mediaType: String = ABS_MEDIA_TYPE_BOOK,
    @SerialName("authHeaderValue") val authorization: String? = null,
) {
    val searchKey: String
        get() = CUSTOM_PROVIDER_PREFIX + id

    val isForPodcasts: Boolean
        get() = mediaType == ABS_MEDIA_TYPE_PODCAST

    override fun toString(): String = "AbsMetadataProvider(id=$id)"
}

@Serializable
data class AbsMetadataProvidersResponse(
    @SerialName("providers") val providers: List<AbsMetadataProvider> = emptyList(),
)

data class AbsNewMetadataProvider(
    val name: String,
    val address: String,
    val authorization: String?,
) {
    override fun toString(): String = "AbsNewMetadataProvider(name=$name)"
}
