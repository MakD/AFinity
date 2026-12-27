package com.makd.afinity.ui.livetv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.livetv.LiveTvRepository
import com.makd.afinity.data.repository.livetv.LiveTvRowsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class LiveTvViewModel
@Inject
constructor(
    private val liveTvRepository: LiveTvRepository,
    private val liveTvRowsRepository: LiveTvRowsRepository,
) : ViewModel() {

    private val accessState = MutableStateFlow(LiveTvUiState())

    private val refresh =
        VisibleRefresh(viewModelScope, REFRESH_INTERVAL) {
            if (accessState.value.hasLiveTvAccess) liveTvRowsRepository.refresh(MIN_ROWS_AGE)
        }

    init {
        liveTvRowsRepository.forgetFailure()
        checkLiveTvAccess()
    }

    val uiState: StateFlow<LiveTvUiState> =
        combine(accessState, liveTvRowsRepository.rows) { access, rows -> access.copy(rows = rows) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = accessState.value.copy(rows = liveTvRowsRepository.currentRows()),
            )

    fun setScreenVisible(visible: Boolean) = refresh.setVisible(visible)

    fun retry() {
        if (accessState.value.accessCheckFailed) {
            accessState.update { it.copy(isLoading = true, accessCheckFailed = false) }
            checkLiveTvAccess()
        } else {
            liveTvRowsRepository.forgetFailure()
            refresh.invalidate()
        }
    }

    private fun checkLiveTvAccess() {
        viewModelScope.launch {
            liveTvRepository
                .hasLiveTvAccessResult()
                .onSuccess { hasAccess ->
                    accessState.update { it.copy(hasLiveTvAccess = hasAccess, isLoading = false) }
                    if (hasAccess) refresh.invalidate()
                }
                .onFailure { e ->
                    if (e !is NoActiveSessionException) {
                        Timber.e(e, "Failed to check Live TV access")
                    }
                    accessState.update { it.copy(isLoading = false, accessCheckFailed = true) }
                }
        }
    }

    private companion object {
        val REFRESH_INTERVAL = 60.seconds
        val MIN_ROWS_AGE = 10.seconds
    }
}
