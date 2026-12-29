package com.makd.afinity.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.ui.utils.moveFocusVerticallyOnTv
import com.makd.afinity.ui.utils.rememberTvTextEditing

@Composable
fun AfinitySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    autoFocus: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
) {
    val queryState = rememberSyncedTextFieldState(query, onQueryChange)
    val hasText = queryState.text.isNotEmpty()
    val tvEditing = rememberTvTextEditing()
    var isFocused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textStyle = MaterialTheme.typography.bodyLarge
    val borderColor by
        animateColorAsState(
            targetValue = if (isFocused) primary.copy(alpha = 0.5f) else Color.Transparent,
            animationSpec = tween(200),
            label = "searchBorder",
        )
    val iconColor by
        animateColorAsState(
            targetValue = if (isFocused) primary else onSurfaceVariant,
            animationSpec = tween(200),
            label = "searchIcon",
        )

    if (autoFocus) LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                .border(1.5.dp, borderColor, CircleShape)
                .padding(end = if (hasText) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            state = queryState,
            modifier =
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
                    .then(tvEditing.modifier)
                    .moveFocusVerticallyOnTv(sideways = tvEditing.waitsForOk),
            textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(primary),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions =
                tvEditing.keyboardOptions(
                    if (onSearch != null) KeyboardOptions(imeAction = ImeAction.Search)
                    else KeyboardOptions.Default,
                ),
            onKeyboardAction = { performDefaultAction ->
                if (onSearch != null) onSearch() else performDefaultAction()
            },
            decorator = { innerTextField ->
                Row(
                    modifier = Modifier.padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (!hasText) {
                            Text(
                                text = placeholder,
                                style = textStyle,
                                color = onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
        if (hasText) {
            AfinityIconButton(
                onClick = {
                    queryState.clearText()
                    onClear?.invoke()
                    focusRequester.requestFocus()
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_clear),
                    contentDescription = stringResource(R.string.cd_clear),
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
