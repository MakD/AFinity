package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val ABS_DEFAULT_MAIL_PORT = 465

private const val USER_TYPE = "user"

enum class AbsEreaderAccess(val key: String) {
    ADMINS("adminOrUp"),
    USERS("userOrUp"),
    EVERYONE("guestOrUp"),
    SELECTED("specificUsers"),
}

@Serializable
data class AbsEreader(
    @SerialName("name") val name: String = "",
    @SerialName("email") val email: String = "",
    @SerialName("availabilityOption") val accessKey: String = AbsEreaderAccess.ADMINS.key,
    @SerialName("users") val userIds: List<String> = emptyList(),
) {
    val access: AbsEreaderAccess
        get() =
            AbsEreaderAccess.entries.firstOrNull { it.key == accessKey } ?: AbsEreaderAccess.ADMINS

    fun isUsableBy(userId: String, userType: String?, isAdmin: Boolean): Boolean =
        when (access) {
            AbsEreaderAccess.ADMINS -> isAdmin
            AbsEreaderAccess.USERS -> isAdmin || userType == USER_TYPE
            AbsEreaderAccess.EVERYONE -> true
            AbsEreaderAccess.SELECTED -> userId in userIds
        }

    fun belongsOnlyTo(userId: String): Boolean =
        access == AbsEreaderAccess.SELECTED && userIds == listOf(userId)

    override fun toString(): String = "AbsEreader(access=$access)"
}

fun List<AbsEreader>.withEreader(replacedName: String?, ereader: AbsEreader): List<AbsEreader> =
    if (any { it.name == replacedName }) map { if (it.name == replacedName) ereader else it }
    else this + ereader

fun List<AbsEreader>.isNameTaken(name: String, ownName: String?): Boolean =
    name != ownName && any { it.name == name }

@Serializable
data class AbsEreadersRequest(@SerialName("ereaderDevices") val ereaders: List<AbsEreader>)

@Serializable
data class AbsEreadersResponse(
    @SerialName("ereaderDevices") val ereaders: List<AbsEreader> = emptyList(),
)

@Serializable
data class AbsSendEbookRequest(
    @SerialName("libraryItemId") val itemId: String,
    @SerialName("deviceName") val ereaderName: String,
)

@Serializable
data class AbsEmailSettings(
    @SerialName("host") private val host: String? = null,
    @SerialName("port") private val port: Double = ABS_DEFAULT_MAIL_PORT.toDouble(),
    @SerialName("secure") private val isSecure: Boolean = true,
    @SerialName("rejectUnauthorized") private val refusesUntrusted: Boolean = true,
    @SerialName("user") private val username: String? = null,
    @SerialName("pass") private val password: String? = null,
    @SerialName("fromAddress") private val fromAddress: String? = null,
    @SerialName("testAddress") private val testAddress: String? = null,
    @SerialName("ereaderDevices") val ereaders: List<AbsEreader> = emptyList(),
) {
    val mailServer: AbsMailServer
        get() =
            AbsMailServer(
                host = host.orEmpty(),
                port = port.toInt(),
                isSecure = isSecure,
                refusesUntrusted = refusesUntrusted,
                username = username.orEmpty(),
                password = password.orEmpty(),
                fromAddress = fromAddress.orEmpty(),
                testAddress = testAddress.orEmpty(),
            )

    override fun toString(): String = "AbsEmailSettings(ereaders=$ereaders)"
}

@Serializable
data class AbsEmailSettingsResponse(@SerialName("settings") val settings: AbsEmailSettings)

data class AbsMailServer(
    val host: String,
    val port: Int,
    val isSecure: Boolean,
    val refusesUntrusted: Boolean,
    val username: String,
    val password: String,
    val fromAddress: String,
    val testAddress: String,
) {
    val isReady: Boolean
        get() = host.isNotBlank()

    val testTarget: String
        get() = testAddress.ifBlank { fromAddress }

    override fun toString(): String = "AbsMailServer(port=$port, isReady=$isReady)"
}
