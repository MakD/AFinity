package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class AbsUser(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String,
    @SerialName("email") val email: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("isActive") val isActive: Boolean = true,
    @SerialName("lastSeen") val lastSeen: Long? = null,
    @SerialName("createdAt") val createdAt: Long? = null,
    @SerialName("permissions") val permissions: UserPermissions = UserPermissions(),
    @SerialName("librariesAccessible") val librariesAccessible: List<String> = emptyList(),
    @SerialName("itemTagsSelected") val itemTagsSelected: List<String> = emptyList(),
    @SerialName("hasOpenIDLink") val hasOpenIDLink: Boolean = false,
    @SerialName("mediaProgress") val mediaProgress: List<AbsUserProgress> = emptyList(),
    @Transient val isOnline: Boolean = false,
) {
    val isRoot: Boolean
        get() = type == TYPE_ROOT

    val isAdmin: Boolean
        get() = isRoot || type == TYPE_ADMIN

    val isGuest: Boolean
        get() = type == TYPE_GUEST

    val accountType: AbsAccountType
        get() = AbsAccountType.entries.firstOrNull { it.key == type } ?: AbsAccountType.USER

    companion object {
        private const val TYPE_ROOT = "root"
        private const val TYPE_ADMIN = "admin"
        private const val TYPE_GUEST = "guest"
    }
}

enum class AbsAccountType(val key: String) {
    USER("user"),
    GUEST("guest"),
    ADMIN("admin");

    val defaultPermissions: UserPermissions
        get() =
            UserPermissions(
                download = this != GUEST,
                update = this == ADMIN,
                delete = this == ADMIN,
                upload = this == ADMIN,
                createEreader = this == ADMIN,
                accessAllLibraries = true,
                accessAllTags = true,
                accessExplicitContent = this == ADMIN,
                selectedTagsNotAccessible = false,
            )
}

data class AbsNewUser(
    val name: String,
    val password: String,
    val email: String,
    val type: AbsAccountType,
)

data class AbsUserAccess(
    val type: AbsAccountType,
    val permissions: UserPermissions,
    val libraryIds: Set<String>,
    val tags: List<String>,
)

@Serializable
data class AbsCreateUserRequest(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
    @SerialName("email") val email: String?,
    @SerialName("type") val type: String,
    @SerialName("isActive") val isActive: Boolean,
    @SerialName("permissions") val permissions: UserPermissions,
)

@Serializable
data class AbsChangePasswordRequest(
    @SerialName("password") val password: String,
    @SerialName("newPassword") val newPassword: String,
)

@Serializable data class AbsUserResponse(@SerialName("user") val user: AbsUser)

@Serializable data class AbsTagsResponse(@SerialName("tags") val tags: List<String> = emptyList())

@Serializable
data class AbsUserProgress(
    @SerialName("id") val id: String,
    @SerialName("libraryItemId") val libraryItemId: String? = null,
    @SerialName("episodeId") val episodeId: String? = null,
    @SerialName("displayTitle") val displayTitle: String? = null,
    @SerialName("displaySubtitle") val displaySubtitle: String? = null,
    @SerialName("coverPath") val coverPath: String? = null,
    @SerialName("progress") val progress: Double = 0.0,
    @SerialName("isFinished") val isFinished: Boolean = false,
    @SerialName("lastUpdate") val lastUpdate: Long? = null,
    @SerialName("startedAt") val startedAt: Long? = null,
    @SerialName("finishedAt") val finishedAt: Long? = null,
)

@Serializable
data class AbsUsersResponse(@SerialName("users") val users: List<AbsUser> = emptyList())

@Serializable
data class AbsOnlineUsersResponse(
    @SerialName("usersOnline") val usersOnline: List<AbsSessionUser> = emptyList(),
)
