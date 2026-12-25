package com.makd.afinity.ui.livetv.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.ui.components.AfinityIconButton as IconButton
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.rememberTogglePop
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusRing

@Composable
fun ChannelCard(
    channel: AfinityChannel,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProgramOverlays: Boolean = true,
    programPending: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val screenWidthDp = windowWidthDp()
    val currentProgram = channel.currentProgram

    val showProgramImage =
        showProgramOverlays &&
            (currentProgram?.images?.primary != null || currentProgram?.images?.thumb != null)
    val displayImageUrl =
        if (showProgramImage) {
            currentProgram.images.thumb ?: currentProgram.images.primary
        } else {
            channel.images.primary ?: channel.images.thumb
        }

    val isTelevision = LocalIsTelevision.current
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = if (isTelevision) null else LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        Card(
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .tvFocusRing(interactionSource, MaterialTheme.shapes.medium),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (displayImageUrl != null) {
                    val imageMod =
                        if (!showProgramImage) {
                            Modifier.fillMaxSize().padding(16.dp)
                        } else {
                            Modifier.fillMaxSize()
                        }

                    AsyncImage(
                        imageUrl = displayImageUrl.toString(),
                        contentDescription = channel.name,
                        modifier = imageMod,
                        contentScale =
                            if (showProgramImage) ContentScale.Crop else ContentScale.Fit,
                        targetWidth = screenWidthDp,
                        targetHeight = screenWidthDp * 9f / 16f,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_live_tv_nav),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                        )
                    }
                }

                val isCompactCard = maxWidth < 150.dp
                val logoSize = if (isCompactCard) 20.dp else 28.dp
                val overlayPadding = if (isCompactCard) 4.dp else 6.dp

                if (showProgramImage && channel.images.primary != null) {
                    Box(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .padding(overlayPadding)
                                .background(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    RoundedCornerShape(6.dp),
                                )
                                .padding(if (isCompactCard) 2.dp else 4.dp),
                    ) {
                        AsyncImage(
                            imageUrl = channel.images.primary.toString(),
                            contentDescription = null,
                            modifier = Modifier.size(logoSize),
                            contentScale = ContentScale.Fit,
                            targetWidth = logoSize,
                            targetHeight = logoSize,
                        )
                    }
                }

                if (!isTelevision) {
                    val pop = rememberTogglePop(channel.favorite)
                    IconButton(
                        onClick = {
                            pop.onTap()
                            onFavoriteClick()
                        },
                        modifier =
                            Modifier.align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(28.dp)
                                .then(pop.ring(androidx.compose.ui.graphics.Color.Red, 16.dp)),
                        colors =
                            IconButtonDefaults.iconButtonColors(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                contentColor =
                                    if (channel.favorite) androidx.compose.ui.graphics.Color.Red
                                    else MaterialTheme.colorScheme.onSurface,
                            ),
                    ) {
                        Icon(
                            painter =
                                painterResource(
                                    id =
                                        if (channel.favorite) R.drawable.ic_favorite_filled
                                        else R.drawable.ic_favorite,
                                ),
                            contentDescription = stringResource(R.string.cd_favorite),
                            modifier = pop.icon().size(16.dp),
                        )
                    }
                } else if (channel.favorite) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_favorite_filled),
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = androidx.compose.ui.graphics.Color.Red,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(18.dp),
                    )
                }

                val isAiring = currentProgram?.isCurrentlyAiring(rememberCurrentTime()) == true

                if (showProgramOverlays && isAiring) {
                    LiveCardBadge(modifier = Modifier.align(Alignment.TopStart))
                }

                if (showProgramOverlays && isAiring) {
                    Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        ProgramProgressBar(program = currentProgram)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            channel.channelNumber?.let { number ->
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        if (programPending) {
            Box(contentAlignment = Alignment.CenterStart) {
                Text(text = "", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Box(
                    modifier =
                        Modifier.fillMaxWidth(0.72f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
            return@Column
        }

        val timePattern = stringResource(R.string.livetv_time_pattern)
        val programName = currentProgram?.name ?: stringResource(R.string.livetv_unknown_program)
        val start = currentProgram?.startDate
        val end = currentProgram?.endDate

        val text =
            if (start != null && end != null) {
                val formatter = java.time.format.DateTimeFormatter.ofPattern(timePattern)
                stringResource(
                    R.string.livetv_program_time_fmt,
                    programName,
                    start.format(formatter),
                    end.format(formatter),
                )
            } else {
                programName
            }

        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
