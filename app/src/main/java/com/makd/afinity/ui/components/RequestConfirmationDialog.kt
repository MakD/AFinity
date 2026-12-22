package com.makd.afinity.ui.components

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.JellyseerrUser
import com.makd.afinity.data.models.jellyseerr.LanguageProfile
import com.makd.afinity.data.models.jellyseerr.MediaStatus
import com.makd.afinity.data.models.jellyseerr.MediaType
import com.makd.afinity.data.models.jellyseerr.QualityProfile
import com.makd.afinity.data.models.jellyseerr.QuotaStatus
import com.makd.afinity.data.models.jellyseerr.RatingsCombined
import com.makd.afinity.data.models.jellyseerr.RequestStatus
import com.makd.afinity.data.models.jellyseerr.RootFolder
import com.makd.afinity.data.models.jellyseerr.ServiceSettings
import com.makd.afinity.data.models.jellyseerr.ServiceTag
import com.makd.afinity.data.models.jellyseerr.SonarrSeries
import com.makd.afinity.navigation.LocalShowRatings
import com.makd.afinity.ui.requests.isAlreadyRequested
import com.makd.afinity.ui.requests.isOverQuota
import com.makd.afinity.ui.utils.tvFocusFill
import com.makd.afinity.util.DateSkeleton
import com.makd.afinity.util.localizedDateFormatter
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequestConfirmationDialog(
    modifier: Modifier = Modifier,
    mediaTitle: String,
    mediaPosterUrl: String?,
    mediaType: MediaType,
    availableSeasons: Int = 0,
    selectedSeasons: List<Int>,
    onSeasonsChange: (List<Int>) -> Unit,
    disabledSeasons: List<Int> = emptyList(),
    canSelectSeasons: Boolean = true,
    quota: QuotaStatus? = null,
    existingStatus: MediaStatus? = null,
    isLoading: Boolean,
    detailsLoading: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isManagementMode: Boolean = false,
    requestStatus: RequestStatus? = null,
    onApprove: () -> Unit = {},
    onDecline: () -> Unit = {},
    onDelete: () -> Unit = {},
    onUpdate: () -> Unit = {},
    manageServerName: String? = null,
    manageProfileName: String? = null,
    manageRootFolder: String? = null,
    mediaBackdropUrl: String? = null,
    mediaTagline: String? = null,
    mediaOverview: String? = null,
    releaseDate: String? = null,
    runtime: Int? = null,
    voteAverage: Double? = null,
    certification: String? = null,
    originalLanguage: String? = null,
    director: String? = null,
    genres: List<String> = emptyList(),
    ratingsCombined: RatingsCombined? = null,
    can4k: Boolean = false,
    is4k: Boolean = false,
    onIs4kChange: (Boolean) -> Unit = {},
    canAdvanced: Boolean = false,
    availableServers: List<ServiceSettings> = emptyList(),
    selectedServer: ServiceSettings? = null,
    onServerSelected: (ServiceSettings) -> Unit = {},
    availableProfiles: List<QualityProfile> = emptyList(),
    selectedProfile: QualityProfile? = null,
    onProfileSelected: (QualityProfile) -> Unit = {},
    selectedRootFolder: String? = null,
    isLoadingServers: Boolean = false,
    isLoadingProfiles: Boolean = false,
    tvdbCandidates: List<SonarrSeries> = emptyList(),
    selectedTvdbId: Int? = null,
    onTvdbSelected: (SonarrSeries) -> Unit = {},
    availableLanguageProfiles: List<LanguageProfile> = emptyList(),
    selectedLanguageProfile: LanguageProfile? = null,
    onLanguageProfileSelected: (LanguageProfile) -> Unit = {},
    availableTags: List<ServiceTag> = emptyList(),
    selectedTagIds: List<Int> = emptyList(),
    onTagToggle: (Int) -> Unit = {},
    availableUsers: List<JellyseerrUser> = emptyList(),
    selectedRequestUser: JellyseerrUser? = null,
    onRequestUserSelected: (JellyseerrUser) -> Unit = {},
    availableRootFolders: List<RootFolder> = emptyList(),
    onRootFolderSelected: (String) -> Unit = {},
    is4kLaneBlocked: Boolean = false,
    errorMessage: String? = null,
    seasonNumbers: List<Int> = List(availableSeasons.coerceAtLeast(0)) { it + 1 },
    onRetry: () -> Unit = {},
) {
    val alreadyRequested = !isManagementMode && isAlreadyRequested(mediaType, existingStatus)

    val quotaActive = quota != null && quota.hasLimit()
    val overQuota = isOverQuota(mediaType, quota, selectedSeasons.size)

    val headerImageUrl = mediaBackdropUrl?.takeIf { it.isNotBlank() } ?: mediaPosterUrl
    val headerTargetWidth = windowWidthDp()
    val scrollState = rememberScrollState()
    LaunchedEffect(mediaTitle) { scrollState.scrollTo(0) }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            AfinityDialogTitle(
                text =
                    if (isManagementMode) stringResource(R.string.request_manage_title)
                    else stringResource(R.string.request_on_seerr_title),
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(scrollState),
            ) {
                if (isManagementMode && !headerImageUrl.isNullOrBlank()) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(200.dp)
                                .clip(MaterialTheme.shapes.medium),
                    ) {
                        AsyncImage(
                            imageUrl = headerImageUrl,
                            contentDescription = mediaTitle,
                            blurHash = null,
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Crop,
                            targetWidth = headerTargetWidth,
                            targetHeight = 200.dp,
                        )
                        Box(
                            modifier =
                                Modifier.fillMaxWidth().height(200.dp).drawWithCache {
                                    val gradient =
                                        Brush.verticalGradient(
                                            colors =
                                                listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.8f),
                                                ),
                                            startY = size.height * 0.4f,
                                            endY = size.height,
                                        )
                                    onDrawBehind { drawRect(gradient) }
                                },
                        )
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text(
                                mediaTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!mediaTagline.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    mediaTagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    Column {
                        Text(
                            mediaTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!mediaTagline.isNullOrBlank())
                            Text(
                                mediaTagline,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                    }
                }

                if (isManagementMode) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        data class MetaItem(
                            val icon: Int = 0,
                            val text: String,
                            val contentDesc: String? = null,
                            val tint: Color = Color.Unspecified,
                            val flagUrl: String? = null,
                        )
                        val rtCriticLabel = stringResource(R.string.request_rt_critic)
                        val rtAudienceLabel = stringResource(R.string.request_rt_audience)
                        val languageLabel = stringResource(R.string.cd_language)
                        val showRatings = LocalShowRatings.current
                        val shownRatings = ratingsCombined.takeIf { showRatings }
                        val shownVoteAverage = voteAverage.takeIf { showRatings }
                        val metadataItems =
                            remember(
                                shownRatings,
                                shownVoteAverage,
                                originalLanguage,
                                certification,
                            ) {
                                buildList {
                                    shownRatings?.imdb?.criticsScore?.let {
                                        add(
                                            MetaItem(
                                                R.drawable.ic_imdb_logo,
                                                String.format(Locale.US, "%.1f", it),
                                                "IMDb",
                                            ),
                                        )
                                    }
                                    shownRatings?.rt?.criticsScore?.let {
                                        add(
                                            MetaItem(
                                                if (it >= 60) R.drawable.ic_rotten_tomato_fresh
                                                else R.drawable.ic_rotten_tomato_rotten,
                                                "$it%",
                                                rtCriticLabel,
                                            ),
                                        )
                                    }
                                    shownRatings?.rt?.audienceScore?.let {
                                        add(
                                            MetaItem(
                                                if (it >= 60) R.drawable.ic_rt_fresh_popcorn
                                                else R.drawable.ic_rt_stale_popcorn,
                                                "$it%",
                                                rtAudienceLabel,
                                            ),
                                        )
                                    }
                                    shownVoteAverage?.let {
                                        if (it > 0)
                                            add(
                                                MetaItem(
                                                    R.drawable.ic_tmdb,
                                                    "${(it * 10).toInt()}%",
                                                    "TMDB",
                                                ),
                                            )
                                    }
                                    originalLanguage
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let {
                                            add(
                                                MetaItem(
                                                    R.drawable.ic_language,
                                                    it.uppercase(),
                                                    languageLabel,
                                                    flagUrl = getAutoFlagUrl(it),
                                                ),
                                            )
                                        }
                                    certification
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { add(MetaItem(text = it)) }
                                }
                            }

                        if (metadataItems.isNotEmpty()) {
                            SeparatedFlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                separator = { MetadataDot() },
                            ) {
                                metadataItems.forEach { item ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (item.icon != 0)
                                            Icon(
                                                painter = painterResource(id = item.icon),
                                                contentDescription = null,
                                                tint =
                                                    if (item.icon == R.drawable.ic_language)
                                                        MaterialTheme.colorScheme.onSurface
                                                    else item.tint,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        if (item.flagUrl != null) CircleFlagIcon(url = item.flagUrl)
                                        else if (item.icon == 0) {
                                            androidx.compose.material3.Surface(
                                                shape = MaterialTheme.shapes.extraSmall,
                                                border =
                                                    androidx.compose.foundation.BorderStroke(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.onSurface.copy(
                                                            0.5f,
                                                        ),
                                                    ),
                                                color = Color.Transparent,
                                            ) {
                                                Text(
                                                    item.text,
                                                    style =
                                                        MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                        ),
                                                    color =
                                                        MaterialTheme.colorScheme.onSurface.copy(
                                                            0.9f,
                                                        ),
                                                    modifier =
                                                        Modifier.padding(
                                                            horizontal = 6.dp,
                                                            vertical = 2.dp,
                                                        ),
                                                )
                                            }
                                        } else
                                            Text(
                                                item.text,
                                                style =
                                                    MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                color =
                                                    MaterialTheme.colorScheme.onSurface.copy(0.9f),
                                            )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))

                        if (!mediaOverview.isNullOrBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    stringResource(R.string.request_overview),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    mediaOverview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        director
                            ?.takeIf { it.isNotBlank() }
                            ?.let {
                                val label = stringResource(R.string.request_director_label)
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                            append(label)
                                        }
                                        append(it)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
                                )
                            }
                        releaseDate?.let {
                            formatReleaseDate(it)
                                .takeIf { d -> d.isNotBlank() }
                                ?.let { d ->
                                    val label = stringResource(R.string.request_release_date_label)
                                    Text(
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                append(label)
                                            }
                                            append(d)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
                                    )
                                }
                        }
                        runtime
                            ?.takeIf { it > 0 }
                            ?.let {
                                val label = stringResource(R.string.request_runtime_label)
                                val formattedRuntime = formatRuntimeMinutes(it)
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                            append(label)
                                        }
                                        append(formattedRuntime)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
                                )
                            }
                        if (genres.isNotEmpty()) {
                            val label = stringResource(R.string.request_genre_label)
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                        append(label)
                                    }
                                    append(genres.joinToString(", "))
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
                            )
                        }
                    }
                }

                if (isManagementMode) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.request_fulfillment_details),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (mediaType == MediaType.TV) {
                            if (selectedSeasons.isNotEmpty()) {
                                val seasonsLabel =
                                    stringResource(R.string.request_requested_seasons_label)
                                Text(
                                    text =
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                append(seasonsLabel)
                                            }
                                            append(selectedSeasons.sorted().joinToString(", "))
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            } else {
                                Text(
                                    text =
                                        stringResource(R.string.seerr_seasons_all_first_available),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (requestStatus == RequestStatus.PENDING && can4k) {
                            MinimalSwitchTile(
                                title = stringResource(R.string.request_4k_title),
                                checked = is4k,
                                onCheckedChange = onIs4kChange,
                                icon = R.drawable.ic_4k,
                                iconSize = 18.dp,
                            )
                        } else if (is4k) {
                            Text(
                                text = stringResource(R.string.seerr_quality_4k),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (requestStatus == RequestStatus.PENDING) {
                            if (isLoadingServers) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else if (availableServers.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.request_no_servers_available),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            } else {
                                Text(
                                    stringResource(R.string.request_override_options),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp),
                                )

                                MinimalSelectionTile(
                                    label = stringResource(R.string.request_destination_server),
                                    selectedText =
                                        selectedServer?.name
                                            ?: manageServerName
                                            ?: stringResource(R.string.request_default),
                                    items = availableServers,
                                    itemText = { it.name },
                                    onItemSelected = onServerSelected,
                                    isLoading = isLoadingServers,
                                )

                                if (selectedServer != null) {
                                    MinimalSelectionTile(
                                        label = stringResource(R.string.request_quality_profile),
                                        selectedText =
                                            selectedProfile?.name
                                                ?: manageProfileName
                                                ?: stringResource(R.string.request_default),
                                        items = availableProfiles,
                                        itemText = { it.name },
                                        onItemSelected = onProfileSelected,
                                        isLoading = isLoadingProfiles,
                                    )

                                    RootFolderTile(
                                        selectedRootFolder = selectedRootFolder,
                                        availableRootFolders = availableRootFolders,
                                        onRootFolderSelected = onRootFolderSelected,
                                        isLoading = isLoadingProfiles,
                                    )
                                }
                            }
                        } else {
                            manageServerName?.let {
                                Text(
                                    text = stringResource(R.string.request_server_prefix, it),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            manageProfileName?.let {
                                Text(
                                    text = stringResource(R.string.request_profile_prefix, it),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            manageRootFolder?.let {
                                Text(
                                    text = stringResource(R.string.request_root_folder_prefix, it),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (!alreadyRequested) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val prompt =
                            when (mediaType) {
                                MediaType.MOVIE ->
                                    stringResource(R.string.request_confirm_movie_prompt)
                                MediaType.TV -> stringResource(R.string.request_confirm_tv_prompt)
                            }
                        Text(
                            prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )

                        if (quotaActive) {
                            QuotaIndicator(
                                mediaType = mediaType,
                                quota = quota,
                                selectedSeasonCount = selectedSeasons.size,
                                overQuota = overQuota,
                            )
                        }

                        if (mediaType == MediaType.TV) {
                            if (detailsLoading) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else if (canSelectSeasons) {
                                SeasonSelector(
                                    availableSeasons = availableSeasons,
                                    selectedSeasons = selectedSeasons,
                                    onSeasonsChange = onSeasonsChange,
                                    disabledSeasons = disabledSeasons,
                                    seasonNumbers = seasonNumbers,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.request_all_seasons_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (mediaType == MediaType.TV && tvdbCandidates.isNotEmpty()) {
                            MinimalSelectionTile(
                                label = stringResource(R.string.request_series_match),
                                selectedText =
                                    tvdbCandidates
                                        .firstOrNull { it.tvdbId == selectedTvdbId }
                                        ?.let { candidate ->
                                            candidate.year?.let { "${candidate.title} ($it)" }
                                                ?: candidate.title
                                        } ?: stringResource(R.string.request_select_placeholder),
                                items = tvdbCandidates,
                                itemText = { candidate ->
                                    candidate.year?.let { "${candidate.title} ($it)" }
                                        ?: candidate.title
                                },
                                onItemSelected = onTvdbSelected,
                            )
                        }

                        if (can4k) {
                            val fourKLocked = is4kLaneBlocked && !is4k
                            MinimalSwitchTile(
                                title = stringResource(R.string.request_4k_title),
                                checked = is4k,
                                onCheckedChange = onIs4kChange,
                                icon = R.drawable.ic_4k,
                                iconSize = 18.dp,
                                enabled = !fourKLocked,
                                subtitle =
                                    if (fourKLocked)
                                        stringResource(R.string.request_4k_already_requested)
                                    else null,
                            )
                        }

                        if (canAdvanced) {
                            AdvancedOptionsToggle(
                                expanded = advancedExpanded,
                                onToggle = { advancedExpanded = !advancedExpanded },
                            )
                        }

                        AnimatedVisibility(
                            visible = canAdvanced && advancedExpanded,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val serverLabel =
                                    if (mediaType == MediaType.MOVIE)
                                        stringResource(R.string.request_radarr_server)
                                    else stringResource(R.string.request_sonarr_server)
                                MinimalSelectionTile(
                                    serverLabel,
                                    selectedServer?.name
                                        ?: stringResource(R.string.request_default),
                                    availableServers,
                                    { it.name },
                                    onServerSelected,
                                    isLoadingServers,
                                )
                                if (selectedServer != null) {
                                    MinimalSelectionTile(
                                        stringResource(R.string.request_quality_profile),
                                        selectedProfile?.name
                                            ?: stringResource(R.string.request_default),
                                        availableProfiles,
                                        { it.name },
                                        onProfileSelected,
                                        isLoadingProfiles,
                                    )
                                    RootFolderTile(
                                        selectedRootFolder = selectedRootFolder,
                                        availableRootFolders = availableRootFolders,
                                        onRootFolderSelected = onRootFolderSelected,
                                        isLoading = isLoadingProfiles,
                                    )
                                    if (
                                        mediaType == MediaType.TV &&
                                            availableLanguageProfiles.isNotEmpty()
                                    ) {
                                        MinimalSelectionTile(
                                            stringResource(R.string.request_language_profile),
                                            selectedLanguageProfile?.name
                                                ?: stringResource(R.string.request_default),
                                            availableLanguageProfiles,
                                            { it.name },
                                            onLanguageProfileSelected,
                                            isLoadingProfiles,
                                        )
                                    }
                                    if (availableTags.isNotEmpty()) {
                                        MinimalMultiSelectTile(
                                            label = stringResource(R.string.request_tags),
                                            selectedText =
                                                availableTags
                                                    .filter { it.id in selectedTagIds }
                                                    .joinToString(", ") { it.label }
                                                    .ifEmpty {
                                                        stringResource(R.string.request_tags_none)
                                                    },
                                            items = availableTags,
                                            itemText = { it.label },
                                            isSelected = { it.id in selectedTagIds },
                                            onItemToggle = { onTagToggle(it.id) },
                                        )
                                    }
                                }
                                if (availableUsers.isNotEmpty()) {
                                    MinimalSelectionTile(
                                        stringResource(R.string.request_as_label),
                                        selectedRequestUser?.displayLabel()
                                            ?: stringResource(R.string.request_select_placeholder),
                                        availableUsers,
                                        { it.displayLabel() },
                                        onRequestUserSelected,
                                    )
                                }
                            }
                        }
                    }
                }
                errorMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (isManagementMode) {
                if (requestStatus == RequestStatus.PENDING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onUpdate,
                            enabled = !isLoading,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                ),
                        ) {
                            if (isLoading)
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onTertiary,
                                )
                            else Text(stringResource(R.string.action_save))
                        }

                        Button(
                            onClick = onApprove,
                            enabled = !isLoading,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                ),
                        ) {
                            if (isLoading)
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            else Text(stringResource(R.string.request_approve))
                        }
                    }
                } else if (requestStatus == RequestStatus.FAILED) {
                    Button(onClick = onRetry, enabled = !isLoading) {
                        if (isLoading)
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        else Text(stringResource(R.string.action_retry))
                    }
                }
            } else {
                Button(
                    onClick = onConfirm,
                    enabled =
                        !alreadyRequested &&
                            !isLoading &&
                            !overQuota &&
                            !(mediaType == MediaType.TV && detailsLoading) &&
                            (mediaType == MediaType.MOVIE ||
                                selectedSeasons.isNotEmpty() ||
                                seasonNumbers.isEmpty()),
                ) {
                    if (isLoading)
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    else if (alreadyRequested)
                        Text(stringResource(R.string.request_already_requested))
                    else if (overQuota) Text(stringResource(R.string.request_quota_exceeded))
                    else
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_download_arrow),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                stringResource(
                                    if (is4k) R.string.request_4k_title
                                    else R.string.request_on_seerr_title,
                                ),
                            )
                        }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isManagementMode) {
                    if (requestStatus == RequestStatus.PENDING) {
                        TextButton(
                            onClick = onDecline,
                            enabled = !isLoading,
                            colors =
                                ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                        ) {
                            Text(stringResource(R.string.request_decline))
                        }
                    } else {
                        TextButton(
                            onClick = onDelete,
                            enabled = !isLoading,
                            colors =
                                ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                        ) {
                            Text(stringResource(R.string.request_delete_action))
                        }
                    }
                }
                TextButton(onClick = onDismiss, enabled = !isLoading) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun QuotaIndicator(
    mediaType: MediaType,
    quota: QuotaStatus,
    selectedSeasonCount: Int,
    overQuota: Boolean,
) {
    val limit = quota.limit ?: 0
    val remaining =
        if (mediaType == MediaType.TV)
            ((quota.remaining ?: 0) - selectedSeasonCount).coerceAtLeast(0)
        else (quota.remaining ?: 0)
    val fraction = if (limit > 0) remaining.toFloat() / limit else 0f
    val animatedFraction by animateFloatAsState(targetValue = fraction, label = "quotaFraction")
    val accentColor =
        when {
            overQuota || remaining <= 0 -> MaterialTheme.colorScheme.error
            fraction <= 0.25f -> Color(0xFFFFC107)
            else -> MaterialTheme.colorScheme.primary
        }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier.size(18.dp),
                color = accentColor,
                strokeWidth = 2.dp,
                trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
            )
            Text(
                text =
                    pluralStringResource(
                        if (mediaType == MediaType.TV) R.plurals.request_quota_tv_remaining_fmt
                        else R.plurals.request_quota_movie_remaining_fmt,
                        limit,
                        remaining,
                        limit,
                    ),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface.copy(0.9f),
            )
            quota.days
                ?.takeIf { it > 0 }
                ?.let {
                    Text(
                        text = pluralStringResource(R.plurals.request_quota_period_fmt, it, it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
        }
        if (overQuota) {
            Text(
                text = stringResource(R.string.request_quota_exceeded_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun MetadataDot() {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
internal fun RootFolderTile(
    selectedRootFolder: String?,
    availableRootFolders: List<RootFolder>,
    onRootFolderSelected: (String) -> Unit,
    isLoading: Boolean,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    if (availableRootFolders.size > 1) {
        val labelFor = { folder: RootFolder ->
            folder.freeSpace
                ?.takeIf { it > 0 }
                ?.let { bytes ->
                    resources.getString(
                        R.string.request_root_folder_free_fmt,
                        folder.path,
                        Formatter.formatShortFileSize(context, bytes),
                    )
                } ?: folder.path
        }
        MinimalSelectionTile(
            label = stringResource(R.string.request_root_folder),
            selectedText =
                availableRootFolders.firstOrNull { it.path == selectedRootFolder }?.let(labelFor)
                    ?: selectedRootFolder
                    ?: stringResource(R.string.request_default),
            items = availableRootFolders,
            itemText = labelFor,
            onItemSelected = { onRootFolderSelected(it.path) },
            isLoading = isLoading,
        )
        return
    }
    val folder = selectedRootFolder ?: return
    val folderText =
        availableRootFolders
            .firstOrNull { it.path == folder }
            ?.freeSpace
            ?.takeIf { it > 0 }
            ?.let { bytes ->
                stringResource(
                    R.string.request_root_folder_free_fmt,
                    folder,
                    Formatter.formatShortFileSize(context, bytes),
                )
            } ?: folder
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.5f))
                .padding(16.dp),
    ) {
        Column {
            Text(
                stringResource(R.string.request_root_folder),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                folderText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AdvancedOptionsToggle(expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "advancedOptions")
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier =
            Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClickLabel =
                        stringResource(if (expanded) R.string.cd_collapse else R.string.cd_expand),
                    role = Role.Button,
                    onClick = onToggle,
                )
                .padding(start = 4.dp, top = 12.dp, bottom = 12.dp)
                .tvFocusFill(
                    interactionSource = interactionSource,
                    horizontalOutset = 10.dp,
                    verticalOutset = 4.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.request_advanced_options),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(
            painterResource(id = R.drawable.ic_keyboard_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp).rotate(rotation),
        )
    }
}

@Composable
fun <T> MinimalSelectionTile(
    label: String,
    selectedText: String,
    items: List<T>,
    itemText: (T) -> String,
    onItemSelected: (T) -> Unit,
    isLoading: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .clickable(
                        enabled = !isLoading && items.isNotEmpty(),
                        role = Role.DropdownList,
                    ) {
                        expanded = true
                    }
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (isLoading) {
                    Text(
                        text = stringResource(R.string.status_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                } else {
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Icon(
                painterResource(id = R.drawable.ic_keyboard_arrow_down),
                contentDescription = stringResource(R.string.cd_select),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            items.forEach { item ->
                val isSelected = itemText(item) == selectedText
                DropdownMenuItem(
                    text = {
                        Text(
                            text = itemText(item),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onItemSelected(item)
                        expanded = false
                    },
                    trailingIcon =
                        if (isSelected) {
                            {
                                Icon(
                                    painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
fun <T> MinimalMultiSelectTile(
    label: String,
    selectedText: String,
    items: List<T>,
    itemText: (T) -> String,
    isSelected: (T) -> Boolean,
    onItemToggle: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .clickable(enabled = items.isNotEmpty(), role = Role.DropdownList) {
                        expanded = true
                    }
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                painterResource(id = R.drawable.ic_keyboard_arrow_down),
                contentDescription = stringResource(R.string.cd_select),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }

        EndAlignedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            items.forEach { item ->
                val selected = isSelected(item)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = itemText(item),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { onItemToggle(item) },
                    trailingIcon =
                        if (selected) {
                            {
                                Icon(
                                    painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@Composable
fun MinimalSwitchTile(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: Int? = null,
    iconSize: Dp = 24.dp,
    enabled: Boolean = true,
    subtitle: String? = null,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                )
                .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint =
                        if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp).size(iconSize),
                )
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color =
                        if (enabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        AfinitySwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun SeparatedFlowRow(
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 4.dp,
    centerLines: Boolean = true,
    separator: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val itemMeasurables = subcompose("content", content)
        val itemPlaceables = itemMeasurables.map { it.measure(constraints.copy(minWidth = 0)) }

        if (itemPlaceables.isEmpty()) {
            return@SubcomposeLayout layout(0, 0) {}
        }

        val separatorMeasurables = subcompose("separator_ref") { separator() }
        val separatorPlaceableRef =
            separatorMeasurables.firstOrNull()?.measure(constraints.copy(minWidth = 0))
        val separatorWidth = separatorPlaceableRef?.width ?: 0
        val spacingPx = itemSpacing.roundToPx()

        val sequences = mutableListOf<List<Placeable>>()
        var currentSequence = mutableListOf<Placeable>()
        var currentWidth = 0

        itemPlaceables.forEach { placeable ->
            val addedWidth =
                if (currentSequence.isEmpty()) {
                    placeable.width
                } else {
                    separatorWidth + (spacingPx * 2) + placeable.width
                }

            if (currentWidth + addedWidth <= constraints.maxWidth) {
                currentSequence.add(placeable)
                currentWidth += addedWidth
            } else {
                if (currentSequence.isNotEmpty()) sequences.add(currentSequence)
                currentSequence = mutableListOf(placeable)
                currentWidth = placeable.width
            }
        }
        if (currentSequence.isNotEmpty()) sequences.add(currentSequence)

        val totalSeparatorsNeeded = itemPlaceables.size - sequences.size
        val separatorList =
            subcompose("separators_real") { repeat(totalSeparatorsNeeded) { separator() } }
                .map { it.measure(constraints.copy(minWidth = 0)) }

        var separatorIndex = 0

        val verticalGap = 8.dp.roundToPx()
        val totalHeight =
            sequences.sumOf { line -> line.maxOf { it.height } } +
                ((sequences.size - 1) * verticalGap)

        layout(constraints.maxWidth, totalHeight) {
            var yOffset = 0
            sequences.forEach { line ->
                var xOffset = 0
                val lineHeight = line.maxOf { it.height }

                val lineWidth =
                    line.sumOf { it.width } + ((line.size - 1) * (separatorWidth + spacingPx * 2))
                xOffset = if (centerLines) (constraints.maxWidth - lineWidth) / 2 else 0

                line.forEachIndexed { index, placeable ->
                    placeable.placeRelative(xOffset, yOffset + (lineHeight - placeable.height) / 2)
                    xOffset += placeable.width

                    if (index < line.lastIndex) {
                        xOffset += spacingPx

                        val sep = separatorList.getOrNull(separatorIndex++)
                        sep?.placeRelative(xOffset, yOffset + (lineHeight - sep.height) / 2)

                        xOffset += separatorWidth + spacingPx
                    }
                }
                yOffset += lineHeight + verticalGap
            }
        }
    }
}

private fun formatReleaseDate(dateString: String): String {
    if (dateString.isBlank()) return ""
    return try {
        val date = LocalDate.parse(dateString)
        date.format(localizedDateFormatter(Locale.getDefault(), DateSkeleton.MONTH_DAY_YEAR))
    } catch (e: DateTimeParseException) {
        dateString
    }
}
