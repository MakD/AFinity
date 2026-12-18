package com.makd.afinity.data.image

object ImageRef {
    const val SCHEME = "afinity-image"

    private const val PREFIX = "$SCHEME://"
    private const val JELLYFIN = "jellyfin"
    private const val AUDIOBOOKSHELF = "abs"
    private const val SEERR = "seerr"
    private const val SEERR_SERVER = "seerr-server"
    private const val ABS_SCOPE_SEPARATOR = '_'

    sealed interface Target {
        val pathAndQuery: String

        data class Jellyfin(val serverId: String, override val pathAndQuery: String) : Target

        data class Audiobookshelf(
            val jellyfinServerId: String,
            val jellyfinUserId: String,
            override val pathAndQuery: String,
        ) : Target {
            val scope: String
                get() = "$jellyfinServerId$ABS_SCOPE_SEPARATOR$jellyfinUserId"
        }

        data class SeerrProxy(override val pathAndQuery: String) : Target

        data class SeerrServer(override val pathAndQuery: String) : Target
    }

    fun jellyfinBase(serverId: String): String = "$PREFIX$JELLYFIN/$serverId"

    fun jellyfinBaseOr(serverId: String?, fallbackBaseUrl: String): String =
        serverId?.takeIf { it.isNotBlank() }?.let(::jellyfinBase) ?: fallbackBaseUrl

    fun jellyfin(serverId: String, pathAndQuery: String): String =
        join(jellyfinBase(serverId), pathAndQuery)

    fun audiobookshelfBase(scope: String): String = "$PREFIX$AUDIOBOOKSHELF/$scope"

    fun audiobookshelfBase(jellyfinServerId: String, jellyfinUserId: String): String =
        audiobookshelfBase("$jellyfinServerId$ABS_SCOPE_SEPARATOR$jellyfinUserId")

    fun seerrProxy(tmdbPathAndQuery: String): String = join("$PREFIX$SEERR", tmdbPathAndQuery)

    fun seerrServer(pathAndQuery: String): String = join("$PREFIX$SEERR_SERVER", pathAndQuery)

    fun isRef(value: String?): Boolean = value != null && value.startsWith(PREFIX)

    fun parse(value: String?): Target? {
        if (value == null || !value.startsWith(PREFIX)) return null
        val rest = value.substring(PREFIX.length)
        val service = rest.substringBefore('/')
        val afterService = rest.substringAfter('/', "")
        return when (service) {
            JELLYFIN -> {
                val serverId = afterService.substringBefore('/')
                if (serverId.isEmpty() || serverId.contains('?')) null
                else Target.Jellyfin(serverId, afterService.substringAfter('/', ""))
            }
            AUDIOBOOKSHELF -> {
                val scope = afterService.substringBefore('/')
                val serverId = scope.substringBefore(ABS_SCOPE_SEPARATOR)
                val userId = scope.substringAfter(ABS_SCOPE_SEPARATOR, "")
                if (serverId.isEmpty() || userId.isEmpty() || scope.contains('?')) null
                else Target.Audiobookshelf(serverId, userId, afterService.substringAfter('/', ""))
            }
            SEERR -> if (afterService.isEmpty()) null else Target.SeerrProxy(afterService)
            SEERR_SERVER -> if (afterService.isEmpty()) null else Target.SeerrServer(afterService)
            else -> null
        }
    }

    fun withAddress(value: String, address: String?): String {
        val target = parse(value) ?: return value
        if (target is Target.SeerrProxy || target is Target.SeerrServer) return value
        if (address.isNullOrBlank()) return value
        return join(address, target.pathAndQuery)
    }

    fun join(base: String, pathAndQuery: String): String {
        val trimmedBase = base.trimEnd('/')
        val trimmedPath = pathAndQuery.trimStart('/')
        return if (trimmedPath.isEmpty()) trimmedBase else "$trimmedBase/$trimmedPath"
    }
}
