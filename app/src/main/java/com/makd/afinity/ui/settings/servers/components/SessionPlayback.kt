package com.makd.afinity.ui.settings.servers.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityMediaStream
import com.makd.afinity.data.models.media.toAfinityMediaStream
import com.makd.afinity.ui.admin.devices.webDeviceLogoUrl
import com.makd.afinity.ui.components.mediainfo.MediaInfoFormat
import com.makd.afinity.ui.components.mediainfo.channelLabel
import com.makd.afinity.ui.components.mediainfo.languageName
import com.makd.afinity.ui.components.mediainfo.prettyAudioCodec
import com.makd.afinity.ui.components.mediainfo.prettySubtitleCodec
import com.makd.afinity.ui.components.mediainfo.rangeLine
import com.makd.afinity.ui.player.components.resolutionLabelFor
import com.makd.afinity.ui.player.components.transcodeReasonRes
import java.util.Locale
import org.jellyfin.sdk.model.api.HardwareAccelerationType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.SessionInfoDto

private const val LABEL_WEIGHT = 1f
private const val VALUE_WEIGHT = 3.4f
private const val CARD_ARTWORK_WIDTH_PX = 600
private const val TICKS_PER_MS = 10_000L

@StringRes
internal fun SessionInfoDto.playMethodLabelRes(): Int? {
    if (nowPlayingItem == null) return null
    val info = transcodingInfo
    return when {
        info != null && info.isVideoDirect && info.isAudioDirect -> R.string.session_method_remux
        info != null && info.isVideoDirect -> R.string.session_method_direct_stream
        info != null || playState?.playMethod == PlayMethod.TRANSCODE ->
            R.string.session_method_transcode
        playState?.playMethod == PlayMethod.DIRECT_STREAM -> R.string.session_method_direct_stream
        playState?.playMethod == PlayMethod.DIRECT_PLAY -> R.string.session_method_direct_play
        else -> null
    }
}

internal fun SessionInfoDto.toActiveSession(
    imageBase: String,
    pendingPause: Boolean?,
): ActiveSession? {
    val item = nowPlayingItem ?: return null
    val artworkPath =
        item.backdropImageTags?.firstOrNull()?.let { "Backdrop?tag=$it" }
            ?: item.imageTags?.get(ImageType.PRIMARY)?.let { "Primary?tag=$it" }
    val hasImages = imageBase.isNotEmpty()
    val isPaused = playState?.isPaused ?: true
    return ActiveSession(
        id = id,
        title = item.name,
        subtitle = item.productionYear?.toString(),
        artworkUrl =
            artworkPath
                ?.takeIf { hasImages }
                ?.let { "$imageBase/Items/${item.id}/Images/$it&maxWidth=$CARD_ARTWORK_WIDTH_PX" },
        isArtworkBlurred = false,
        appName = client,
        deviceName = deviceName,
        deviceIconUrl = capabilities?.iconUrl,
        deviceLogoUrl =
            if (hasImages) webDeviceLogoUrl(imageBase, client.orEmpty(), deviceName.orEmpty())
            else null,
        playMethodRes = playMethodLabelRes(),
        positionMs = (playState?.positionTicks ?: 0L) / TICKS_PER_MS,
        durationMs = item.runTimeTicks?.let { it / TICKS_PER_MS },
        isPaused = isPaused,
        isShownPaused = pendingPause ?: isPaused,
        userName = userName,
        userImageUrl = userAvatarUrl(imageBase),
    )
}

@Composable
internal fun SessionPlaybackDetails(session: SessionInfoDto, modifier: Modifier = Modifier) {
    val methodRes = session.playMethodLabelRes() ?: return
    val context = LocalContext.current
    val format = remember(context) { MediaInfoFormat(context) }
    val info = session.transcodingInfo
    val reasons =
        info
            ?.transcodeReasons
            .orEmpty()
            .map { stringResource(transcodeReasonRes(it)) }
            .distinct()
            .joinToString(", ")
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    val effort =
        listOfNotNull(
                info?.bitrate?.takeIf { it > 0 }?.let { format.bitrate(it.toLong()) },
                info
                    ?.hardwareAccelerationType
                    ?.takeIf { it != HardwareAccelerationType.NONE }
                    ?.serialName
                    ?.uppercase(Locale.ROOT),
            )
            .joinToString(" · ")
    val lines = remember(session, format) { playbackLines(session, format) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(methodRes),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                if (effort.isNotEmpty()) {
                    Text(
                        text = effort,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
            if (reasons.isNotEmpty()) {
                Text(
                    text = reasons,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (lines.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lines.forEach { line -> PlaybackLineRow(line) }
                }
            }
        }
    }
}

@Composable
private fun PlaybackLineRow(line: PlaybackLine) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(line.labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(LABEL_WEIGHT),
        )
        Text(
            text = line.value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(VALUE_WEIGHT),
        )
    }
}

