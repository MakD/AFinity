package com.makd.afinity.data.manager

import androidx.navigation3.runtime.NavKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class PendingNavigationManager @Inject constructor() {

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
    }

    private val _pendingRoute = MutableStateFlow<NavKey?>(null)
    val pendingRoute: StateFlow<NavKey?> = _pendingRoute.asStateFlow()

    fun navigateTo(key: NavKey) {
        _pendingRoute.value = key
    }

    fun consume() {
        _pendingRoute.value = null
    }
}
