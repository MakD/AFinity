package com.makd.afinity.ui.audiobookshelf.rewind

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.rewind.RewindLockup
import kotlin.math.ceil

data class RewindBannerState(
    val year: Int,
    val hours: Int,
    val coverUrls: List<String>,
    val dismissed: Boolean,
    val serverName: String? = null,
)

private val BannerMinHeight = 196.dp
private val BannerTile = 72.dp
private val BannerBackground = Color(0xFF1B1530)
private val BannerAccent = Color(0xFFD0BCFF)
private val BannerOnAccent = Color(0xFF21005D)
private val BannerTiles =
    listOf(
        Color(0xFF5A5482),
        Color(0xFF965243),
        Color(0xFF50787A),
        Color(0xFF4F7E70),
        Color(0xFF7B4F8C),
        Color(0xFF8C6A3F),
        Color(0xFF3F5F8C),
        Color(0xFF6B4F4F),
    )

@Composable
fun RewindBanner(
    state: RewindBannerState,
    source: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = BannerMinHeight)
                .clip(RoundedCornerShape(28.dp))
                .background(BannerBackground)
                .clickable(role = Role.Button, onClick = onOpen),
    ) {
        BoxWithConstraints(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val wallWidth = maxWidth * 0.62f + BannerTile
            val columns = ceil(wallWidth / BannerTile).toInt().coerceAtLeast(4)
            val rows = ceil((maxHeight + BannerTile * 2) / BannerTile).toInt().coerceAtLeast(4)
            Column(
                modifier =
                    Modifier.wrapContentHeight(unbounded = true)
                        .requiredWidth(wallWidth)
                        .offset(x = BannerTile / 2)
                        .graphicsLayer { rotationZ = -14f },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(columns) { column ->
                            val index = row * columns + column
                            val url =
                                state.coverUrls
                                    .takeIf { it.isNotEmpty() }
                                    ?.let {
                                        it[index % it.size]
                                    }
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BannerTiles[index % BannerTiles.size]),
                            ) {
                                if (url != null) {
                                    AsyncImage(
                                        imageUrl = url,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier =
                Modifier.matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0.42f to BannerBackground,
                            1f to BannerBackground.copy(alpha = 0.15f),
                        ),
                    ),
        )
        Column(
            modifier =
                Modifier.heightIn(min = BannerMinHeight)
                    .fillMaxWidth(0.6f)
                    .widthIn(min = 180.dp)
                    .padding(start = 20.dp, top = 20.dp, bottom = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.rewind_new_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = BannerOnAccent,
                modifier =
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .background(BannerAccent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            RewindLockup(
                fontSize = 20.sp,
                logoSize = 22.dp,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = state.year.toString(),
                style = MaterialTheme.typography.headlineLarge,
                fontSize = 30.sp,
                lineHeight = 1.em,
                fontWeight = FontWeight.Black,
                color = BannerAccent,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                text = source,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text =
                    pluralStringResource(R.plurals.rewind_banner_hours, state.hours, state.hours),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier =
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_player_play_filled),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.rewind_press_play),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.rewind_hide_banner),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
