package com.makd.afinity.ui.tv.login

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.makd.afinity.R
import com.makd.afinity.data.models.user.User
import com.makd.afinity.ui.components.rememberAccountPicture
import com.makd.afinity.ui.login.userPictureUrl
import com.makd.afinity.ui.utils.tvFocusRing

@Composable
internal fun TvLoginBrand(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_monochrome),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.app_name),
            style =
                MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                ),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun TvUserTile(
    user: User,
    serverUrl: String,
    size: Dp,
    isSaved: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val picture =
        rememberAccountPicture(
            serverId = user.serverId,
            userId = user.id,
            size = size,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    TvAccountTile(
        name = user.name,
        size = size,
        onClick = {
            if (isSaved) picture.lift()
            onClick()
        },
        onLongClick = onLongClick,
        modifier = modifier,
        pictureModifier = picture.modifier,
    ) {
        TvUserPicture(
            user = user,
            serverUrl = serverUrl,
            onLoaded = { picture.painter = it },
        )
        if (loading) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp), color = Color.White)
            }
        }
    }
}

@Composable
internal fun TvAccountTile(
    name: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pictureModifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    picture: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            modifier
                .width(size + 12.dp)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        Box(
            modifier =
                Modifier.size(size)
                    .then(pictureModifier)
                    .tvFocusRing(interactionSource, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            picture()
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun TvUserPicture(user: User, serverUrl: String, onLoaded: (Painter) -> Unit = {}) {
    val imageUrl = userPictureUrl(serverUrl, user.id, user.primaryImageTag)
    if (imageUrl != null) {
        AsyncImage(
            model =
                ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(true).build(),
            onSuccess = { onLoaded(it.painter) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Text(
            text = user.name.take(1).uppercase(),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
