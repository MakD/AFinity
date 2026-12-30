package com.makd.afinity.ui.admin.abs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.audiobookshelf.AbsServerYear
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SHOWN_YEARS = 10

data class AbsServerYearUiState(
    val years: List<Int>,
    val year: Int,
    val stats: AbsServerYear? = null,
    val failed: Boolean = false,
)

@HiltViewModel
class AbsServerYearViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private val thisYear: Int = LocalDate.now().year

    private val _state =
        MutableStateFlow(
            AbsServerYearUiState(
                years = List(SHOWN_YEARS) { thisYear - it },
                year = thisYear,
            ),
        )
    val state: StateFlow<AbsServerYearUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun show(year: Int) {
        if (year == _state.value.year) return
        _state.update { it.copy(year = year, stats = null) }
        load()
    }

    fun load() {
        val year = _state.value.year
        _state.update { it.copy(failed = false) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            adminRepository
                .getServerYear(year)
                .onSuccess { stats -> _state.update { it.copy(stats = stats) } }
                .onFailure { _state.update { it.copy(failed = true) } }
        }
    }
}
