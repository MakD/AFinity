package com.makd.afinity.ui.admin.images

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.admin.ItemImage
import com.makd.afinity.ui.admin.components.AdminCurrentImageCard
import com.makd.afinity.ui.admin.components.AdminImageArtwork
import com.makd.afinity.ui.admin.components.AdminImageConfirmButton
import com.makd.afinity.ui.admin.components.AdminImagePreviewSheet
import com.makd.afinity.ui.admin.components.AdminImageRemoveButton
import com.makd.afinity.ui.admin.components.AdminImageSectionLabel
import com.makd.afinity.ui.admin.components.AdminImageShape
import com.makd.afinity.ui.admin.components.AdminImageTile
import com.makd.afinity.ui.admin.components.AdminImageTileShape
import com.makd.afinity.ui.admin.components.imageResolutionText
import com.makd.afinity.ui.components.AFinitySnackbarHost
import com.makd.afinity.ui.components.AfinityCircleCheckbox
import com.makd.afinity.ui.components.AfinityConfirmDialog
import com.makd.afinity.ui.components.AfinityErrorBanner
import com.makd.afinity.ui.components.AfinityOptionMenuItem
import com.makd.afinity.ui.components.AfinityScreen
import com.makd.afinity.ui.components.AfinitySegmentedTabs
import com.makd.afinity.ui.components.AfinityTopAppBarTitle
import com.makd.afinity.ui.components.AfinityTopBar
import com.makd.afinity.ui.components.AfinityTopBarButton
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.components.EmptyState
import com.makd.afinity.ui.components.MediaCountBadge
import com.makd.afinity.ui.components.SegmentedTab
import com.makd.afinity.ui.components.playerClearance
import com.makd.afinity.ui.components.rememberRatingMetadataScale
import com.makd.afinity.ui.utils.LocalFullEditingEnabled
import com.makd.afinity.util.formatFileSize
import java.util.Locale
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val LOGO = "Logo"

private fun imageShape(imageType: String, images: List<ItemImage>): AdminImageShape =
    when (imageType) {
        "Backdrop",
        "Thumb",
        "Art",
        "Logo",
        "Screenshot",
        "Menu",
        "Chapter" -> AdminImageShape.LANDSCAPE

        "Banner" -> AdminImageShape.BANNER
        "Disc" -> AdminImageShape.SQUARE
        else -> {
            val sample = images.firstOrNull { it.width > 0 && it.height > 0 }
            val ratio = sample?.let { it.width.toFloat() / it.height }
            when {
                ratio == null -> AdminImageShape.PORTRAIT
                ratio > 1.3f -> AdminImageShape.LANDSCAPE
                ratio > 0.85f -> AdminImageShape.SQUARE
                else -> AdminImageShape.PORTRAIT
            }
        }
    }

private fun resolutionText(image: ItemImage): String? =
    imageResolutionText(image.width, image.height)

private fun ratingText(image: ItemImage, rating: Double): String =
    if (image.ratingIsLikes) rating.toInt().toString() else String.format(Locale.US, "%.1f", rating)

private fun languageName(code: String): String =
    Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault()).ifBlank { code }

