package com.makd.afinity.data.manager

import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.util.NetworkConnectivityMonitor
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Singleton
class DownloadPermissions
@Inject
constructor(
    sessionManager: SessionManager,
    preferencesRepository: PreferencesRepository,
    networkMonitor: NetworkConnectivityMonitor,
    deviceFeatures: DeviceFeatures,
    @ApplicationScope scope: CoroutineScope,
) {

    val isAllowedByServer: StateFlow<Boolean> =
        if (deviceFeatures.downloads) {
            sessionManager.currentSession
                .map { it?.canDownload != false }
                .distinctUntilChanged()
                .stateIn(scope, SharingStarted.WhileSubscribed(5000), true)
        } else {
            MutableStateFlow(false)
        }

    val isAllowedOnNetwork: StateFlow<Boolean> =
        combine(preferencesRepository.getDownloadWifiOnlyFlow(), networkMonitor.isOnWifiFlow) {
                wifiOnly,
                onWifi ->
                !wifiOnly || onWifi
            }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), true)
}
