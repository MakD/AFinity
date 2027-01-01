package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private val WHITESPACE = Regex("\\s+")
private val NOT_ALLOWED_IN_SLUG = Regex("[^a-z0-9-]")

@Serializable
data class AbsRssFeed(
    @SerialName("id") val id: String,
    @SerialName("entityType") val entityType: String = "",
    @SerialName("entityId") val entityId: String = "",
    @SerialName("entityUpdatedAt") val entityUpdatedAt: Long? = null,
    @SerialName("coverPath") val coverPath: String? = null,
    @SerialName("feedUrl") val feedPath: String = "",
    @SerialName("meta") val meta: AbsRssFeedMeta = AbsRssFeedMeta(),
    @SerialName("episodes") val episodes: List<AbsRssFeedEpisode> = emptyList(),
) {
    val slug: String
        get() = feedPath.substringAfterLast('/')

    val kind: AbsFeedKind?
        get() = AbsFeedKind.entries.firstOrNull { it.entityType == entityType }

    override fun toString(): String = "AbsRssFeed(id=$id, entityType=$entityType)"
}

@Serializable
data class AbsRssFeedMeta(
    @SerialName("title") val title: String? = null,
    @SerialName("preventIndexing") val isHidden: Boolean = false,
    @SerialName("ownerName") val ownerName: String? = null,
    @SerialName("ownerEmail") val ownerEmail: String? = null,
) {
    override fun toString(): String = "AbsRssFeedMeta(isHidden=$isHidden)"
}

@Serializable
data class AbsRssFeedEpisode(
    @SerialName("id") val id: String? = null,
    @SerialName("title") val title: String? = null,
)

@Serializable
data class AbsRssFeedsResponse(@SerialName("feeds") val feeds: List<AbsRssFeed> = emptyList())

@Serializable data class AbsRssFeedResponse(@SerialName("feed") val feed: AbsRssFeed)

@Serializable
data class AbsSeriesFeedResponse(@SerialName("rssFeed") val rssFeed: AbsRssFeed? = null)

enum class AbsFeedKind(val path: String, val entityType: String) {
    ITEM("item", "libraryItem"),
    SERIES("series", "series"),
    COLLECTION("collection", "collection"),
}

data class AbsFeedTarget(val kind: AbsFeedKind, val id: String)

data class AbsNewRssFeed(
    val serverAddress: String,
    val slug: String,
    val isHidden: Boolean,
    val ownerName: String,
    val ownerEmail: String,
) {
    override fun toString(): String = "AbsNewRssFeed(isHidden=$isHidden)"
}

fun absFeedPath(slug: String): String = "/feed/$slug"

fun String.toFeedSlug(): String =
    trim().lowercase().replace(WHITESPACE, "-").replace(NOT_ALLOWED_IN_SLUG, "")
