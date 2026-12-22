package com.makd.afinity.player.tv

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.makd.afinity.data.models.player.SurroundPassthrough

@OptIn(UnstableApi::class)
private val AppDecodedAudio = setOf(MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD)

@OptIn(UnstableApi::class)
internal fun tvRenderersFactory(
    context: Context,
    surroundPassthrough: SurroundPassthrough,
): DefaultRenderersFactory =
    DefaultRenderersFactory(context)
        .setEnableDecoderFallback(true)
        .setExtensionRendererMode(
            when (surroundPassthrough) {
                SurroundPassthrough.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                SurroundPassthrough.OFF -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            },
        )
        .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            if (mimeType in AppDecodedAudio) {
                emptyList()
            } else {
                MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder,
                )
            }
        }
