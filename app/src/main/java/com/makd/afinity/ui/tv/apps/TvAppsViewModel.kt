package com.makd.afinity.ui.tv.apps

import androidx.lifecycle.ViewModel
import com.makd.afinity.homebutton.HomeButtonManager
import com.makd.afinity.tvhome.TvApp
import com.makd.afinity.tvhome.TvAppPicture
import com.makd.afinity.tvhome.TvAppsRepository
import com.makd.afinity.tvhome.TvInput
import com.makd.afinity.tvhome.TvNetwork
import com.makd.afinity.tvhome.TvSystemRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class TvAppsViewModel
@Inject
constructor(
    private val appsRepository: TvAppsRepository,
    private val systemRepository: TvSystemRepository,
    private val homeButtonManager: HomeButtonManager,
) : ViewModel() {

    val apps: StateFlow<List<TvApp>> = appsRepository.apps

    val homeApps: StateFlow<List<TvApp>?> = appsRepository.homeApps

    val inputs: StateFlow<List<TvInput>> = systemRepository.inputs

    val network: StateFlow<TvNetwork> = systemRepository.network

    fun loadedPicture(app: TvApp): TvAppPicture? = appsRepository.loadedPicture(app)

    suspend fun loadPicture(app: TvApp): TvAppPicture? = appsRepository.loadPicture(app)

    fun setOnHome(app: TvApp, onHome: Boolean) = appsRepository.setOnHome(app, onHome)

    fun saveHomeOrder(apps: List<TvApp>) = appsRepository.saveHomeOrder(apps)

    fun open(app: TvApp): Boolean = appsRepository.open(app)

    fun openInfo(app: TvApp): Boolean = appsRepository.openInfo(app)

    fun askToUninstall(app: TvApp): Boolean = appsRepository.askToUninstall(app)

    fun open(input: TvInput): Boolean = systemRepository.open(input)

    fun openTvSettings(): Boolean = systemRepository.openSettings()

    fun openNetworkSettings(): Boolean = systemRepository.openNetworkSettings()

    fun openTvHome(): Boolean = homeButtonManager.openTvHome()
}
