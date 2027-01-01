package com.makd.afinity.ui.admin.abs

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.ABS_PROVIDER_ITUNES
import com.makd.afinity.data.models.audiobookshelf.AbsImageFile
import com.makd.afinity.data.models.audiobookshelf.fileUrl
import com.makd.afinity.data.models.audiobookshelf.isAudibleProvider
import com.makd.afinity.data.models.audiobookshelf.originalCoverUrl
import com.makd.afinity.ui.admin.components.AdminCurrentImageCard
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminImageArtwork
import com.makd.afinity.ui.admin.components.AdminImageConfirmButton
import com.makd.afinity.ui.admin.components.AdminImagePreviewSheet
import com.makd.afinity.ui.admin.components.AdminImageRemoveButton
import com.makd.afinity.ui.admin.components.AdminImageSectionLabel
import com.makd.afinity.ui.admin.components.AdminImageShape
import com.makd.afinity.ui.admin.components.AdminImageSize
import com.makd.afinity.ui.admin.components.AdminImageSizes
import com.makd.afinity.ui.admin.components.AdminImageTile
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminResultsHeader
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.AdminSearchButton
import com.makd.afinity.ui.admin.components.AdminSearchButtonSize
import com.makd.afinity.ui.admin.components.AdminSearchFieldGap
import com.makd.afinity.ui.admin.components.AdminSplitLayout
import com.makd.afinity.ui.admin.components.AdminStateMessage
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.admin.components.rememberAdminImageSizes
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityIconButton
import com.makd.afinity.ui.components.AfinityTextField
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.SelectionIndicator
import com.makd.afinity.ui.components.isLandscapeWindow
import com.makd.afinity.ui.components.richtext.linkAddressOrNull
import com.makd.afinity.ui.utils.LocalFullEditingEnabled
import com.makd.afinity.ui.utils.rememberHideKeyboard
import com.makd.afinity.util.formatFileSize

private const val MAX_NARROW_RATIO = 1.3f
private const val MIN_COLUMNS = 2
private val CoverShape = AdminImageShape.SQUARE
private val PageGutter = 16.dp
private val TileGap = 12.dp
private val FileTileWidth = 120.dp

@Composable
fun AbsCoverScreen(onClose: () -> Unit, viewModel: AbsCoverViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sizes = rememberAdminImageSizes()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddress by rememberSaveable { mutableStateOf(false) }
    var showRemove by rememberSaveable { mutableStateOf(false) }

    val message = state.message
    val messageText = message?.let { it.serverText ?: stringResource(it.textRes) }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    if (showAddress) {
        AbsImageAddressDialog(
            confirmLabel = stringResource(R.string.abs_cover_preview),
            onConfirm = { address ->
                showAddress = false
                viewModel.openPreview(AbsCoverPreview.Web(address, provider = null))
            },
            onDismiss = { showAddress = false },
        )
    }

    if (showRemove) {
        AfinityConfirmDialog(
            title = stringResource(R.string.abs_cover_remove_title),
            message = stringResource(R.string.abs_cover_remove_message),
            confirmLabel = stringResource(R.string.action_remove),
            onConfirm = {
                showRemove = false
                viewModel.remove()
            },
            onDismiss = { showRemove = false },
        )
    }

    state.preview?.let { preview ->
        CoverPreview(
            preview = preview,
            state = state,
            sizes = sizes,
            viewModel = viewModel,
            onRemove = {
                viewModel.closePreview()
                showRemove = true
            },
        )
    }

    AdminScaffold(
        title = stringResource(R.string.abs_cover_action),
        onBackClick = null,
        snackbarHostState = snackbarHostState,
        navigationIcon = {
            AfinityTopBarButton(
                onClick = onClose,
                iconRes = R.drawable.ic_close,
                contentDescription = stringResource(R.string.action_close),
            )
        },
    ) { contentPadding ->
        AdminLoadContent(
            data = state.item,
            failed = state.loadFailed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) {
            CoverPage(
                state = state,
                sizes = sizes,
                viewModel = viewModel,
                contentPadding = contentPadding,
                onAddress = { showAddress = true },
                onRemove = { showRemove = true },
            )
        }
    }
}

