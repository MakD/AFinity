package com.makd.afinity.ui.admin.abs

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsFeedKind
import com.makd.afinity.data.models.audiobookshelf.AbsNewRssFeed
import com.makd.afinity.data.models.audiobookshelf.AbsRssFeed
import com.makd.afinity.data.models.audiobookshelf.absFeedPath
import com.makd.afinity.data.models.audiobookshelf.toFeedSlug
import com.makd.afinity.ui.admin.components.AdminCodeBox
import com.makd.afinity.ui.admin.components.AdminFieldHeader
import com.makd.afinity.ui.admin.components.AdminWarning
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinitySwitchRow
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.DetailMenuAction
import com.makd.afinity.ui.settings.servers.components.SessionSheetHost
import com.makd.afinity.ui.utils.IntentUtils
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.util.isHttpsAddress
import com.makd.afinity.util.isLocalAddress
import com.makd.afinity.util.logging.LogClipboard
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val COPIED_TIME = 1_500.milliseconds

@get:StringRes
internal val AbsFeedKind.labelRes: Int
    get() =
        when (this) {
            AbsFeedKind.ITEM -> R.string.abs_feeds_kind_item
            AbsFeedKind.SERIES -> R.string.abs_tab_series
            AbsFeedKind.COLLECTION -> R.string.custom_sections_source_collection
        }

@Composable
internal fun rssFeedMenuAction(onClick: () -> Unit): DetailMenuAction =
    DetailMenuAction(
        label = stringResource(R.string.abs_feeds_action),
        iconRes = R.drawable.ic_rss,
        onClick = onClick,
    )

@Composable
internal fun AbsRssFeedPanels(
    controller: AbsRssFeedController,
    name: String,
    hasUndatedEpisodes: Boolean = false,
) {
    val state by controller.state.collectAsStateWithLifecycle()

    when (state.panel) {
        null -> Unit
        AbsRssFeedPanel.OPEN ->
            OpenRssFeedDialog(
                state = state,
                defaultSlug = controller.target.id,
                name = name,
                hasUndatedEpisodes = hasUndatedEpisodes,
                onConfirm = controller::open,
                onDismiss = controller::dismiss,
            )
        AbsRssFeedPanel.DETAILS ->
            state.feed?.let { feed ->
                AbsRssFeedSheet(
                    feed = feed,
                    address = state.address,
                    canClose = state.canManage,
                    onClose = controller::askToClose,
                    onDismiss = controller::dismiss,
                )
            }
        AbsRssFeedPanel.CLOSE ->
            CloseRssFeedDialog(
                name = name,
                working = state.isBusy,
                error = state.error,
                onConfirm = controller::close,
                onDismiss = controller::dismiss,
            )
    }
}

@Composable
private fun OpenRssFeedDialog(
    state: AbsRssFeedUiState,
    defaultSlug: String,
    name: String,
    hasUndatedEpisodes: Boolean,
    onConfirm: (AbsNewRssFeed) -> Unit,
    onDismiss: () -> Unit,
) {
    var typedSlug by rememberSaveable { mutableStateOf(defaultSlug) }
    var isHidden by rememberSaveable { mutableStateOf(true) }
    var ownerName by rememberSaveable { mutableStateOf("") }
    var ownerEmail by rememberSaveable { mutableStateOf("") }
    val slug = typedSlug.toFeedSlug()
    val isUsed = slug.isNotEmpty() && slug == state.usedSlug

    AfinityConfirmDialog(
        title = stringResource(R.string.abs_feeds_open_title),
        subject = name,
        message = stringResource(R.string.abs_feeds_open_message),
        confirmLabel = stringResource(R.string.abs_feeds_open_confirm),
        destructive = false,
        enabled = slug.isNotEmpty() && !isUsed,
        working = state.isBusy,
        warning = state.error?.text(),
        onConfirm = {
            onConfirm(
                AbsNewRssFeed(
                    serverAddress = state.address,
                    slug = slug,
                    isHidden = isHidden,
                    ownerName = ownerName.trim(),
                    ownerEmail = ownerEmail.trim(),
                ),
            )
        },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = typedSlug,
                onValueChange = { typedSlug = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_feeds_slug),
                enabled = !state.isBusy,
                isError = isUsed,
                supportingText =
                    if (isUsed) stringResource(R.string.abs_feeds_slug_used)
                    else state.address + absFeedPath(slug),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            AfinitySwitchRow(
                checked = isHidden,
                onCheckedChange = { isHidden = it },
                enabled = !state.isBusy,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.abs_feeds_hide),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.abs_feeds_hide_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AfinityTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_feeds_owner_name_optional),
                enabled = !state.isBusy,
            )
            AfinityTextField(
                value = ownerEmail,
                onValueChange = { ownerEmail = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.abs_feeds_owner_email_optional),
                enabled = !state.isBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            if (isLocalAddress(state.address)) {
                AdminWarning(text = stringResource(R.string.abs_feeds_warning_home))
            }
            if (!isHttpsAddress(state.address)) {
                AdminWarning(text = stringResource(R.string.abs_feeds_warning_http))
            }
            if (hasUndatedEpisodes) {
                AdminWarning(text = stringResource(R.string.abs_feeds_warning_no_date))
            }
        },
    )
}

