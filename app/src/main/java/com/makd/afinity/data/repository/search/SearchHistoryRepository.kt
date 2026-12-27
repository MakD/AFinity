package com.makd.afinity.data.repository.search

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.makd.afinity.data.manager.Session
import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import timber.log.Timber

private const val MAX_RECENT_SEARCHES = 8
private const val MIN_QUERY_LENGTH = 2

@Singleton
class SearchHistoryRepository
@Inject
constructor(
    private val dataStore: DataStore<Preferences>,
    private val sessionManager: SessionManager,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    val recentSearches: StateFlow<List<String>> =
        combine(dataStore.data, sessionManager.currentSession) { preferences, session ->
                session?.let { decode(preferences[it.historyKey()]) }.orEmpty()
            }
            .catch { e ->
                Timber.w(e, "Failed to read recent searches")
                emit(emptyList())
            }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun add(query: String) {
        val text = query.trim()
        if (text.length < MIN_QUERY_LENGTH) return
        update { recent -> (listOf(text) + recent.without(text)).take(MAX_RECENT_SEARCHES) }
    }

    fun remove(query: String) = update { it.without(query) }

    fun clear() = update { emptyList() }

    private fun update(change: (List<String>) -> List<String>) {
        val key = sessionManager.currentSession.value?.historyKey() ?: return
        scope.launch {
            try {
                dataStore.edit { preferences ->
                    val updated = change(decode(preferences[key]))
                    if (updated.isEmpty()) {
                        preferences.remove(key)
                    } else {
                        preferences[key] = Json.encodeToString(updated)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to save recent searches")
            }
        }
    }

    private fun decode(raw: String?): List<String> =
        if (raw == null) emptyList()
        else runCatching { Json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    private fun List<String>.without(query: String): List<String> = filterNot {
        it.equals(query, ignoreCase = true)
    }

    private fun Session.historyKey() = stringPreferencesKey("recent_searches_${serverId}_$userId")
}