@Composable
private fun CoverPage(
    state: AbsCoverUiState,
    sizes: AdminImageSizes,
    viewModel: AbsCoverViewModel,
    contentPadding: PaddingValues,
    onAddress: () -> Unit,
    onRemove: () -> Unit,
) {
    val isLandscape = isLandscapeWindow()
    val listState = rememberLazyListState()
    val hideKeyboard = rememberHideKeyboard()
    val ownFiles = state.ownFiles
    val leadingItems = if (isLandscape) 0 else 1
    val searchIndex = leadingItems + if (ownFiles.isEmpty()) 0 else 1

    LaunchedEffect(state.searching) {
        if (state.searching) listState.animateScrollToItem(searchIndex)
    }

    val currentCard: @Composable () -> Unit = {
        CurrentCover(
            state = state,
            sizes = sizes,
            viewModel = viewModel,
            onAddress = onAddress,
            onRemove = onRemove,
        )
    }
    val searchSection: @Composable () -> Unit = {
        if (state.canUpload) {
            SearchSection(
                state = state,
                viewModel = viewModel,
                onSearch = {
                    hideKeyboard()
                    viewModel.search()
                },
            )
        } else {
            AdminNote(text = stringResource(R.string.abs_cover_no_upload_note), modifier = Modifier)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val listWidth = if (isLandscape) maxWidth / 2 else maxWidth
        val columns = columnsFor(listWidth - PageGutter * 2)
        val choices: LazyListScope.() -> Unit = {
            if (ownFiles.isNotEmpty()) {
                item(key = "files") {
                    OwnFiles(files = ownFiles, state = state, sizes = sizes, viewModel = viewModel)
                }
            }
            if (!isLandscape) item(key = "search") { searchSection() }
            coverResults(
                state = state,
                columns = columns,
                sizes = sizes,
                onChoose = {
                    hideKeyboard()
                    viewModel.openPreview(it)
                },
                onRetry = viewModel::search,
            )
        }

        if (isLandscape) {
            AdminSplitLayout(
                pane = {
                    currentCard()
                    searchSection()
                },
                listState = listState,
            ) {
                choices()
                if (ownFiles.isEmpty() && !state.hasSearched) {
                    item(key = "hint") { NothingToShow(canSearch = state.canUpload) }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding =
                    PaddingValues(
                        start = PageGutter,
                        end = PageGutter,
                        top = 8.dp,
                        bottom = adminContentBottomPadding(hasFloatingButton = false),
                    ),
                verticalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                item(key = "current") {
                    Section(title = stringResource(R.string.abs_cover_current)) { currentCard() }
                }
                choices()
            }
        }

        if (state.busy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            )
        }
    }
}

private fun columnsFor(width: Dp): Int =
    ((width + TileGap) / (CoverShape.minCell + TileGap)).toInt().coerceAtLeast(MIN_COLUMNS)

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AdminImageSectionLabel(text = title)
        content()
    }
}

@Composable
private fun CurrentCover(
    state: AbsCoverUiState,
    sizes: AdminImageSizes,
    viewModel: AbsCoverViewModel,
    onAddress: () -> Unit,
    onRemove: () -> Unit,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) viewModel.pick(uri)
        }
    val address = state.item?.originalCoverUrl(viewModel.imageBase)
    val size = sizes[address]
    val canPickFile = state.canUpload && LocalFullEditingEnabled.current

    AdminCurrentImageCard(
        shape = CoverShape,
        enabled = !state.busy,
        resolution = size?.resolution,
        fileSizeBytes = size?.sizeBytes ?: 0,
        emptyMessage =
            stringResource(
                when {
                    canPickFile -> R.string.abs_cover_none_message
                    state.canUpload -> R.string.abs_cover_none_search_message
                    else -> R.string.abs_cover_none_plain_message
                },
            ),
        onUpload = if (canPickFile) ({ picker.launch("image/*") }) else null,
        onPreview = { viewModel.openPreview(AbsCoverPreview.Current) },
        onDelete = if (state.canDelete) onRemove else null,
        extraAction = {
            if (state.canUpload) {
                AfinityIconButton(onClick = onAddress, enabled = !state.busy) {
                    Icon(
                        painterResource(R.drawable.ic_link),
                        contentDescription = stringResource(R.string.cd_abs_cover_address),
                    )
                }
            }
        },
        artwork =
            if (address != null) {
                { MeasuredArtwork(address = address, sizes = sizes) }
            } else {
                null
            },
    )
}

@Composable
private fun MeasuredArtwork(
    address: String,
    sizes: AdminImageSizes,
    model: Any = address,
    onFailed: (() -> Unit)? = null,
) {
    AdminImageArtwork(
        model = model,
        onLoaded = { sizes.measure(address, it) },
        onFailed = onFailed,
    )
}