@Composable
internal fun CloseRssFeedDialog(
    name: String,
    working: Boolean,
    error: AbsCommandError?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_feeds_close_title),
        subject = name,
        message = stringResource(R.string.abs_feeds_close_message),
        confirmLabel = stringResource(R.string.abs_feeds_close),
        working = working,
        warning = error?.text(),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun AbsRssFeedSheet(
    feed: AbsRssFeed,
    address: String,
    canClose: Boolean,
    onClose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = feed.displayTitle()

    SessionSheetHost(title = title, onDismiss = onDismiss) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            item(key = "facts") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FeedHeader(title = title, kind = feed.kind)
                    AdminCodeBox(text = address + feed.feedPath)
                    if (!LocalIsTelevision.current) {
                        AbsAddressActions(
                            address = address + feed.feedPath,
                            clipboardLabel = stringResource(R.string.abs_feeds_action),
                        )
                    }
                    FeedFacts(feed = feed)
                }
            }
            if (feed.episodes.isNotEmpty()) {
                item(key = "episodes") {
                    AdminFieldHeader(
                        title = stringResource(R.string.section_episodes),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(items = feed.episodes) { episode ->
                    Text(
                        text = episode.title ?: stringResource(R.string.unknown_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            if (canClose) {
                item(key = "close") {
                    AbsDangerButton(
                        label = stringResource(R.string.abs_feeds_close),
                        onClick = onClose,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun AbsRssFeed.displayTitle(): String =
    meta.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.unknown_title)

@Composable
private fun FeedHeader(title: String, kind: AbsFeedKind?) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text =
                listOfNotNull(
                        stringResource(R.string.abs_feeds_action),
                        kind?.let { stringResource(it.labelRes) },
                    )
                    .joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun AbsAddressActions(address: String, clipboardLabel: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_TIME)
            copied = false
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FeedAddressButton(
            label =
                stringResource(if (copied) R.string.media_info_copied else R.string.action_copy),
            iconRes = if (copied) R.drawable.ic_circle_check else R.drawable.ic_clipboard,
            onClick = {
                scope.launch {
                    LogClipboard.copy(context, clipboardLabel, address)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) copied = true
                }
            },
            modifier = Modifier.weight(1f),
        )
        FeedAddressButton(
            label = stringResource(R.string.photo_action_share),
            iconRes = R.drawable.ic_share,
            onClick = { IntentUtils.shareText(context, address) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FeedAddressButton(
    label: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label)
    }
}

@Composable
private fun FeedFacts(feed: AbsRssFeed) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SessionFact(
            label = R.string.abs_feeds_directories,
            value =
                stringResource(
                    if (feed.meta.isHidden) R.string.abs_feeds_directories_hidden
                    else R.string.abs_feeds_directories_listed,
                ),
        )
        feed.meta.ownerName
            ?.takeIf { it.isNotBlank() }
            ?.let { SessionFact(label = R.string.abs_feeds_owner_name, value = it) }
        feed.meta.ownerEmail
            ?.takeIf { it.isNotBlank() }
            ?.let { SessionFact(label = R.string.abs_feeds_owner_email, value = it) }
        feed.entityUpdatedAt?.let {
            SessionFact(label = R.string.abs_session_last_update, value = absMomentLabel(it))
        }
    }
}
