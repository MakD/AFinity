package com.makd.afinity.data.models.audiobookshelf

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val ROOT_USER_TYPE = "root"

@Serializable
data class AbsApiKeyUser(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String,
    @SerialName("type") val type: String? = null,
)

@Serializable
data class AbsApiKey(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("expiresAt") val expiresAt: String? = null,
    @SerialName("isActive") val isActive: Boolean = false,
    @SerialName("createdAt") val createdAt: String? = null,
    @SerialName("userId") val userId: String? = null,
    @SerialName("user") val user: AbsApiKeyUser? = null,
    @SerialName("apiKey") val secret: String? = null,
) {
    val expiry: Instant?
        get() = expiresAt?.toInstantOrNull()

    val created: Instant?
        get() = createdAt?.toInstantOrNull()

    val actsAsRoot: Boolean
        get() = user?.type == ROOT_USER_TYPE

    fun isExpired(now: Instant): Boolean = expiry?.isAfter(now) == false

    override fun toString(): String = "AbsApiKey(id=$id)"
}

@Serializable
data class AbsApiKeysResponse(@SerialName("apiKeys") val apiKeys: List<AbsApiKey> = emptyList())

@Serializable data class AbsApiKeyResponse(@SerialName("apiKey") val apiKey: AbsApiKey)

data class AbsNewApiKey(
    val name: String,
    val userId: String,
    val lastDay: LocalDate?,
    val isActive: Boolean,
)

private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(this) }.getOrNull()
