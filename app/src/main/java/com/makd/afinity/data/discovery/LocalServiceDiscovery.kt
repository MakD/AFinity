package com.makd.afinity.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.makd.afinity.util.LocalNetworkPermission
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

object AfinityServiceTypes {
    const val JELLYFIN = "_jellyfin._tcp"
    const val JELLYSEERR = "_jellyseerr._tcp"
    const val AUDIOBOOKSHELF = "_audiobookshelf._tcp"
}

data class DiscoveredService(
    val name: String,
    val host: String,
    val port: Int,
    val scheme: String,
    val path: String,
) {
    val url: String = "$scheme://$host:$port$path".trimEnd('/')
}

sealed interface DiscoveryResult {
    data class Services(val services: List<DiscoveredService>) : DiscoveryResult

    data object PermissionRequired : DiscoveryResult

    data object Unavailable : DiscoveryResult
}

@Singleton
class LocalServiceDiscovery
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val localNetworkPermission: LocalNetworkPermission,
) {

    private val nsdManager: NsdManager?
        get() = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val wifiManager: WifiManager?
        get() = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val callbackExecutor = Executor { it.run() }

    fun discover(
        serviceType: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): Flow<List<DiscoveredService>> =
        discoverResult(serviceType, timeoutMs).map { result ->
            (result as? DiscoveryResult.Services)?.services.orEmpty()
        }

    fun discoverResult(
        serviceType: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): Flow<DiscoveryResult> {
        if (!localNetworkPermission.isSatisfied()) {
            Timber.d("mDNS: local network permission not granted, skipping $serviceType")
            return flowOf(DiscoveryResult.PermissionRequired)
        }

        val manager =
            nsdManager
                ?: run {
                    Timber.w("mDNS: NsdManager unavailable, skipping $serviceType")
                    return flowOf(DiscoveryResult.Unavailable)
                }

        return callbackFlow {
            val found = ConcurrentHashMap<String, DiscoveredService>()

            val multicastLock = runCatching {
                wifiManager?.createMulticastLock(MULTICAST_LOCK_TAG)?.apply {
                    setReferenceCounted(true)
                    acquire()
                }
            }
                .getOrNull()

            fun publish() {
                trySend(DiscoveryResult.Services(found.values.sortedBy { it.name.lowercase() }))
            }

            fun closeDiagnosed() {
                if (found.isEmpty() && !localNetworkPermission.isSatisfied()) {
                    Timber.w(
                        "mDNS: no services for $serviceType and local network permission not granted",
                    )
                    trySend(DiscoveryResult.PermissionRequired)
                }
                close()
            }

            fun onResolved(key: String, serviceInfo: NsdServiceInfo) {
                val service = serviceInfo.toDiscoveredService(key) ?: return
                found[key] = service
                publish()
            }

            fun onLost(key: String) {
                found.remove(key)
                publish()
            }

            val resolver =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    WatchingResolver(manager, callbackExecutor, ::onResolved, ::onLost)
                } else {
                    QueuedResolver(manager, ::onResolved)
                }

            val discoveryListener =
                object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(type: String) {
                        Timber.d("mDNS: discovery started for $type")
                    }

                    override fun onDiscoveryStopped(type: String) {
                        Timber.d("mDNS: discovery stopped for $type")
                    }

                    override fun onStartDiscoveryFailed(type: String, errorCode: Int) {
                        Timber.w("mDNS: start discovery failed for $type (error $errorCode)")
                        closeDiagnosed()
                    }

                    override fun onStopDiscoveryFailed(type: String, errorCode: Int) {
                        Timber.w("mDNS: stop discovery failed for $type (error $errorCode)")
                    }

                    override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                        val key = serviceInfo.serviceName ?: return
                        resolver.resolve(key, serviceInfo)
                    }

                    override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                        val key = serviceInfo.serviceName ?: return
                        resolver.forget(key)
                        onLost(key)
                    }
                }

            runCatching {
                manager.discoverServices(
                    serviceType,
                    NsdManager.PROTOCOL_DNS_SD,
                    discoveryListener,
                )
            }
                .onFailure {
                    Timber.w(it, "mDNS: could not start discovery for $serviceType")
                    closeDiagnosed()
                }

            launch {
                delay(timeoutMs.milliseconds)
                closeDiagnosed()
            }

            awaitClose {
                resolver.close()
                runCatching { manager.stopServiceDiscovery(discoveryListener) }
                runCatching { multicastLock?.takeIf { it.isHeld }?.release() }
            }
        }
    }

    private fun NsdServiceInfo.toDiscoveredService(fallbackName: String): DiscoveredService? {
        if (port <= 0) return null

        val addresses = addressesCompat()
        val address =
            (addresses.firstOrNull { it is Inet4Address } ?: addresses.firstOrNull())
                ?.hostAddress
                ?.substringBefore('%')
                ?.takeIf { it.isNotBlank() } ?: return null

        val attrs = attributes.orEmpty()

        fun attribute(key: String): String = attrs[key]?.toString(Charsets.UTF_8)?.trim().orEmpty()

        val scheme = attribute("scheme").lowercase().takeIf { it == "https" } ?: "http"
        val rawPath = attribute("path")
        val path =
            when {
                rawPath.isBlank() || rawPath == "/" -> ""
                rawPath.startsWith("/") -> rawPath
                else -> "/$rawPath"
            }

        return DiscoveredService(
            name = serviceName?.takeIf { it.isNotBlank() } ?: fallbackName,
            host = address,
            port = port,
            scheme = scheme,
            path = path,
        )
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 4000L
        const val MULTICAST_LOCK_TAG = "afinity-mdns"
    }
}

