package com.makd.afinity.ui.tv.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.tvhome.OtherAppMusic
import com.makd.afinity.tvhome.OtherAppMusicRepository
import com.makd.afinity.tvhome.OtherAppPlayback
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

private const val PROGRESS_STEP_MILLIS = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TvOtherAppMusicViewModel
@Inject
constructor(
    private val repository: OtherAppMusicRepository,
) : ViewModel() {

    val isOn: StateFlow<Boolean> = repository.isOn

    val isAllowed: StateFlow<Boolean> = repository.isAllowed

    val allowCommand: String = repository.allowCommand

    private val onlyWhileShown = SharingStarted.WhileSubscribed(replayExpirationMillis = 0L)

    private val playback: StateFlow<OtherAppPlayback?> =
        repository.playback.stateIn(viewModelScope, onlyWhileShown, null)

    val music: StateFlow<OtherAppMusic?> =
        playback.map { it?.music }.stateIn(viewModelScope, onlyWhileShown, null)

    val progress: Flow<Float> =
        playback
            .map { it?.position }
            .distinctUntilChanged()
            .transformLatest { position ->
                emit(position?.progress() ?: 0f)
                while (position?.isPlaying == true) {
                    delay(PROGRESS_STEP_MILLIS)
                    emit(position.progress())
                }
            }

    fun setOn(isOn: Boolean) = repository.setOn(isOn)

    fun checkAccess() = repository.checkAccess()

    fun open() {
        val current = playback.value ?: return
        if (!repository.open(current)) playOrPause()
    }

    fun playOrPause() {
        val current = playback.value ?: return
        val controls = current.controller.transportControls
        if (current.music.isPlaying) controls.pause() else controls.play()
    }

    fun skipToNext() {
        playback.value?.controller?.transportControls?.skipToNext()
    }

    fun skipToPrevious() {
        playback.value?.controller?.transportControls?.skipToPrevious()
    }
}
