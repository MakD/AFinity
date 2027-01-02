package com.makd.afinity.ui.tv.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.extensions.primaryImageUrl
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.livetv.components.ProgramProgressBar
import com.makd.afinity.ui.livetv.components.programTimeRange
import com.makd.afinity.ui.livetv.components.rememberProgramTimeFormatter

private val LogoWidth = 92.dp
private val LogoHeight = 58.dp

private class LastBanner {
    var state: TvChannelBannerState? = null
}

@Composable
internal fun BoxScope.TvChannelBanner(state: TvChannelBannerState?) {
    val last = remember { LastBanner() }
    if (state != null) last.state = state
    val shown = state ?: last.state

    AnimatedVisibility(
        visible = state != null,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(300)),
    ) {
        shown?.let { TvChannelBannerContent(it) }
    }
}

@Composable
private fun TvChannelBannerContent(state: TvChannelBannerState) {
    val channel = state.channel
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                    ),
                )
                .padding(horizontal = TvPlayerInset)
                .padding(top = 96.dp, bottom = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        channel.images.primaryImageUrl?.let { logo ->
            AsyncImage(
                imageUrl = logo,
                contentDescription = null,
                targetWidth = LogoWidth,
                targetHeight = LogoHeight,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = LogoWidth, height = LogoHeight),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = listOfNotNull(channel.channelNumber, channel.name).joinToString("  "),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            state.current?.let { CurrentProgram(it) }
        }
        state.next?.let { NextProgram(it) }
    }
}

@Composable
private fun CurrentProgram(program: AfinityProgram) {
    val formatter = rememberProgramTimeFormatter()
    Text(
        text = program.name,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BannerTime(text = program.startDate?.format(formatter).orEmpty())
        Box(modifier = Modifier.width(260.dp)) { ProgramProgressBar(program = program) }
        BannerTime(text = program.endDate?.format(formatter).orEmpty())
    }
}

@Composable
private fun BannerTime(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
    )
}

@Composable
private fun NextProgram(program: AfinityProgram) {
    Column(modifier = Modifier.width(280.dp)) {
        Text(
            text = stringResource(R.string.livetv_up_next),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.72f),
        )
        Text(
            text = program.name,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        programTimeRange(program, rememberProgramTimeFormatter())?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}
