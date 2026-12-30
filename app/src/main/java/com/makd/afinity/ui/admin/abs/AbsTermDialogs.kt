package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsTagAccessImpact
import com.makd.afinity.data.models.audiobookshelf.AbsTermKind
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityTextField

@Composable
internal fun RenameTermDialog(
    kind: AbsTermKind,
    name: String,
    terms: AbsTerms,
    enabled: Boolean,
    onConfirm: (newName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(name) }
    val newName = text.trim()
    val isChanged = newName.isNotEmpty() && newName != name
    val others = terms.names(kind).filter { it != name }
    val alreadyExists = newName in others
    val lookalike =
        others.firstOrNull { it.equals(newName, ignoreCase = true) }.takeUnless { alreadyExists }

    AfinityConfirmDialog(
        title =
            stringResource(
                when (kind) {
                    AbsTermKind.TAG -> R.string.abs_terms_rename_tag_title
                    AbsTermKind.GENRE -> R.string.abs_terms_rename_genre_title
                },
            ),
        subject = name,
        message = null,
        confirmLabel =
            stringResource(if (alreadyExists) R.string.abs_terms_join else R.string.action_rename),
        destructive = false,
        enabled = enabled && isChanged,
        warning =
            if (isChanged) terms.accessImpact(kind, name, newName)?.let { accessWarning(it) }
            else null,
        onConfirm = { onConfirm(newName) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.label_name),
            )
            Text(
                text =
                    if (alreadyExists) stringResource(R.string.abs_terms_join_note, newName)
                    else stringResource(R.string.abs_terms_rename_note),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (lookalike != null) {
                Text(
                    text =
                        stringResource(
                            when (kind) {
                                AbsTermKind.TAG -> R.string.abs_terms_case_note_tag
                                AbsTermKind.GENRE -> R.string.abs_terms_case_note_genre
                            },
                            lookalike,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
    )
}

@Composable
internal fun RemoveTermDialog(
    kind: AbsTermKind,
    name: String,
    terms: AbsTerms,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title =
            stringResource(
                when (kind) {
                    AbsTermKind.TAG -> R.string.abs_terms_remove_tag_title
                    AbsTermKind.GENRE -> R.string.abs_terms_remove_genre_title
                },
            ),
        subject = name,
        message = stringResource(R.string.abs_terms_remove_message),
        confirmLabel = stringResource(R.string.action_remove),
        enabled = enabled,
        warning = terms.accessImpact(kind, name, newName = null)?.let { accessWarning(it) },
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun accessWarning(impact: AbsTagAccessImpact): String {
    val note = stringResource(R.string.abs_terms_access_note)
    val loses =
        impact.mayLose
            .takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.abs_terms_access_lose_fmt, it.joinToString()) }
    val gains =
        impact.mayGain
            .takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.abs_terms_access_gain_fmt, it.joinToString()) }
    return note + "\n\n" + listOfNotNull(loses, gains).joinToString("\n")
}
