package com.makd.afinity.tvhome

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber

enum class TvNetwork {
    WIFI,
    CABLE,
    NONE,
}

@Singleton
class TvSystemRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @ApplicationScope scope: CoroutineScope,
) {
    private val inputManager: TvInputManager? = context.getSystemService(TvInputManager::class.java)

    val inputs: StateFlow<List<TvInput>> =
        inputChanges()
            .conflate()
            .map { shownInputs(findInputs()) }
            .flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_WATCHING_MILLIS), emptyList())

    val network: StateFlow<TvNetwork> =
        networkChanges()
            .stateIn(
                scope,
                SharingStarted.WhileSubscribed(KEEP_WATCHING_MILLIS),
                TvNetwork.NONE,
            )

    private fun inputChanges(): Flow<Unit> = callbackFlow {
        val callback =
            object : TvInputManager.TvInputCallback() {
                override fun onInputAdded(inputId: String) = changed()

                override fun onInputRemoved(inputId: String) = changed()

                override fun onInputUpdated(inputId: String) = changed()

                override fun onTvInputInfoUpdated(inputInfo: TvInputInfo) = changed()

                private fun changed() {
                    trySend(Unit)
                }
            }
        inputManager?.registerCallback(callback, Handler(Looper.getMainLooper()))
        trySend(Unit)
        awaitClose { inputManager?.unregisterCallback(callback) }
    }

    private fun findInputs(): List<FoundInput> =
        inputManager
            ?.tvInputList
            .orEmpty()
            .filterNot { it.isHiddenInTvSettings() }
            .map { input ->
                FoundInput(
                    id = input.id,
                    name = input.loadLabel(context)?.toString() ?: input.id,
                    givenName = input.givenName(),
                    parentId = input.parentId,
                    isHdmi = input.type == TvInputInfo.TYPE_HDMI,
                    isPassthrough = input.isPassthroughInput,
                    isBuiltInTuner =
                        input.type == TvInputInfo.TYPE_TUNER &&
                            input.serviceInfo.applicationInfo.isPartOfTheTv(),
                )
            }

    private fun TvInputInfo.isHiddenInTvSettings(): Boolean =
        try {
            isHidden(context)
        } catch (e: SecurityException) {
            Timber.d(e, "This TV doesn't say which inputs are hidden")
            false
        }

    private fun TvInputInfo.givenName(): String? =
        try {
            loadCustomLabel(context)?.toString()
        } catch (e: SecurityException) {
            Timber.d(e, "This TV doesn't say how inputs were named")
            null
        }

    private fun ApplicationInfo.isPartOfTheTv(): Boolean =
        flags and ApplicationInfo.FLAG_SYSTEM != 0

    fun open(input: TvInput): Boolean {
        val view =
            if (input.kind == TvInputKind.TUNER) {
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        TvContract.buildChannelsUriForInput(input.id),
                        TvContract.Channels.CONTENT_TYPE,
                    )
            } else {
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        TvContract.buildChannelUriForPassthroughInput(input.id),
                        TvContract.Channels.CONTENT_ITEM_TYPE,
                    )
            }
        val tvPlayer =
            context.packageManager
                .queryIntentActivities(
                    view,
                    PackageManager.ResolveInfoFlags.of(
                        PackageManager.MATCH_DEFAULT_ONLY.toLong(),
                    ),
                )
                .mapNotNull { it.activityInfo }
                .firstOrNull { it.applicationInfo.isPartOfTheTv() }
                ?.packageName
        if (tvPlayer != null && context.tryToStart(Intent(view).setPackage(tvPlayer))) return true
        return context.tryToStart(view) ||
            (input.kind == TvInputKind.TUNER &&
                context.tryToStart(Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI)))
    }

    private fun networkChanges(): Flow<TvNetwork> = callbackFlow {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    val isWifi =
                        networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    trySend(if (isWifi) TvNetwork.WIFI else TvNetwork.CABLE)
                }

                override fun onLost(network: Network) {
                    trySend(TvNetwork.NONE)
                }
            }
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }

    fun openSettings(): Boolean = context.tryToStart(Intent(Settings.ACTION_SETTINGS))

    fun openNetworkSettings(): Boolean =
        context.tryToStart(Intent(Settings.ACTION_WIFI_SETTINGS)) || openSettings()

    private companion object {
        const val KEEP_WATCHING_MILLIS = 5_000L
    }
}
