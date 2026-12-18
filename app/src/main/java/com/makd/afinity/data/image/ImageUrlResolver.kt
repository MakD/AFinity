package com.makd.afinity.data.image

import android.content.Context
import com.makd.afinity.data.database.dao.AudiobookshelfDao
import com.makd.afinity.data.database.dao.ServerDao
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.di.ApplicationScope
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class ImageUrlResolver
@Inject
constructor(
    @ApplicationContext context: Context,
    @ApplicationScope scope: CoroutineScope,
    private val sessionManager: SessionManager,
    private val serverDao: ServerDao,
    private val audiobookshelfDao: AudiobookshelfDao,
    private val audiobookshelfRepository: Lazy<AudiobookshelfRepository>,
    private val securePreferencesRepository: SecurePreferencesRepository,
) {
    private val jellyfinAddresses = ConcurrentHashMap<String, String>()
    private val audiobookshelfAddresses = ConcurrentHashMap<String, String>()
    private val lastKnown = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        scope.launch { seedLastKnownJellyfinAddresses() }
    }

    fun resolveNow(value: String?): String? {
        if (value == null) return null
        val target = ImageRef.parse(value) ?: return value
        val base =
            when (target) {
                is ImageRef.Target.Jellyfin -> knownJellyfinAddress(target.serverId)
                is ImageRef.Target.Audiobookshelf -> knownAudiobookshelfAddress(target.scope)
                is ImageRef.Target.SeerrProxy -> seerrProxyBase()
                is ImageRef.Target.SeerrServer -> seerrServerBase()
            } ?: return null
        return ImageRef.join(base, target.pathAndQuery)
    }

    suspend fun resolve(value: String?): String? {
        if (value == null) return null
        val target = ImageRef.parse(value) ?: return value
        val base =
            when (target) {
                is ImageRef.Target.Jellyfin ->
                    knownJellyfinAddress(target.serverId) ?: storedJellyfinAddress(target.serverId)
                is ImageRef.Target.Audiobookshelf ->
                    knownAudiobookshelfAddress(target.scope) ?: storedAudiobookshelfAddress(target)
                is ImageRef.Target.SeerrProxy -> seerrProxyBase()
                is ImageRef.Target.SeerrServer -> seerrServerBase()
            } ?: return null
        return ImageRef.join(base, target.pathAndQuery)
    }

    private fun knownJellyfinAddress(serverId: String): String? =
        activeJellyfinAddress(serverId)
            ?: jellyfinAddresses[serverId]
            ?: lastKnown.getString(JELLYFIN_KEY + serverId, null)

    private fun knownAudiobookshelfAddress(scope: String): String? =
        activeAudiobookshelfAddress(scope)
            ?: audiobookshelfAddresses[scope]
            ?: lastKnown.getString(AUDIOBOOKSHELF_KEY + scope, null)

    private fun activeJellyfinAddress(serverId: String): String? =
        sessionManager.currentSession.value
            ?.takeIf { it.serverId == serverId }
            ?.serverUrl
            ?.takeIf { it.isNotBlank() }
            ?.also { remember(jellyfinAddresses, JELLYFIN_KEY, serverId, it) }

    private fun remember(
        addresses: ConcurrentHashMap<String, String>,
        prefix: String,
        id: String,
        address: String,
    ) {
        if (addresses.put(id, address) == address) return
        synchronized(lastKnown) {
            if (lastKnown.getString(prefix + id, null) != address) {
                lastKnown.edit().putString(prefix + id, address).apply()
            }
        }
    }

    private suspend fun seedLastKnownJellyfinAddresses() {
        try {
            val servers = serverDao.getAllServers().filter { it.address.isNotBlank() }
            synchronized(lastKnown) {
                val missing = servers.filterNot { lastKnown.contains(JELLYFIN_KEY + it.id) }
                if (missing.isEmpty()) return
                val editor = lastKnown.edit()
                missing.forEach { editor.putString(JELLYFIN_KEY + it.id, it.address) }
                editor.apply()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not seed image addresses")
        }
    }

    private suspend fun storedJellyfinAddress(serverId: String): String? =
        try {
            serverDao.getServer(serverId)?.address?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No stored address for server $serverId")
            null
        }

    private fun activeAudiobookshelfAddress(scope: String): String? {
        val repository = audiobookshelfRepository.get()
        if (repository.currentSessionId.value != scope) return null
        return repository.currentConfig.value
            ?.serverUrl
            ?.takeIf { it.isNotBlank() }
            ?.also { remember(audiobookshelfAddresses, AUDIOBOOKSHELF_KEY, scope, it) }
    }

    private suspend fun storedAudiobookshelfAddress(
        target: ImageRef.Target.Audiobookshelf,
    ): String? =
        try {
            audiobookshelfDao
                .getConfig(target.jellyfinServerId, target.jellyfinUserId)
                ?.serverUrl
                ?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "No stored Audiobookshelf address for ${target.scope}")
            null
        }

    private fun seerrServerBase(): String? =
        securePreferencesRepository
            .getCachedJellyseerrServerUrl()
            ?.trimEnd('/')
            ?.takeIf { it.isNotBlank() }
            ?.let { if (it.startsWith("http")) it else "http://$it" }

    private fun seerrProxyBase(): String =
        seerrServerBase()?.let { "$it/imageproxy/tmdb" } ?: TMDB_IMAGE_BASE

    private companion object {
        const val TMDB_IMAGE_BASE = "https://image.tmdb.org"
        const val PREFS_NAME = "image_ref_addresses"
        const val JELLYFIN_KEY = "jellyfin:"
        const val AUDIOBOOKSHELF_KEY = "abs:"
    }
}
