package com.makd.afinity.player

import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.repository.AudiobookshelfRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@UnstableApi
@Singleton
class AudioStreamAddresses
@Inject
constructor(
    private val sessionManager: SessionManager,
    private val audiobookshelfRepository: AudiobookshelfRepository,
    private val serverRepository: ServerRepository,
    @ApplicationScope scope: CoroutineScope,
) : ResolvingDataSource.Resolver {

    private val jellyfin = KnownAddresses()
    private val audiobookshelf = KnownAddresses()

    init {
        scope.launch {
            sessionManager.currentSession.filterNotNull().collect {
                jellyfin.remember("${it.serverId}/${it.userId}", it.serverUrl)
            }
        }
        scope.launch {
            audiobookshelfRepository.currentConfig.filterNotNull().collect {
                audiobookshelf.remember(it.absUserId, it.serverUrl)
            }
        }
    }

    val jellyfinServerUrls: Set<String>
        get() = jellyfin.known + setOfNotNull(sessionManager.currentSession.value?.serverUrl)

    val audiobookshelfServerUrls: Set<String>
        get() =
            audiobookshelf.known +
                setOfNotNull(audiobookshelfRepository.currentConfig.value?.serverUrl)

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val url = dataSpec.uri.toString()
        val match = match(url) ?: return dataSpec
        val current = match.addresses.current ?: return dataSpec
        if (current == match.address) return dataSpec
        return dataSpec.withUri((current + url.substring(match.address.length)).toUri())
    }

    suspend fun isServerAnswering(url: String): Boolean {
        val addresses = match(url)?.addresses ?: return false
        val current = addresses.current ?: return false
        return if (addresses === jellyfin) {
            serverRepository.pingServer(current, PING_TIMEOUT_MS)
        } else {
            audiobookshelfRepository.verifyServer(current)
        }
    }

    private fun match(url: String): Match? =
        listOf(jellyfin, audiobookshelf)
            .flatMap { addresses -> addresses.known.map { Match(addresses, it) } }
            .filter { url.startsWith("${it.address}/") }
            .maxByOrNull { it.address.length }

    private class Match(val addresses: KnownAddresses, val address: String)

    private class KnownAddresses {
        private var owner: String? = null

        @Volatile
        var known: Set<String> = emptySet()
            private set

        @Volatile
        var current: String? = null
            private set

        fun remember(owner: String, address: String) {
            val trimmed = address.trimEnd('/')
            if (trimmed.isEmpty()) return
            known = if (owner == this.owner) known + trimmed else setOf(trimmed)
            current = trimmed
            this.owner = owner
        }
    }

    private companion object {
        const val PING_TIMEOUT_MS = 2_000L
    }
}
