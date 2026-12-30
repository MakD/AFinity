package com.makd.afinity.ui.admin.logs

import android.content.Context
import com.makd.afinity.data.models.admin.ServerLogTail
import com.makd.afinity.util.logging.LogClipboard
import com.makd.afinity.util.logging.LogExporter
import com.makd.afinity.util.logging.LogLevel
import com.makd.afinity.util.logging.LogSecretsCollector
import java.io.IOException
import java.util.BitSet
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val CONTEXT_ENTRIES = 20
private const val SEARCH_DEBOUNCE_MS = 250L
private const val CLIP_LABEL = "Server log"
private const val MAX_COPY_BYTES = 256L * 1024

data class ServerLogViewerUiState(
    val failed: Boolean = false,
    val plain: ServerLogTail? = null,
    val view: ServerLogView? = null,
    val level: LogLevel? = null,
    val tags: Set<String> = emptySet(),
    val query: String = "",
    val searchActive: Boolean = false,
    val groupRepeats: Boolean = true,
    val groupFilter: String? = null,
    val expandedKey: String? = null,
) {
    val isLoaded: Boolean
        get() = view != null || plain != null

    val isFiltered: Boolean
        get() = level != null || tags.isNotEmpty() || query.isNotBlank() || groupFilter != null
}

private class SearchResult(
    val document: ServerLogDocument,
    val query: String,
    val matches: BitSet,
)

class ServerLogViewer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val logSecretsCollector: LogSecretsCollector,
) {
    private val _state = MutableStateFlow(ServerLogViewerUiState())
    val state: StateFlow<ServerLogViewerUiState> = _state.asStateFlow()

    var document: ServerLogDocument? = null
        private set

    @Volatile private var lastSearch: SearchResult? = null
    private var viewJob: Job? = null

    fun startLoading() {
        _state.update { it.copy(failed = false) }
    }

    fun showFailure() {
        _state.update { it.copy(failed = true) }
    }

    fun show(loaded: ServerLogDocument) {
        document = loaded
        rebuild()
    }

    fun showPlain(tail: ServerLogTail) {
        _state.update { it.copy(plain = tail) }
    }

    fun close() {
        document?.close()
    }

    fun selectLevel(level: LogLevel?) {
        _state.update { it.copy(level = level, expandedKey = null) }
        rebuild()
    }

    fun toggleTag(tag: String) {
        _state.update {
            val tags = if (tag in it.tags) it.tags - tag else it.tags + tag
            it.copy(tags = tags, expandedKey = null)
        }
        rebuild()
    }

    fun clearTags() {
        _state.update { it.copy(tags = emptySet(), expandedKey = null) }
        rebuild()
    }

    fun clearFilters() {
        _state.update {
            it.copy(
                level = null,
                tags = emptySet(),
                query = "",
                groupFilter = null,
                groupRepeats = it.groupRepeats || it.groupFilter != null,
                expandedKey = null,
            )
        }
        rebuild()
    }

    fun showGroup(groupKey: String) {
        _state.update { it.copy(groupFilter = groupKey, groupRepeats = false, expandedKey = null) }
        rebuild()
    }

    fun clearGroupFilter() {
        _state.update { it.copy(groupFilter = null, groupRepeats = true, expandedKey = null) }
        rebuild()
    }

    fun setSearchActive(active: Boolean) {
        val hadQuery = _state.value.query.isNotEmpty()
        _state.update {
            it.copy(
                searchActive = active,
                query = if (active) it.query else "",
                expandedKey = if (active) it.expandedKey else null,
            )
        }
        if (!active && hadQuery) rebuild()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, expandedKey = null) }
        rebuild(debounce = true)
    }

    fun toggleGrouping() {
        _state.update { it.copy(groupRepeats = !it.groupRepeats, expandedKey = null) }
        rebuild()
    }

    fun toggleExpanded(key: String) {
        _state.update { it.copy(expandedKey = if (it.expandedKey == key) null else key) }
    }

    fun copyRow(entryIndex: Int) {
        copy { it.document.rawText(entryIndex, entryIndex) }
    }

    fun copyRowWithContext(entryIndex: Int) {
        copy { it.document.rawText(entryIndex - CONTEXT_ENTRIES, entryIndex) }
    }

    fun copyVisible() {
        copy { it.document.rawText(it.entryIndices, MAX_COPY_BYTES) }
    }

    private fun copy(read: (ServerLogView) -> String) {
        val view = _state.value.view ?: return
        scope.launch {
            val secrets = logSecretsCollector.collect()
            val text = withContext(Dispatchers.IO) { LogExporter.scrub(read(view), secrets) }
            LogClipboard.copy(context, CLIP_LABEL, text)
        }
    }

    private fun rebuild(debounce: Boolean = false) {
        val current = document ?: return
        viewJob?.cancel()
        viewJob = scope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MS.milliseconds)
            val snapshot = _state.value
            val filter =
                ServerLogFilter(
                    level = snapshot.level,
                    tags = snapshot.tags,
                    query = snapshot.query.trim(),
                    grouped = snapshot.groupRepeats && snapshot.level != null,
                    groupKey = snapshot.groupFilter,
                )
            val view =
                try {
                    withContext(Dispatchers.Default) {
                        val matches =
                            if (filter.query.isEmpty()) null else search(current, filter.query)
                        ensureActive()
                        current.view(filter, matches)
                    }
                } catch (e: IOException) {
                    Timber.w(e, "Failed to search log file")
                    return@launch
                }
            _state.update { it.copy(view = view) }
        }
    }

    private suspend fun search(current: ServerLogDocument, query: String): BitSet {
        lastSearch?.let { if (it.document === current && it.query == query) return it.matches }
        val searchContext = currentCoroutineContext()
        val matches = current.search(query) { searchContext.ensureActive() }
        lastSearch = SearchResult(current, query, matches)
        return matches
    }
}
