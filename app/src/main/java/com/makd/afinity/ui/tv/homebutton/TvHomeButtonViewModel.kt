package com.makd.afinity.ui.tv.homebutton

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.homebutton.HomeButtonManager
import com.makd.afinity.homebutton.HomeButtonState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TvHomeButtonViewModel
@Inject
constructor(
    private val manager: HomeButtonManager,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val state: StateFlow<HomeButtonState> = manager.state

    val pressesInAfinity: SharedFlow<Unit> = manager.pressesInAfinity

    val backStartsScreensaver: StateFlow<Boolean?> =
        preferencesRepository
            .getBackStartsScreensaverFlow()
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isTurnedOnInTvSettings = MutableStateFlow(false)
    val isTurnedOnInTvSettings: StateFlow<Boolean> = _isTurnedOnInTvSettings.asStateFlow()

    val helperFileName: String by lazy { manager.helperFileName() }

    val installCommand: String by lazy { manager.installCommand() }

    val allowCommands: List<String> by lazy { manager.allowCommands() }

    val autoStartCommands: List<String> by lazy { manager.autoStartCommands() }

    val setHomeCommand: String by lazy { manager.setHomeCommand() }

    val allowMusicCommand: String by lazy { manager.allowMusicCommand() }

    fun useMusic(isOn: Boolean) = manager.useMusic(isOn)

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

    fun setBackStartsScreensaver(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBackStartsScreensaver(enabled) }
    }

    fun startScreensaver() = manager.startScreensaver()
}
