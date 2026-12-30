package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsTagAccessImpact
import com.makd.afinity.data.models.audiobookshelf.AbsTermChange
import com.makd.afinity.data.models.audiobookshelf.AbsTermKind
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException
import com.makd.afinity.data.models.audiobookshelf.AbsUser
import com.makd.afinity.data.models.audiobookshelf.tagAccessImpact
import com.makd.afinity.data.repository.admin.AbsAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

data class AbsTerms(
    val tags: List<String>,
    val genres: List<String>,
    private val users: List<AbsUser>,
) {
    fun names(kind: AbsTermKind): List<String> =
        when (kind) {
            AbsTermKind.TAG -> tags
            AbsTermKind.GENRE -> genres
        }

    fun accessImpact(kind: AbsTermKind, name: String, newName: String?): AbsTagAccessImpact? =
        if (kind == AbsTermKind.TAG) {
            users.tagAccessImpact(name, newName).takeUnless { it.isEmpty }
        } else {
            null
        }
}

data class AbsTermsUiState(
    val terms: AbsTerms? = null,
    val change: AbsTermChange? = null,
    val failed: Boolean = false,
)

data class AbsTermsMessage(
    @param:StringRes val textRes: Int,
    val itemCount: Int? = null,
    val serverText: String? = null,
)

private data class TermsLoad(
    val tags: List<String>? = null,
    val genres: List<String>? = null,
    val failed: Boolean = false,
)

@HiltViewModel
class AbsTermsViewModel @Inject constructor(private val adminRepository: AbsAdminRepository) :
    ViewModel() {

    private val loadState = MutableStateFlow(TermsLoad())
    private var fetchJob: Job? = null

    private val _messages = MutableSharedFlow<AbsTermsMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<AbsTermsMessage> = _messages.asSharedFlow()

    val state: StateFlow<AbsTermsUiState> =
        combine(loadState, adminRepository.users, adminRepository.termChange) {
                loaded,
                users,
                change ->
                val everyone = users?.getOrNull()
                val terms =
                    if (loaded.tags != null && loaded.genres != null && everyone != null) {
                        AbsTerms(tags = loaded.tags, genres = loaded.genres, users = everyone)
                    } else {
                        null
                    }
                AbsTermsUiState(
                    terms = terms,
                    change = change,
                    failed = loaded.failed || users?.isFailure == true,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AbsTermsUiState(change = adminRepository.termChange.value),
            )

    init {
        fetch()
        viewModelScope.launch { adminRepository.serverResyncs.collect { fetch() } }
        viewModelScope.launch {
            adminRepository.contentChanges
                .filter { adminRepository.termChange.value == null }
                .collect { fetch() }
        }
        viewModelScope.launch {
            adminRepository.termChange.drop(1).filter { it == null }.collect { fetch() }
        }
    }

    fun retry() {
        loadState.update { it.copy(failed = false) }
        adminRepository.refresh()
        fetch()
    }

    fun rename(kind: AbsTermKind, name: String, newName: String) {
        run(AbsTermChange(kind = kind, name = name, newName = newName))
    }

    fun remove(kind: AbsTermKind, name: String) {
        run(AbsTermChange(kind = kind, name = name, newName = null))
    }

    private fun run(change: AbsTermChange) {
        if (adminRepository.termChange.value != null) return
        viewModelScope.launch {
            val message =
                adminRepository
                    .changeTerm(change)
                    .fold(
                        onSuccess = { count ->
                            if (count == null) AbsTermsMessage(R.string.abs_terms_changed)
                            else AbsTermsMessage(R.string.abs_terms_updated_fmt, itemCount = count)
                        },
                        onFailure = { error ->
                            if (error is AbsUnconfirmedException) {
                                AbsTermsMessage(R.string.abs_terms_no_answer)
                            } else {
                                AbsTermsMessage(
                                    R.string.session_command_failed,
                                    serverText = error.absServerMessage(),
                                )
                            }
                        },
                    )
            _messages.tryEmit(message)
        }
    }

    private fun fetch() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val tagsRequest = async { adminRepository.getTerms(AbsTermKind.TAG) }
            val genresRequest = async { adminRepository.getTerms(AbsTermKind.GENRE) }
            val tags = tagsRequest.await().getOrNull()?.sortedBy { it.lowercase() }
            val genres = genresRequest.await().getOrNull()?.sortedBy { it.lowercase() }
            loadState.update { current ->
                val latest =
                    current.copy(tags = tags ?: current.tags, genres = genres ?: current.genres)
                latest.copy(failed = latest.tags == null || latest.genres == null)
            }
        }
    }
}