private fun NsdServiceInfo.addressesCompat(): List<InetAddress> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        hostAddresses
    } else {
        listOfNotNull(@Suppress("DEPRECATION") host)
    }

private interface ServiceResolver {
    fun resolve(key: String, serviceInfo: NsdServiceInfo)

    fun forget(key: String) = Unit

    fun close()
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private class WatchingResolver(
    private val manager: NsdManager,
    private val executor: Executor,
    private val onUpdated: (String, NsdServiceInfo) -> Unit,
    private val onLost: (String) -> Unit,
) : ServiceResolver {
    private val callbacks = ConcurrentHashMap<String, NsdManager.ServiceInfoCallback>()

    override fun resolve(key: String, serviceInfo: NsdServiceInfo) {
        if (callbacks.containsKey(key)) return

        val callback =
            object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    Timber.w("mDNS: resolve failed for $key (error $errorCode)")
                }

                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                    onUpdated(key, serviceInfo)
                }

                override fun onServiceLost() {
                    onLost(key)
                }

                override fun onServiceInfoCallbackUnregistered() = Unit
            }

        callbacks[key] = callback
        runCatching { manager.registerServiceInfoCallback(serviceInfo, executor, callback) }
            .onFailure {
                callbacks.remove(key)
                Timber.w(it, "mDNS: could not resolve $key")
            }
    }

    override fun close() {
        callbacks.values.forEach { callback ->
            runCatching { manager.unregisterServiceInfoCallback(callback) }
        }
        callbacks.clear()
    }
}

private class QueuedResolver(
    private val manager: NsdManager,
    private val onResolved: (String, NsdServiceInfo) -> Unit,
) : ServiceResolver {
    private class Pending(val key: String, val serviceInfo: NsdServiceInfo, val attempt: Int)

    private val handler = Handler(Looper.getMainLooper())
    private val waiting = ArrayDeque<Pending>()
    private val queued = HashSet<String>()
    private var busy = false
    private var closed = false

    override fun resolve(key: String, serviceInfo: NsdServiceInfo) {
        synchronized(this) {
            if (closed || !queued.add(key)) return
            waiting.addLast(Pending(key, serviceInfo, attempt = 1))
        }
        next()
    }

    override fun forget(key: String) {
        synchronized(this) { queued.remove(key) }
    }

    override fun close() {
        synchronized(this) {
            closed = true
            waiting.clear()
        }
        handler.removeCallbacksAndMessages(null)
    }

    private fun next() {
        val pending =
            synchronized(this) {
                if (closed || busy) return
                waiting.removeFirstOrNull()?.also { busy = true }
            } ?: return

        val listener =
            object : NsdManager.ResolveListener {
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    finish()
                    onResolved(pending.key, serviceInfo)
                }

                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Timber.w("mDNS: resolve failed for ${pending.key} (error $errorCode)")
                    if (
                        errorCode == NsdManager.FAILURE_ALREADY_ACTIVE &&
                            pending.attempt < MAX_ATTEMPTS
                    ) {
                        retryLater(pending)
                    } else {
                        finish()
                    }
                }
            }

        runCatching {
            @Suppress("DEPRECATION") manager.resolveService(pending.serviceInfo, listener)
        }
            .onFailure {
                Timber.w(it, "mDNS: could not resolve ${pending.key}")
                finish()
            }
    }

    private fun retryLater(pending: Pending) {
        synchronized(this) {
            if (closed) return
            waiting.addFirst(Pending(pending.key, pending.serviceInfo, pending.attempt + 1))
            busy = false
        }
        handler.postDelayed(::next, RETRY_DELAY_MS)
    }

    private fun finish() {
        synchronized(this) { busy = false }
        next()
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val RETRY_DELAY_MS = 300L
    }
}
