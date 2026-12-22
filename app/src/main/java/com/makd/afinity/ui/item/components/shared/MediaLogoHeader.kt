package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.logoImageUrlWithTransparency
import com.makd.afinity.data.models.extensions.showLogoImageUrl
import com.makd.afinity.data.models.extensions.withLogoFormat
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.windowWidthDp

private val LandscapeLogoSize = DpSize(width = 300.dp, height = 150.dp)

@Composable
fun ColumnScope.MediaLogoHeader(
    item: AfinityItem,
    isLandscape: Boolean,
    showSeasonName: Boolean = true,
    landscapeLogoSize: DpSize = LandscapeLogoSize,
) {
    val logoUrl =
        if (item is AfinitySeason) {
            item.images.showLogoImageUrl?.withLogoFormat()
        } else item.images.logoImageUrlWithTransparency()
    val name = if (item is AfinitySeason) item.seriesName.ifBlank { item.name } else item.name
    val subtitle =
        if (item is AfinitySeason && showSeasonName && item.name != name) item.name else null

    MediaLogoHeader(
        logoUrl = logoUrl,
        name = name,
        isLandscape = isLandscape,
        fallbackSubtitle = subtitle,
        landscapeLogoSize = landscapeLogoSize,
    )
}

@Composable
fun ColumnScope.MediaLogoHeader(
    logoUrl: String?,
    name: String,
    isLandscape: Boolean,
    fallbackSubtitle: String? = null,
    landscapeLogoSize: DpSize = LandscapeLogoSize,
) {
    val screenWidthDp = windowWidthDp()
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }

    if (logoUrl != null && !logoFailed) {
        AsyncImage(
            imageUrl = logoUrl,
            contentDescription = stringResource(R.string.cd_logo_fmt, name),
            targetWidth = if (isLandscape) landscapeLogoSize.width else screenWidthDp * 0.8f,
            targetHeight = if (isLandscape) landscapeLogoSize.height else 120.dp,
            modifier =
                (if (isLandscape) Modifier.widthIn(max = landscapeLogoSize.width)
                    else Modifier.fillMaxWidth(0.8f))
                    .height(if (isLandscape) landscapeLogoSize.height else 120.dp)
                    .align(if (isLandscape) Alignment.Start else Alignment.CenterHorizontally),
            contentScale = ContentScale.Fit,
            alignment = if (isLandscape) Alignment.CenterStart else Alignment.Center,
            onError = { logoFailed = true },
        )
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = name,
                style =
                    MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                    ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (!isLandscape) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
            if (fallbackSubtitle != null) {
                Text(
                    text = fallbackSubtitle,
                    style =
                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (!isLandscape) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
