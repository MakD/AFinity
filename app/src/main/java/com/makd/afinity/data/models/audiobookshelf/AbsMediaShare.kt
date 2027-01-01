package com.makd.afinity.data.models.audiobookshelf

import java.security.SecureRandom
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

private const val SLUG_LENGTH = 10
private const val SLUG_LETTERS = "abcdefghijklmnopqrstuvwxyz0123456789"
private const val MEDIA_TYPE_BOOK = "book"
private const val NEVER_ENDS = 0L

@Serializable
data class AbsMediaShare(
    @SerialName("id") val id: String,
    @SerialName("mediaItemId") val mediaId: String = "",
    @SerialName("slug") val slug: String = "",
    @SerialName("expiresAt") val expiresAt: JsonPrimitive? = null,
    @SerialName("isDownloadable") val isDownloadable: Boolean = false,
) {
    val endsAt: Long?
        get() {
            val value = expiresAt?.contentOrNull ?: return null
            return value.toLongOrNull()?.takeIf { it > 0 }
                ?: try {
                    Instant.parse(value).toEpochMilli()
                } catch (_: DateTimeParseException) {
                    null
                }
        }

    override fun toString(): String = "AbsMediaShare(id=$id)"
}

data class AbsItemShare(val mediaId: String, val share: AbsMediaShare?)

enum class AbsShareUnit(val length: Duration) {
    MINUTES(1.minutes),
    HOURS(1.hours),
    DAYS(1.days),
}

data class AbsNewMediaShare(
    val mediaId: String,
    val slug: String,
    val endsAt: Long?,
    val isDownloadable: Boolean,
) {
    fun toRequest(): JsonObject = buildJsonObject {
        put("slug", slug)
        put("expiresAt", endsAt ?: NEVER_ENDS)
        put("mediaItemType", MEDIA_TYPE_BOOK)
        put("mediaItemId", mediaId)
        put("isDownloadable", isDownloadable)
    }

    override fun toString(): String = "AbsNewMediaShare(mediaId=$mediaId)"
}

fun absSharePath(slug: String): String = "/share/$slug"

fun newShareSlug(random: SecureRandom = SecureRandom()): String =
    buildString(SLUG_LENGTH) {
        repeat(SLUG_LENGTH) { append(SLUG_LETTERS[random.nextInt(SLUG_LETTERS.length)]) }
    }

fun shareEnd(now: Long, amount: Int, unit: AbsShareUnit): Long? =
    if (amount <= 0) null else now + (unit.length * amount).inWholeMilliseconds
