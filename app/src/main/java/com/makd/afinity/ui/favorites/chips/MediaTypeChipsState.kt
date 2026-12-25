package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.common.FavoritesLayout
import com.makd.afinity.data.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MediaTypeChipsState(
    private val scope: CoroutineScope,
    private val preferencesRepository: PreferencesRepository,
    private val key: String,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val layout: StateFlow<FavoritesLayout?> =
        preferencesRepository
            .getFavoritesLayoutFlow()
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), null)

    private val _saved = MutableStateFlow<SavedMediaTypeChips?>(null)
    val saved: StateFlow<SavedMediaTypeChips?> = _saved.asStateFlow()

    init {
        scope.launch { _saved.value = load() }
    }

    fun select(type: MediaTypeChip) = update { it.copy(selected = type) }

    fun setOptions(type: MediaTypeChip, options: MediaTypeOptions) = update {
        it.copy(options = it.options + (type to options))
    }

    private suspend fun load(): SavedMediaTypeChips {
        val stored = preferencesRepository.getStringPreference(key) ?: return SavedMediaTypeChips()
        return runCatching { json.decodeFromString(SavedMediaTypeChips.serializer(), stored) }
            .getOrDefault(SavedMediaTypeChips())
    }

    private fun update(change: (SavedMediaTypeChips) -> SavedMediaTypeChips) {
        val current = _saved.value ?: return
        val next = change(current)
        if (next == current) return
        _saved.value = next
        scope.launch {
            preferencesRepository.setStringPreference(
                key,
                json.encodeToString(SavedMediaTypeChips.serializer(), next),
            )
        }
    }

    companion object {
        const val FAVORITES_KEY = "favorites_chips"
        const val WATCHLIST_KEY = "watchlist_chips"
    }
}