@Composable
private fun OwnFiles(
    files: List<AbsImageFile>,
    state: AbsCoverUiState,
    sizes: AdminImageSizes,
    viewModel: AbsCoverViewModel,
) {
    val item = state.item ?: return
    val currentLabel = stringResource(R.string.abs_cover_current)
    Section(title = stringResource(R.string.abs_cover_own_files)) {
        CardRow(modifier = Modifier.fillMaxWidth()) {
            items(files, key = { it.ino }) { file ->
                val address = item.fileUrl(viewModel.imageBase, file)
                val resolution = sizes[address]?.resolution
                AdminImageTile(
                    shape = CoverShape,
                    title = resolution ?: file.name,
                    subtitle = file.name.takeIf { resolution != null },
                    enabled = !state.busy,
                    onClick = {
                        viewModel.openPreview(
                            if (state.isCurrent(file)) AbsCoverPreview.Current
                            else AbsCoverPreview.OwnFile(file),
                        )
                    },
                    modifier = Modifier.width(FileTileWidth),
                    overlay = {
                        if (state.isCurrent(file)) {
                            SelectionIndicator(
                                selected = true,
                                modifier =
                                    Modifier.align(Alignment.TopEnd).padding(8.dp).semantics {
                                        contentDescription = currentLabel
                                    },
                            )
                        }
                    },
                ) {
                    MeasuredArtwork(
                        address = address,
                        sizes = sizes,
                        model = rememberFileRequest(address, viewModel.fileAuthorization),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberFileRequest(address: String, authorization: String?): ImageRequest {
    val context = LocalContext.current
    return remember(context, address, authorization) {
        ImageRequest.Builder(context)
            .data(address)
            .apply {
                if (authorization != null) {
                    httpHeaders(
                        NetworkHeaders.Builder().set("Authorization", authorization).build(),
                    )
                }
            }
            .build()
    }
}

@Composable
private fun SearchSection(
    state: AbsCoverUiState,
    viewModel: AbsCoverViewModel,
    onSearch: () -> Unit,
) {
    val keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    val keyboardActions = KeyboardActions(onSearch = { onSearch() })
    Section(title = stringResource(R.string.abs_cover_search_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!state.isPodcast) {
                AdminDropdownField(
                    label = stringResource(R.string.admin_image_fact_provider),
                    valueLabel = state.providerName(state.provider),
                    entries = state.providers.map { it.text to it.value },
                    isSelected = { it == state.provider },
                    onSelect = viewModel::setProvider,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AdminSearchFieldGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AfinityTextField(
                    value = state.title,
                    onValueChange = viewModel::setTitle,
                    label =
                        stringResource(
                            when {
                                state.isPodcast -> R.string.admin_field_title
                                state.provider.isAudibleProvider -> R.string.abs_match_title_or_asin
                                state.provider == ABS_PROVIDER_ITUNES ->
                                    R.string.abs_match_search_term

                                else -> R.string.admin_field_title
                            },
                        ),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                )
                AdminSearchButton(
                    searching = state.searching,
                    enabled = state.canSearch || state.searching,
                    onClick = onSearch,
                    onStop = viewModel::stopSearch,
                )
            }
            if (state.showAuthor) {
                AfinityTextField(
                    value = state.author,
                    onValueChange = viewModel::setAuthor,
                    label = stringResource(R.string.abs_author_label),
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(end = AdminSearchButtonSize + AdminSearchFieldGap),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                )
            }
        }
    }
}

private fun LazyListScope.coverResults(
    state: AbsCoverUiState,
    columns: Int,
    sizes: AdminImageSizes,
    onChoose: (AbsCoverPreview) -> Unit,
    onRetry: () -> Unit,
) {
    if (state.searching || state.results.isNotEmpty()) {
        item(key = "results") {
            Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
                AdminResultsHeader(count = state.results.size)
                if (state.searching) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
    items(state.results.chunked(columns), key = { row -> row.first().url }) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            row.forEach { cover ->
                val provider = state.providerName(cover.provider)
                val resolution = sizes[cover.url]?.resolution
                AdminImageTile(
                    shape = CoverShape,
                    title = resolution ?: provider,
                    subtitle = provider.takeIf { resolution != null },
                    enabled = !state.busy,
                    onClick = { onChoose(AbsCoverPreview.Web(cover.url, provider)) },
                    modifier = Modifier.weight(1f),
                ) {
                    MeasuredArtwork(address = cover.url, sizes = sizes)
                }
            }
            repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
        }
    }
    if (state.searchFailed) {
        item(key = "failed") {
            AdminStateMessage(
                iconRes = R.drawable.ic_cloud_off,
                title = stringResource(R.string.admin_identify_search_failed_title),
                message = stringResource(R.string.admin_identify_search_failed_message),
                actionText = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
    } else if (state.hasSearched && !state.searching && state.results.isEmpty()) {
        item(key = "empty") {
            AdminStateMessage(
                iconRes = R.drawable.ic_photo_search,
                title = stringResource(R.string.admin_images_empty_title),
                message =
                    stringResource(
                        when {
                            state.providersFailed -> R.string.abs_cover_providers_failed
                            state.isPodcast -> R.string.abs_cover_no_results_podcast_hint
                            else -> R.string.abs_cover_no_results_hint
                        },
                    ),
                actionText =
                    if (state.providersFailed) stringResource(R.string.action_retry) else null,
                onAction = if (state.providersFailed) onRetry else null,
            )
        }
    }
}

@Composable
private fun NothingToShow(canSearch: Boolean) {
    AdminStateMessage(
        iconRes = R.drawable.ic_photo_search,
        title =
            stringResource(
                if (canSearch) R.string.abs_cover_search_title
                else R.string.admin_images_empty_title,
            ),
        message =
            stringResource(
                if (canSearch) R.string.abs_cover_search_hint else R.string.abs_cover_no_own_files,
            ),
    )
}

@Composable
private fun CoverPreview(
    preview: AbsCoverPreview,
    state: AbsCoverUiState,
    sizes: AdminImageSizes,
    viewModel: AbsCoverViewModel,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val item = state.item ?: return
    val address =
        when (preview) {
            AbsCoverPreview.Current -> item.originalCoverUrl(viewModel.imageBase)
            is AbsCoverPreview.Web -> preview.url
            is AbsCoverPreview.OwnFile -> item.fileUrl(viewModel.imageBase, preview.file)
            is AbsCoverPreview.Upload -> null
        }
    var isUnreadable by remember(address) { mutableStateOf(false) }
    val size =
        when (preview) {
            is AbsCoverPreview.Upload ->
                AdminImageSize(
                    width = preview.bounds.width,
                    height = preview.bounds.height,
                    sizeBytes = preview.image.bytes.size.toLong(),
                )

            else -> sizes[address]
        }
    val provider = (preview as? AbsCoverPreview.Web)?.provider
    val providerLabel = stringResource(R.string.admin_image_fact_provider)
    val resolutionLabel = stringResource(R.string.admin_image_fact_resolution)
    val sizeLabel = stringResource(R.string.admin_image_fact_size)
    val facts = buildList {
        if (provider != null) add(providerLabel to provider)
        size?.resolution?.let { add(resolutionLabel to it) }
        size?.sizeBytes?.takeIf { it > 0 }?.let { add(sizeLabel to formatFileSize(context, it)) }
    }
    val ratio = size?.ratio ?: CoverShape.ratio

    AdminImagePreviewSheet(
        ratio = ratio,
        isNarrow = ratio < MAX_NARROW_RATIO,
        facts = facts,
        onDismiss = viewModel::closePreview,
        artwork = {
            when {
                preview is AbsCoverPreview.Upload -> AdminImageArtwork(model = preview.image.bytes)
                address == null || isUnreadable -> AdminImageArtwork(model = null)
                else ->
                    MeasuredArtwork(
                        address = address,
                        sizes = sizes,
                        model =
                            if (preview is AbsCoverPreview.OwnFile) {
                                rememberFileRequest(address, viewModel.fileAuthorization)
                            } else {
                                address
                            },
                        onFailed = { isUnreadable = true },
                    )
            }
        },
    ) {
        if (preview == AbsCoverPreview.Current) {
            if (state.canDelete) {
                AdminImageRemoveButton(enabled = !state.busy, onClick = onRemove)
            }
        } else {
            AdminImageConfirmButton(
                label = stringResource(R.string.admin_image_use),
                notes =
                    buildList {
                        if (isUnreadable) add(stringResource(R.string.abs_cover_not_shown))
                        if (item.hasCover) {
                            add(stringResource(R.string.admin_image_replaces_current))
                        }
                    },
                enabled = !state.busy,
                onClick = viewModel::usePreview,
            )
        }
    }
}

@Composable
internal fun AbsImageAddressDialog(
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val address = linkAddressOrNull(text)?.takeIf { it.startsWith("http", ignoreCase = true) }
    AfinityConfirmDialog(
        title = stringResource(R.string.abs_cover_address_title),
        message = null,
        confirmLabel = confirmLabel,
        destructive = false,
        enabled = address != null,
        onConfirm = { address?.let(onConfirm) },
        onDismiss = onDismiss,
        extra = {
            AfinityTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.rich_text_link_address),
                placeholder = stringResource(R.string.abs_cover_address_example),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
        },
    )
}
