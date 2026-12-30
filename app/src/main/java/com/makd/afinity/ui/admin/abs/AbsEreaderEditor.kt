package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsEreader
import com.makd.afinity.data.models.audiobookshelf.AbsEreaderNameTakenException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AbsEreaderPanel {
    data class Edit(val current: AbsEreader?) : AbsEreaderPanel

    data class Remove(val ereader: AbsEreader) : AbsEreaderPanel
}

data class AbsEreaderEditorState(
    val panel: AbsEreaderPanel? = null,
    val isBusy: Boolean = false,
    val takenName: String? = null,
    val error: AbsCommandError? = null,
)

class AbsEreaderEditor(
    private val scope: CoroutineScope,
    private val saveEreader: suspend (replacedName: String?, ereader: AbsEreader) -> Result<Unit>,
    private val removeEreader: suspend (name: String) -> Result<Unit>,
) {
    private val _state = MutableStateFlow(AbsEreaderEditorState())
    val state: StateFlow<AbsEreaderEditorState> = _state.asStateFlow()

    fun add() = show(AbsEreaderPanel.Edit(null))

    fun edit(ereader: AbsEreader) = show(AbsEreaderPanel.Edit(ereader))

    fun askToRemove(ereader: AbsEreader) = show(AbsEreaderPanel.Remove(ereader))

    fun dismiss() = _state.update { if (it.isBusy) it else AbsEreaderEditorState() }

    fun save(ereader: AbsEreader) {
        val panel = _state.value.panel as? AbsEreaderPanel.Edit ?: return
        change(failedRes = R.string.abs_ereaders_save_failed, name = ereader.name) {
            saveEreader(panel.current?.name, ereader)
        }
    }

    fun remove() {
        val panel = _state.value.panel as? AbsEreaderPanel.Remove ?: return
        change(failedRes = R.string.abs_ereaders_remove_failed, name = panel.ereader.name) {
            removeEreader(panel.ereader.name)
        }
    }

    private fun show(panel: AbsEreaderPanel) = _state.update {
        if (it.isBusy) it else AbsEreaderEditorState(panel = panel)
    }

    private fun change(
        @StringRes failedRes: Int,
        name: String,
        command: suspend () -> Result<Unit>,
    ) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, takenName = null, error = null) }
        scope.launch {
            command()
                .onSuccess { _state.value = AbsEreaderEditorState() }
                .onFailure { error ->
                    _state.update {
                        if (error is AbsEreaderNameTakenException) {
                            it.copy(isBusy = false, takenName = name)
                        } else {
                            it.copy(isBusy = false, error = error.toCommandError(failedRes))
                        }
                    }
                }
        }
    }
}
