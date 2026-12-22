package com.makd.afinity.ui.audiobookshelf.player.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.Bookmark
import com.makd.afinity.ui.components.AfinityActionMenu
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.components.formatClockSeconds
import com.makd.afinity.ui.player.components.PlayerSheet
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.rowClickWithTvMenu

@Composable
fun BookmarksSheet(
    bookmarks: List<Bookmark>,
    isLoading: Boolean,
    currentTimeSeconds: Double,
    onSeekToBookmark: (Bookmark) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
    onCreateBookmark: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTelevision = LocalIsTelevision.current
    var showTitleInput by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var menuBookmark by remember { mutableStateOf<Bookmark?>(null) }

    PlayerSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.abs_bookmarks_title),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().imePadding().padding(bottom = 28.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.abs_bookmarks_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            if (!isLoading && bookmarks.isEmpty()) {
                Text(
                    text = stringResource(R.string.abs_bookmarks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }

            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(bookmarks, key = { it.time }) { bookmark ->
                    val isCurrent = kotlin.math.abs(bookmark.time - currentTimeSeconds) < 1.0
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .rowClickWithTvMenu(
                                    onClick = { onSeekToBookmark(bookmark) },
                                    onOpenMenu = { menuBookmark = bookmark },
                                    phoneIndication = LocalIndication.current,
                                )
                                .background(
                                    if (isCurrent)
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .padding(start = 24.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier.size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bookmark_filled),
                                contentDescription = null,
                                tint =
                                    if (isCurrent) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Spacer(modifier = Modifier.size(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text =
                                    bookmark.title.ifBlank {
                                        stringResource(R.string.abs_bookmark_untitled)
                                    },
                                style =
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight =
                                            if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                color =
                                    if (isCurrent) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatClockSeconds(bookmark.time),
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }

                        if (isTelevision) {
                            Box {
                                AfinityActionMenu(
                                    expanded = menuBookmark == bookmark,
                                    onDismissRequest = { menuBookmark = null },
                                    actions =
                                        listOf(
                                            DetailMenuAction(
                                                label =
                                                    stringResource(R.string.abs_bookmark_delete),
                                                iconRes = R.drawable.ic_delete,
                                                onClick = { onDeleteBookmark(bookmark) },
                                                destructive = true,
                                            ),
                                        ),
                                )
                            }
                        } else {
                            IconButton(onClick = { onDeleteBookmark(bookmark) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_delete),
                                    contentDescription =
                                        stringResource(R.string.abs_bookmark_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (showTitleInput) {
                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    AfinityTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = stringResource(R.string.abs_bookmark_title_hint),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                showTitleInput = false
                                title = ""
                            },
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Button(
                            enabled = title.isNotBlank(),
                            onClick = {
                                onCreateBookmark(title.trim())
                                showTitleInput = false
                                title = ""
                            },
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    Button(
                        onClick = {
                            val timeTitle = formatClockSeconds(currentTimeSeconds)
                            if (isTelevision) {
                                onCreateBookmark(timeTitle)
                            } else {
                                title = timeTitle
                                showTitleInput = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text =
                                stringResource(
                                    R.string.abs_bookmark_add_at_fmt,
                                    formatClockSeconds(currentTimeSeconds),
                                ),
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}
