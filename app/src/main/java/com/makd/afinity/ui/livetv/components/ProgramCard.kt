package com.makd.afinity.ui.livetv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.theme.CardDimensions
import java.time.format.DateTimeFormatter

@Composable
@ReadOnlyComposable
fun programCardRowHeight(cardWidth: Dp): Dp =
    CardDimensions.rowHeight(
        cardWidth,
        CardDimensions.ASPECT_RATIO_LANDSCAPE,
        metadataHeight = CardDimensions.textHeight(MaterialTheme.typography.bodySmall, lines = 2),
    )

@Composable
fun ProgramCard(
    program: AfinityProgram,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 200.dp,
) {
    val timePattern = stringResource(R.string.livetv_time_pattern)
    val timeFormatter = remember(timePattern) { DateTimeFormatter.ofPattern(timePattern) }

    val isLive = program.isCurrentlyAiring(rememberCurrentTime())

    Column(modifier = modifier.width(cardWidth)) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val programImage = program.images.thumb ?: program.images.primary
                val channelLogo = program.channelLogo
                val imageUrl = programImage ?: channelLogo

                val showChannelOverlay = programImage != null && channelLogo != null

                if (imageUrl != null) {
                    AsyncImage(
                        imageUrl = imageUrl.toString(),
                        contentDescription = program.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        targetWidth = cardWidth,
                        targetHeight = cardWidth * 9f / 16f,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_live_tv_nav),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        )
                    }
                }

                val isCompactCard = cardWidth < 150.dp
                val logoSize = if (isCompactCard) 20.dp else 28.dp
                val overlayPadding = if (isCompactCard) 4.dp else 8.dp

                if (isLive) {
                    LiveCardBadge(modifier = Modifier.align(Alignment.TopEnd))
                }

                if (showChannelOverlay) {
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
                            imageUrl = channelLogo.toString(),
                            contentDescription = program.channelName,
                            modifier = Modifier.size(logoSize),
                            contentScale = ContentScale.Fit,
                            targetWidth = logoSize,
                            targetHeight = logoSize,
                        )
                    }
                }

                if (isLive) {
                    Box(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                        ProgramProgressBar(program = program)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = program.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            program.channelNumber?.let { number ->
                Text(
                    text = number,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = program.channelName.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val timeRangeFmt = stringResource(R.string.livetv_epg_time_range)

        val timeText =
            remember(program.startDate, program.endDate, timeFormatter, timeRangeFmt) {
                val start = program.startDate
                val end = program.endDate

                if (start != null && end != null) {
                    String.format(
                        timeRangeFmt,
                        start.format(timeFormatter),
                        end.format(timeFormatter),
                    )
                } else if (start != null) {
                    start.format(timeFormatter)
                } else {
                    ""
                }
            }

        if (timeText.isNotEmpty()) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
