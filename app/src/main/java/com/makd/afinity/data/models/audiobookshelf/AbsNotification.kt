package com.makd.afinity.data.models.audiobookshelf

import com.makd.afinity.util.extractHost
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val ABS_TEST_EVENT = "onTest"
const val ABS_DEFAULT_FAILED_TRIES = 5
const val ABS_DEFAULT_NOTIFICATION_QUEUE = 20

private const val SCHEME_SEPARATOR = "://"

@Serializable
data class AbsNotification(
    @SerialName("id") val id: String,
    @SerialName("eventName") val eventName: String = "",
    @SerialName("urls") val addresses: List<String> = emptyList(),
    @SerialName("titleTemplate") val title: String = "",
    @SerialName("bodyTemplate") val body: String = "",
    @SerialName("enabled") val isEnabled: Boolean = false,
    @SerialName("lastFiredAt") val lastFiredAt: Long? = null,
    @SerialName("lastAttemptFailed") val lastAttemptFailed: Boolean = false,
    @SerialName("numConsecutiveFailedAttempts") val failedTries: Int = 0,
) {
    val isTest: Boolean
        get() = eventName == ABS_TEST_EVENT

    val services: List<String>
        get() = addresses.map(::appriseServiceName).filter { it.isNotEmpty() }.distinct()

    fun toDraft(): AbsNotificationDraft =
        AbsNotificationDraft(
            eventName = eventName,
            addresses = addresses,
            title = title,
            body = body,
            isEnabled = isEnabled,
        )

    override fun toString(): String = "AbsNotification(id=$id, eventName=$eventName)"
}

data class AbsNotificationDraft(
    val eventName: String,
    val addresses: List<String>,
    val title: String,
    val body: String,
    val isEnabled: Boolean,
) {
    override fun toString(): String = "AbsNotificationDraft(eventName=$eventName)"
}

@Serializable
data class AbsNotificationSettings(
    @SerialName("appriseApiUrl") val appriseAddress: String? = null,
    @SerialName("notifications") val notifications: List<AbsNotification> = emptyList(),
    @SerialName("maxFailedAttempts")
    private val failedTriesLimit: Double = ABS_DEFAULT_FAILED_TRIES.toDouble(),
    @SerialName("maxNotificationQueue")
    private val queueLimit: Double = ABS_DEFAULT_NOTIFICATION_QUEUE.toDouble(),
) {
    val maxFailedTries: Int
        get() = failedTriesLimit.toInt()

    val maxQueue: Int
        get() = queueLimit.toInt()

    val isReady: Boolean
        get() = !appriseAddress.isNullOrBlank()

    fun toLimits(): AbsNotificationLimits =
        AbsNotificationLimits(appriseAddress.orEmpty(), maxFailedTries, maxQueue)

    override fun toString(): String =
        "AbsNotificationSettings(notifications=$notifications, isReady=$isReady)"
}

data class AbsNotificationLimits(
    val appriseAddress: String,
    val maxFailedTries: Int,
    val maxQueue: Int,
) {
    override fun toString(): String =
        "AbsNotificationLimits(maxFailedTries=$maxFailedTries, maxQueue=$maxQueue)"
}

@Serializable
data class AbsNotificationEvent(
    @SerialName("name") val name: String,
    @SerialName("description") val description: String = "",
    @SerialName("variables") val variables: List<String> = emptyList(),
    @SerialName("defaults") val defaults: AbsNotificationText = AbsNotificationText(),
)

@Serializable
data class AbsNotificationText(
    @SerialName("title") val title: String = "",
    @SerialName("body") val body: String = "",
)

@Serializable
data class AbsNotificationData(
    @SerialName("events") val events: List<AbsNotificationEvent> = emptyList(),
)

@Serializable
data class AbsNotificationsResponse(
    @SerialName("data") val data: AbsNotificationData = AbsNotificationData(),
    @SerialName("settings") val settings: AbsNotificationSettings = AbsNotificationSettings(),
)

enum class AbsTestResult {
    SENT,
    REFUSED,
    WAITING,
}

fun appriseServiceName(address: String): String {
    val scheme = address.trim().substringBefore(SCHEME_SEPARATOR, "").lowercase()
    return if (scheme == "http" || scheme == "https") extractHost(address) else scheme
}