private class PlaybackLine(@param:StringRes val labelRes: Int, val value: String)

private fun playbackLines(session: SessionInfoDto, format: MediaInfoFormat): List<PlaybackLine> {
    val item = session.nowPlayingItem ?: return emptyList()
    val info = session.transcodingInfo
    val streams = item.mediaStreams.orEmpty().map { it.toAfinityMediaStream(baseUrl = "") }
    val video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }
    val audioTracks = streams.filter { it.type == MediaStreamType.AUDIO }
    val audio =
        audioTracks.firstOrNull { it.index == session.playState?.audioStreamIndex }
            ?: audioTracks.firstOrNull { it.isDefault }
            ?: audioTracks.firstOrNull()

    val videoOutput =
        info?.videoCodec?.let { codec ->
            listOfNotNull(
                    resolutionLabelFor(info.width ?: 0, info.height ?: 0),
                    codec.uppercase(Locale.ROOT),
                )
                .joinToString(" ")
        }
    val audioOutput =
        info?.audioCodec?.let { codec ->
            listOfNotNull(
                    prettyAudioCodec(codec, null),
                    channelLabel(null, info.audioChannels),
                )
                .joinToString(" ")
        }

    return listOfNotNull(
        streamText(video?.videoText(format), videoOutput, info?.isVideoDirect, format)?.let {
            PlaybackLine(R.string.media_info_section_video, it)
        },
        streamText(audio?.audioText(), audioOutput, info?.isAudioDirect, format)?.let {
            PlaybackLine(R.string.media_info_section_audio, it)
        },
        fileText(item.container, info?.container, format)?.let {
            PlaybackLine(R.string.media_info_section_file, it)
        },
        video?.let {
            PlaybackLine(
                R.string.media_info_section_subtitles,
                subtitleText(streams, session.playState?.subtitleStreamIndex, format),
            )
        },
    )
}

private fun streamText(
    source: String?,
    output: String?,
    isCopied: Boolean?,
    format: MediaInfoFormat,
): String? =
    when {
        isCopied == true ->
            (source ?: output)?.let { format.string(R.string.session_stream_copied_fmt, it) }
        source != null && output != null ->
            format.string(R.string.session_stream_converted_fmt, source, output)
        else -> source ?: output
    }

private fun fileText(source: String?, output: String?, format: MediaInfoFormat): String? {
    val from = containerName(source)
    val to = containerName(output)
    return if (from != null && to != null && from != to) {
        format.string(R.string.session_stream_converted_fmt, from, to)
    } else {
        from ?: to
    }
}

private fun containerName(container: String?): String? {
    val names = container.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val name = names.firstOrNull { it.equals("mp4", ignoreCase = true) } ?: names.firstOrNull()
    return name?.uppercase(Locale.ROOT)
}

private fun subtitleText(
    streams: List<AfinityMediaStream>,
    index: Int?,
    format: MediaInfoFormat,
): String {
    val stream =
        streams.firstOrNull { it.type == MediaStreamType.SUBTITLE && it.index == index }
            ?: return format.string(R.string.state_toggle_off)
    return languageName(stream)
        ?: stream.displayTitle?.takeIf { it.isNotBlank() }
        ?: prettySubtitleCodec(stream.codec)
}

private fun AfinityMediaStream.videoText(format: MediaInfoFormat): String? =
    listOfNotNull(
            resolutionLabelFor(width ?: 0, height ?: 0),
            codec.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT),
            rangeLine(format, this),
        )
        .joinToString(" ")
        .takeIf { it.isNotEmpty() }

private fun AfinityMediaStream.audioText(): String? =
    listOfNotNull(
            languageName(this),
            codec.takeIf { it.isNotBlank() }?.let { prettyAudioCodec(it, profile) },
            channelLabel(channelLayout, channels),
        )
        .joinToString(" ")
        .takeIf { it.isNotEmpty() }