@Composable
private fun imageTypeLabel(imageType: String): String =
    when (imageType) {
        "Primary" -> stringResource(R.string.admin_image_type_primary)
        "Backdrop" -> stringResource(R.string.admin_image_type_backdrop)
        "Logo" -> stringResource(R.string.admin_image_type_logo)
        "Thumb" -> stringResource(R.string.admin_image_type_thumb)
        "Banner" -> stringResource(R.string.admin_image_type_banner)
        "Art" -> stringResource(R.string.admin_image_type_art)
        "Disc" -> stringResource(R.string.admin_image_type_disc)
        else -> imageType
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditImagesScreen(
    onNavigateUp: () -> Unit,
    onChangeMade: () -> Unit = {},
    viewModel: EditImagesViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnChangeMade by rememberUpdatedState(onChangeMade)
    val gridState = rememberLazyGridState()
    val fullEditing = LocalFullEditingEnabled.current
    var imageToDelete by remember { mutableStateOf<ItemImage?>(null) }
    var previewImage by remember { mutableStateOf<ItemImage?>(null) }

    val imagePicker =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) {
            uri: Uri? ->
            if (uri != null) viewModel.uploadImage(uri)
        }

    val shape =
        remember(uiState.selectedType, uiState.currentImages, uiState.candidates) {
            imageShape(uiState.selectedType, uiState.currentImages + uiState.candidates)
        }

    val message = uiState.message
    val messageText = message?.let { stringResource(it.textRes) }
    LaunchedEffect(message) {
        if (message != null && messageText != null) {
            if (message.isSuccess) currentOnChangeMade()
            snackbarHostState.showSnackbar(messageText)
            viewModel.consumeMessage()
        }
    }

    LaunchedEffect(uiState.selectedType) { gridState.scrollToItem(0) }

    imageToDelete?.let { image ->
        AfinityConfirmDialog(
            title = stringResource(R.string.admin_delete_image_title),
            message = stringResource(R.string.admin_delete_image_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteImage(image)
                imageToDelete = null
            },
            onDismiss = { imageToDelete = null },
        )
    }

    previewImage?.let { image ->
        ImagePreviewSheet(
            image = image,
            shape = shape,
            replacesCurrent = !uiState.allowsMultiple && uiState.currentImages.isNotEmpty(),
            addsToList = uiState.allowsMultiple,
            fromSeries = uiState.showSeriesImages,
            enabled = !uiState.busy,
            onConfirm = {
                previewImage = null
                viewModel.applyRemoteImage(image)
            },
            onRemove = {
                previewImage = null
                imageToDelete = image
            },
            onDismiss = { previewImage = null },
        )
    }

    AfinityScreen(
        topBar = { backgroundOpacity ->
            AfinityTopBar(
                title = { AfinityTopAppBarTitle(stringResource(R.string.admin_edit_images_title)) },
                navigationIcon = {
                    AfinityTopBarButton(
                        onClick = onNavigateUp,
                        iconRes = R.drawable.ic_close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                },
                backgroundOpacity = backgroundOpacity,
            )
        },
        snackbarHost = { AFinitySnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (uiState.types.size > 1) {
                ImageTypeTabs(
                    types = uiState.types,
                    selectedType = uiState.selectedType,
                    counts = uiState.typeCounts,
                    onSelect = viewModel::selectType,
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = shape.minCell),
                    state = gridState,
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 16.dp + playerClearance(),
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        CurrentSection(
                            uiState = uiState,
                            shape = shape,
                            onUpload =
                                if (fullEditing) ({ imagePicker.launch("image/*") }) else null,
                            onPreview = { previewImage = it },
                            onDelete = { imageToDelete = it },
                            onMove = viewModel::moveImage,
                            onRetry = viewModel::loadServerImages,
                        )
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ProviderFilters(
                            uiState = uiState,
                            onIncludeAllLanguages = viewModel::setIncludeAllLanguages,
                            onShowSeriesImages = viewModel::setShowSeriesImages,
                            onSelectProvider = viewModel::selectProvider,
                            onSelectSort = viewModel::selectSort,
                        )
                    }

                    when {
                        uiState.remoteLoading ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                        uiState.remoteFailed ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SectionMessage(
                                    icon = painterResource(R.drawable.ic_cloud_off),
                                    title = stringResource(R.string.admin_images_load_failed_title),
                                    message =
                                        stringResource(R.string.admin_images_load_failed_message),
                                    actionText = stringResource(R.string.action_retry),
                                    onAction = viewModel::loadRemoteImages,
                                )
                            }

                        uiState.candidates.isEmpty() ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                NoCandidates(
                                    uiState = uiState,
                                    onShowSeriesImages = { viewModel.setShowSeriesImages(true) },
                                    onShowAllLanguages = { viewModel.setIncludeAllLanguages(true) },
                                )
                            }

                        else ->
                            items(uiState.candidates) { image ->
                                CandidateTile(
                                    image = image,
                                    shape = shape,
                                    showLanguage = uiState.includeAllLanguages,
                                    onClick = { if (!uiState.busy) previewImage = image },
                                )
                            }
                    }
                }

                if (uiState.busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageTypeTabs(
    types: List<String>,
    selectedType: String,
    counts: Map<String, Int>,
    onSelect: (String) -> Unit,
) {
    val selectedIndex = types.indexOf(selectedType).coerceAtLeast(0)
    AfinitySegmentedTabs(
        tabs = types.map { SegmentedTab(label = imageTypeLabel(it), count = counts[it]) },
        selectedIndex = selectedIndex,
        onSelect = { onSelect(types[it]) },
        modifier = Modifier.padding(vertical = 8.dp),
        scrollable = true,
    )
}

@Composable
private fun CurrentSection(
    uiState: EditImagesUiState,
    shape: AdminImageShape,
    onUpload: (() -> Unit)?,
    onPreview: (ItemImage) -> Unit,
    onDelete: (ItemImage) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRetry: () -> Unit,
) {
    val images = uiState.currentImages
    val showStrip =
        uiState.allowsMultiple &&
            images.isNotEmpty() &&
            !uiState.serverLoading &&
            !uiState.serverFailed

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdminImageSectionLabel(
                text = stringResource(R.string.admin_images_on_server),
                modifier = Modifier.weight(1f),
            )
            if (showStrip && onUpload != null) {
                TextButton(onClick = onUpload, enabled = !uiState.busy) {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.admin_upload_image))
                }
            }
        }

        when {
            uiState.serverLoading ->
                Box(
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }

            uiState.serverFailed ->
                AfinityErrorBanner(
                    message = stringResource(R.string.admin_images_load_failed_title),
                    onAction = onRetry,
                )
            showStrip -> {
                CurrentImageStrip(
                    images = images,
                    shape = shape,
                    canReorder = uiState.canReorder && !uiState.busy,
                    enabled = !uiState.busy,
                    onPreview = onPreview,
                    onMove = onMove,
                )
                if (uiState.canReorder && LocalFullEditingEnabled.current) {
                    Text(
                        text = stringResource(R.string.admin_images_reorder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }

            else ->
                CurrentImageCard(
                    image = images.firstOrNull(),
                    shape = shape,
                    enabled = !uiState.busy,
                    onUpload = onUpload,
                    onPreview = onPreview,
                    onDelete = onDelete,
                )
        }
    }
}

@Composable
private fun CurrentImageCard(
    image: ItemImage?,
    shape: AdminImageShape,
    enabled: Boolean,
    onUpload: (() -> Unit)?,
    onPreview: (ItemImage) -> Unit,
    onDelete: (ItemImage) -> Unit,
) {
    AdminCurrentImageCard(
        shape = shape,
        enabled = enabled,
        resolution = image?.let(::resolutionText),
        fileSizeBytes = image?.fileSize ?: 0,
        emptyMessage =
            stringResource(
                if (onUpload != null) R.string.admin_images_none_message
                else R.string.admin_images_none_choose_message,
            ),
        onUpload = onUpload,
        onPreview = if (image != null) ({ onPreview(image) }) else null,
        onDelete = if (image != null) ({ onDelete(image) }) else null,
        artwork =
            if (image != null) {
                { AdminImageArtwork(model = image.url, fit = image.imageType == LOGO) }
            } else {
                null
            },
    )
}

@Composable
private fun CurrentImageStrip(
    images: List<ItemImage>,
    shape: AdminImageShape,
    canReorder: Boolean,
    enabled: Boolean,
    onPreview: (ItemImage) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    var ordered by remember(images) { mutableStateOf(images) }
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragTo by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val reorderState =
        rememberReorderableLazyListState(listState) { from, to ->
            if (dragFrom == null) dragFrom = from.index
            dragTo = to.index
            ordered = ordered.toMutableList().apply { add(to.index, removeAt(from.index)) }
        }
    val tileWidth = if (shape.ratio > 1f) 176.dp else 120.dp

    CardRow(state = listState, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(ordered, key = { _, image -> image.url ?: image.hashCode() }) { index, image ->
            ReorderableItem(reorderState, key = image.url ?: image.hashCode()) { isDragging ->
                val elevation by
                    animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "drag_elev")
                Column(
                    modifier =
                        Modifier.width(tileWidth)
                            .longPressDraggableHandle(
                                enabled = canReorder,
                                onDragStopped = {
                                    val from = dragFrom
                                    val to = dragTo
                                    dragFrom = null
                                    dragTo = null
                                    if (from != null && to != null && from != to) onMove(from, to)
                                },
                            ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .aspectRatio(shape.ratio)
                                .shadow(elevation, AdminImageTileShape)
                                .clip(AdminImageTileShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(enabled = enabled) { onPreview(image) },
                    ) {
                        AdminImageArtwork(model = image.url)
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier =
                                Modifier.padding(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = resolutionText(image).orEmpty(),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderFilters(
    uiState: EditImagesUiState,
    onIncludeAllLanguages: (Boolean) -> Unit,
    onShowSeriesImages: (Boolean) -> Unit,
    onSelectProvider: (String?) -> Unit,
    onSelectSort: (ImageSort) -> Unit,
) {
    val allProviders = stringResource(R.string.admin_images_all_providers)
    val sortEntries =
        listOf(
            stringResource(R.string.admin_images_sort_recommended) to ImageSort.RECOMMENDED,
            stringResource(R.string.admin_images_sort_largest) to ImageSort.LARGEST,
        )

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AdminImageSectionLabel(
                text = stringResource(R.string.admin_images_from_providers),
                modifier = Modifier.weight(1f),
            )
            if (uiState.candidates.isNotEmpty()) {
                Text(
                    text = uiState.candidates.size.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AfinityCircleCheckbox(
                    label = stringResource(R.string.admin_include_all_languages),
                    checked = uiState.includeAllLanguages,
                    onCheckedChange = onIncludeAllLanguages,
                )
                if (uiState.canShowSeriesImages) {
                    AfinityCircleCheckbox(
                        label = stringResource(R.string.admin_show_series_images),
                        checked = uiState.showSeriesImages,
                        onCheckedChange = onShowSeriesImages,
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DropdownChip(
                    label = uiState.provider ?: allProviders,
                    selected = uiState.provider != null,
                    entries =
                        listOf<Pair<String, String?>>(allProviders to null) +
                            uiState.providers.map { it to it },
                    isSelected = { it == uiState.provider },
                    onSelect = onSelectProvider,
                )
                DropdownChip(
                    label = sortEntries.first { it.second == uiState.sort }.first,
                    selected = uiState.sort != ImageSort.RECOMMENDED,
                    entries = sortEntries,
                    isSelected = { it == uiState.sort },
                    onSelect = onSelectSort,
                )
            }
        }
    }
}

@Composable
private fun imageChipColors() =
    FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

@Composable
private fun <T> DropdownChip(
    label: String,
    selected: Boolean,
    entries: List<Pair<String, T>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    painterResource(R.drawable.ic_keyboard_arrow_down),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            shape = CircleShape,
            border = null,
            colors = imageChipColors(),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            entries.forEach { (entryLabel, value) ->
                AfinityOptionMenuItem(
                    text = entryLabel,
                    selected = isSelected(value),
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CandidateTile(
    image: ItemImage,
    shape: AdminImageShape,
    showLanguage: Boolean,
    onClick: () -> Unit,
) {
    val ratingScale = rememberRatingMetadataScale()
    val resolution = resolutionText(image)
    val provider = image.providerName?.takeIf { it.isNotBlank() }
    val language = image.language?.takeIf { it.isNotBlank() }?.uppercase()
    val rating = image.communityRating?.takeIf { it > 0.0 }
    val subtitle = provider.takeIf { resolution != null }

    AdminImageTile(
        shape = shape,
        title = resolution ?: provider.orEmpty(),
        subtitle = subtitle,
        onClick = onClick,
        overlay = {
            if (showLanguage && language != null) {
                MediaCountBadge(
                    text = language,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        },
        trailing = { metadataStyle ->
            if (subtitle != null && rating != null) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (rating != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (image.ratingIsLikes) {
                        Icon(
                            painterResource(R.drawable.ic_favorite_filled),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(ratingScale.rtIconSize),
                        )
                    } else {
                        Icon(
                            painterResource(R.drawable.ic_community_rating),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(ratingScale.rtIconSize),
                        )
                    }
                    Text(
                        text = ratingText(image, rating),
                        style = metadataStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        },
    ) {
        AdminImageArtwork(model = image.url, fit = image.imageType == LOGO)
    }
}

@Composable
private fun NoCandidates(
    uiState: EditImagesUiState,
    onShowSeriesImages: () -> Unit,
    onShowAllLanguages: () -> Unit,
) {
    val offersSeries = uiState.canShowSeriesImages && !uiState.showSeriesImages
    val offersLanguages = !uiState.includeAllLanguages
    val seriesAction = stringResource(R.string.admin_images_show_series) to onShowSeriesImages
    val languageAction =
        stringResource(R.string.admin_images_show_all_languages) to onShowAllLanguages
    val action =
        when {
            offersSeries -> seriesAction
            offersLanguages -> languageAction
            else -> null
        }
    val secondAction = languageAction.takeIf { offersSeries && offersLanguages }

    SectionMessage(
        icon = painterResource(R.drawable.ic_photo_search),
        title = stringResource(R.string.admin_images_empty_title),
        message =
            stringResource(
                when {
                    offersSeries && offersLanguages ->
                        R.string.admin_images_empty_series_language_message

                    offersSeries -> R.string.admin_images_empty_series_message
                    offersLanguages -> R.string.admin_images_empty_language_message
                    else -> R.string.admin_images_empty_message
                },
            ),
        actionText = action?.first,
        onAction = action?.second,
        secondActionText = secondAction?.first,
        onSecondAction = secondAction?.second,
    )
}

@Composable
private fun SectionMessage(
    icon: Painter,
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    secondActionText: String? = null,
    onSecondAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(
            icon = icon,
            title = title,
            message = message,
            badgeSize = 72.dp,
            iconSize = 32.dp,
        )
        if (actionText != null && onAction != null) {
            Button(
                onClick = onAction,
                colors =
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = actionText, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (secondActionText != null && onSecondAction != null) {
            TextButton(onClick = onSecondAction) { Text(text = secondActionText) }
        }
    }
}

@Composable
private fun ImagePreviewSheet(
    image: ItemImage,
    shape: AdminImageShape,
    replacesCurrent: Boolean,
    addsToList: Boolean,
    fromSeries: Boolean,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ratio =
        if (image.width > 0 && image.height > 0) image.width.toFloat() / image.height
        else shape.ratio
    val fit = image.imageType == LOGO

    val providerLabel = stringResource(R.string.admin_image_fact_provider)
    val resolutionLabel = stringResource(R.string.admin_image_fact_resolution)
    val ratingLabel = stringResource(R.string.admin_image_fact_rating)
    val likesLabel = stringResource(R.string.admin_image_fact_likes)
    val languageLabel = stringResource(R.string.admin_image_fact_language)
    val sizeLabel = stringResource(R.string.admin_image_fact_size)
    val facts =
        remember(image) {
            buildList {
                image.providerName?.let { add(providerLabel to it) }
                resolutionText(image)?.let { add(resolutionLabel to it) }
                image.communityRating
                    ?.takeIf { it > 0.0 }
                    ?.let { rating ->
                        if (image.ratingIsLikes) {
                            add(likesLabel to ratingText(image, rating))
                        } else {
                            val votes = image.voteCount?.takeIf { it > 0 }?.let { " ($it)" }
                            add(ratingLabel to ratingText(image, rating) + votes.orEmpty())
                        }
                    }
                image.language
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(languageLabel to languageName(it)) }
                if (image.fileSize > 0) add(sizeLabel to formatFileSize(context, image.fileSize))
            }
        }

    AdminImagePreviewSheet(
        ratio = ratio,
        facts = facts,
        onDismiss = onDismiss,
        artwork = {
            AdminImageArtwork(model = image.url, fit = fit)
            if (image.previewUrl != null && image.previewUrl != image.url) {
                AdminImageArtwork(model = image.previewUrl, fit = fit)
            }
        },
    ) {
        if (image.isServerImage) {
            AdminImageRemoveButton(enabled = enabled, onClick = onRemove)
        } else {
            AdminImageConfirmButton(
                label =
                    stringResource(
                        if (addsToList) R.string.admin_image_add else R.string.admin_image_use,
                    ),
                notes =
                    buildList {
                        if (replacesCurrent) {
                            add(stringResource(R.string.admin_image_replaces_current))
                        }
                        if (fromSeries) add(stringResource(R.string.admin_image_saved_to_season))
                    },
                enabled = enabled && image.remoteUrl != null,
                onClick = onConfirm,
            )
        }
    }
}
