package com.makd.afinity.ui.tv.homebutton

import androidx.lifecycle.ViewModel
import com.makd.afinity.homebutton.HomeButtonManager
import com.makd.afinity.homebutton.HomeButtonState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class TvHomeButtonViewModel @Inject constructor(private val manager: HomeButtonManager) :
    ViewModel() {

    val state: StateFlow<HomeButtonState> = manager.state

    private val _isTurnedOnInTvSettings = MutableStateFlow(false)
    val isTurnedOnInTvSettings: StateFlow<Boolean> = _isTurnedOnInTvSettings.asStateFlow()

    val helperFileName: String by lazy { manager.helperFileName() }

    val installCommand: String by lazy { manager.installCommand() }

    val allowCommands: List<String> by lazy { manager.allowCommands() }

    val autoStartCommands: List<String> by lazy { manager.autoStartCommands() }

    val setHomeCommand: String by lazy { manager.setHomeCommand() }

    fun prepareReplacement() = manager.prepareReplacement()

    fun endReplacement() = manager.endReplacement()

    fun checkTvSettings() {
        manager.checkHomeScreen()
        manager.refresh()
        _isTurnedOnInTvSettings.value = manager.isTurnedOnInTvSettings()
    }

    fun tryOut() = manager.tryOut()

    fun keep() = manager.keep()

    fun turnOff() = manager.turnOff()

    fun onStopNoticeSeen() = manager.onStopNoticeSeen()

    fun openTvHome() = manager.openTvHome()
}
