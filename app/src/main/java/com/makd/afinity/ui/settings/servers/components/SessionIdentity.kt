package com.makd.afinity.ui.settings.servers.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.withLogoFormat
import com.makd.afinity.ui.components.AsyncImage
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.SessionInfoDto

private const val ARTWORK_WIDTH_PX = 960
private const val AVATAR_WIDTH_PX = 160
private val LogoMaxWidth = 210.dp
private val LogoMaxHeight = 64.dp

@Composable
internal fun SessionUserAvatar(
    session: SessionInfoDto,
    imageBase: String,
    size: Dp,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val imageUrl =
        remember(imageBase, session.userId, session.userPrimaryImageTag) {
            session.userPrimaryImageTag
                ?.takeIf { imageBase.isNotEmpty() }
                ?.let { tag ->
                    "$imageBase/Users/${session.userId}/Images/Primary" +
                        "?tag=$tag&maxWidth=$AVATAR_WIDTH_PX"
                }
        }
    if (imageUrl != null) {
        AsyncImage(
            imageUrl = imageUrl,
            contentDescription = null,
            modifier = modifier.size(size).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        val name = session.userName ?: stringResource(R.string.unknown_user)
        Box(
            modifier =
                modifier.size(size).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.take(1).uppercase(),
                style = textStyle,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
internal fun SessionArtwork(
    item: BaseItemDto?,
    imageBase: String,
    name: String,
    maxHeight: Dp,
) {
    val artworkUrl = remember(imageBase, item) { item?.sessionArtworkUrl(imageBase) }
    if (artworkUrl == null) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }

    val logoUrl = remember(imageBase, item) { item?.sessionLogoUrl(imageBase) }
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }

    Box(
        modifier =
            Modifier.fillWidthUpTo(maxHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        AsyncImage(
            imageUrl = artworkUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
        )
        Box(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            if (logoUrl != null && !logoFailed) {
                AsyncImage(
                    imageUrl = logoUrl,
                    contentDescription = stringResource(R.string.cd_logo_fmt, name),
                    targetWidth = LogoMaxWidth,
                    targetHeight = LogoMaxHeight,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    onError = { logoFailed = true },
                    modifier = Modifier.size(LogoMaxWidth, LogoMaxHeight),
                )
            } else {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun BaseItemDto.sessionArtworkUrl(imageBase: String): String? {
    if (imageBase.isEmpty()) return null
    val primary = imageTags?.get(ImageType.PRIMARY)?.let { SessionImage(id, "Primary", it) }
    val backdrop = backdropImageTags?.firstOrNull()?.let { SessionImage(id, "Backdrop", it) }
    val parentBackdrop =
        parentBackdropImageTags?.firstOrNull()?.let { tag ->
            parentBackdropItemId?.let { SessionImage(it, "Backdrop", tag) }
        }
    val image =
        if (type == BaseItemKind.EPISODE) primary ?: backdrop ?: parentBackdrop
        else backdrop ?: primary
    return image?.let { "${it.url(imageBase)}&maxWidth=$ARTWORK_WIDTH_PX" }
}

private fun BaseItemDto.sessionLogoUrl(imageBase: String): String? {
    if (imageBase.isEmpty()) return null
    val own = imageTags?.get(ImageType.LOGO)?.let { SessionImage(id, "Logo", it) }
    val parent = parentLogoImageTag?.let { tag ->
        parentLogoItemId?.let { SessionImage(it, "Logo", tag) }
    }
    val image = own ?: parent.takeIf { type == BaseItemKind.EPISODE }
    return image?.url(imageBase)?.withLogoFormat()
}

private class SessionImage(val itemId: UUID, val type: String, val tag: String) {
    fun url(imageBase: String): String = "$imageBase/Items/$itemId/Images/$type?tag=$tag"
}

private fun Modifier.fillWidthUpTo(maxHeight: Dp): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = (width * 9 / 16).coerceAtMost(maxHeight.roundToPx())
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
}
