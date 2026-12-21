package com.makd.afinity.ui.components.filter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.rememberSyncedTextFieldState
import com.makd.afinity.ui.utils.editWithOkOnTv
import com.makd.afinity.ui.utils.skipFocusOnTv
import com.makd.afinity.ui.utils.tvFocusIndication
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Modifier.noRippleClickable(
    focusShape: Shape? = null,
    focusOutset: Dp = 0.dp,
    onClick: () -> Unit,
): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = tvFocusIndication(shape = focusShape, horizontalOutset = focusOutset),
        onClick = onClick,
    )
}

@Composable
fun FilterSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
fun FilterAccordionSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .noRippleClickable(focusOutset = 8.dp, onClick = onToggle)
                    .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) { content() }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun <T> SearchableChipMultiSelect(
    label: String?,
    placeholder: String,
    query: String,
    onQueryChange: (String) -> Unit,
    suggestions: List<T>,
    suggestionLabel: (T) -> String,
    onSuggestionSelected: (T) -> Unit,
    selected: List<T>,
    selectedLabel: (T) -> String,
    onRemoveSelected: (T) -> Unit,
    onClearAll: () -> Unit,
    collapseOnSelect: Boolean = false,
    showSuggestionsInitially: Boolean = false,
) {
    var expanded by remember { mutableStateOf(showSuggestionsInitially) }
    var editing by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val wholeBringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val isLandscape = isLandscapeWindow()

    val showingSuggestions = expanded && suggestions.isNotEmpty()
    var suggestionsScrollArmed by remember { mutableStateOf(!showSuggestionsInitially) }
    LaunchedEffect(showingSuggestions, editing) {
        if (!showingSuggestions) {
            suggestionsScrollArmed = true
            return@LaunchedEffect
        }
        if (editing || suggestionsScrollArmed) {
            delay(300.milliseconds)
            wholeBringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(editing) {
        if (editing) {
            focusRequester.requestFocus()
            keyboardController?.show()
            delay(150.milliseconds)
            bringIntoViewRequester.bringIntoView()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(wholeBringIntoViewRequester),
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border =
                if (expanded || editing) {
                    BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.primary)
                } else null,
            modifier = Modifier.fillMaxWidth().bringIntoViewRequester(bringIntoViewRequester),
        ) {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .skipFocusOnTv()
                        .noRippleClickable {
                            if (editing) {
                                editing = false
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                expanded = true
                            } else {
                                expanded = !expanded
                            }
                        }
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    selected.forEach { item ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveSelected(item) },
                            label = {
                                Text(
                                    text = selectedLabel(item),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }

                    val queryState = rememberSyncedTextFieldState(query, onQueryChange)
                    BasicTextField(
                        state = queryState,
                        readOnly = !editing,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle =
                            MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { focusManager.clearFocus() },
                        modifier =
                            Modifier.widthIn(min = 72.dp)
                                .heightIn(min = 48.dp)
                                .focusRequester(focusRequester)
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        hadFocus = true
                                        expanded = true
                                        coroutineScope.launch {
                                            delay(150.milliseconds)
                                            bringIntoViewRequester.bringIntoView()
                                        }
                                    } else if (hadFocus || !showSuggestionsInitially) {
                                        hadFocus = false
                                        editing = false
                                        if (!showSuggestionsInitially) expanded = false
                                    }
                                }
                                .editWithOkOnTv(editing) { editing = true },
                        decorator = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty() && selected.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }

                IconButton(
                    onClick = {
                        expanded = true
                        if (editing) {
                            editing = false
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        } else {
                            editing = true
                        }
                    },
                ) {
                    Icon(
                        painter =
                            painterResource(
                                id =
                                    if (editing) R.drawable.ic_keyboard_up
                                    else R.drawable.ic_keyboard_down,
                            ),
                        contentDescription = stringResource(R.string.cd_toggle_keyboard),
                    )
                }

                if (selected.isNotEmpty()) {
                    IconButton(onClick = onClearAll) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_clear),
                            contentDescription = stringResource(R.string.discover_filter_clear_all),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && suggestions.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .heightIn(max = if (isLandscape) 130.dp else 220.dp),
            ) {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(items = suggestions) { suggestion ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = suggestionLabel(suggestion),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                            onClick = {
                                onSuggestionSelected(suggestion)
                                onQueryChange("")
                                if (collapseOnSelect) {
                                    expanded = false
                                    editing = false
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
