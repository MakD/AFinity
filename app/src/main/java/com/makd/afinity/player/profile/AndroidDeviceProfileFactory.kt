package com.makd.afinity.player.profile

import com.makd.afinity.data.models.player.VideoQuality
import javax.inject.Inject
import javax.inject.Singleton
import org.jellyfin.sdk.model.api.CodecProfile
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DirectPlayProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.ProfileCondition
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitleProfile
import org.jellyfin.sdk.model.api.TranscodingProfile
import org.jellyfin.sdk.model.api.VideoRangeType

@Singleton
class AndroidDeviceProfileFactory @Inject constructor() {

    private val capabilities by lazy { DeviceCodecs.detect() }

    private val mpvVideoRanges: Set<VideoRangeType> by lazy {
        if (HEVC_MAIN_10 in capabilities.videoProfiles[HEVC].orEmpty()) {
            capabilities.videoRanges + MPV_BASE_LAYER_RANGES
        } else {
            capabilities.videoRanges
        }
    }

    fun createExoPlayerProfile(
        quality: VideoQuality,
        maxAudioChannels: Int,
        allowHdrPassthrough: Boolean,
        allowTranscoding: Boolean,
    ): DeviceProfile {
        val directPlayProfiles = mutableListOf<DirectPlayProfile>()
        val codecProfiles = mutableListOf<CodecProfile>()

        DeviceCodecs.CONTAINERS.forEachIndexed { index, container ->
            val videoCodecs = capabilities.videoCodecsFor(index)
            val audioCodecs = capabilities.audioCodecsFor(index)

            if (videoCodecs.isNotEmpty()) {
                directPlayProfiles.add(
                    DirectPlayProfile(
                        type = DlnaProfileType.VIDEO,
                        container = container,
                        videoCodec = videoCodecs.joinToString(","),
                        audioCodec = audioCodecs.joinToString(","),
                    ),
                )
            }
            if (audioCodecs.isNotEmpty()) {
                directPlayProfiles.add(
                    DirectPlayProfile(
                        type = DlnaProfileType.AUDIO,
                        container = container,
                        audioCodec = audioCodecs.joinToString(","),
                    ),
                )
            }
        }

        capabilities.videoCodecs.forEach { codec ->
            val profiles = capabilities.videoProfiles[codec].orEmpty()
            val maxLevel = capabilities.videoLevels[codec]
            val conditions = mutableListOf<ProfileCondition>()

            if (profiles.isNotEmpty()) {
                conditions.add(
                    ProfileCondition(
                        condition = ProfileConditionType.EQUALS_ANY,
                        property = ProfileConditionValue.VIDEO_PROFILE,
                        value = profiles.joinToString("|"),
                        isRequired = false,
                    ),
                )
            }
            if (maxLevel != null) {
                conditions.add(
                    ProfileCondition(
                        condition = ProfileConditionType.LESS_THAN_EQUAL,
                        property = ProfileConditionValue.VIDEO_LEVEL,
                        value = maxLevel.toString(),
                        isRequired = false,
                    ),
                )
            }
            if (conditions.isEmpty()) return@forEach

            codecProfiles.add(
                CodecProfile(
                    type = CodecType.VIDEO,
                    codec = codec,
                    applyConditions = emptyList(),
                    conditions = conditions,
                ),
            )
        }

        globalVideoConditions(quality, allowHdrPassthrough)?.let(codecProfiles::add)

        return DeviceProfile(
            name = PROFILE_NAME,
            maxStreamingBitrate = streamingBitrate(quality),
            maxStaticBitrate = MAX_STATIC_BITRATE,
            musicStreamingTranscodingBitrate = MAX_MUSIC_TRANSCODING_BITRATE,
            directPlayProfiles = directPlayProfiles,
            transcodingProfiles =
                if (allowTranscoding) transcodingProfiles(maxAudioChannels) else emptyList(),
            containerProfiles = emptyList(),
            codecProfiles = codecProfiles,
            subtitleProfiles = EXO_SUBTITLE_PROFILES,
        )
    }

    fun createMpvProfile(
        quality: VideoQuality,
        maxAudioChannels: Int,
        allowHdrPassthrough: Boolean,
        allowTranscoding: Boolean,
    ): DeviceProfile {
        val codecProfiles =
            listOfNotNull(globalVideoConditions(quality, allowHdrPassthrough, mpvVideoRanges))

        return DeviceProfile(
            name = MPV_PROFILE_NAME,
            maxStreamingBitrate = streamingBitrate(quality),
            maxStaticBitrate = MAX_STATIC_BITRATE,
            musicStreamingTranscodingBitrate = MAX_MUSIC_TRANSCODING_BITRATE,
            directPlayProfiles =
                listOf(
                    DirectPlayProfile(type = DlnaProfileType.VIDEO, container = ""),
                    DirectPlayProfile(type = DlnaProfileType.AUDIO, container = ""),
                ),
            transcodingProfiles =
                if (allowTranscoding) transcodingProfiles(maxAudioChannels) else emptyList(),
            containerProfiles = emptyList(),
            codecProfiles = codecProfiles,
            subtitleProfiles = MPV_SUBTITLE_PROFILES,
        )
    }

    fun createDownloadProfile(
        quality: VideoQuality,
        maxAudioChannels: Int,
        allowHdrPassthrough: Boolean,
    ): DeviceProfile =
        DeviceProfile(
            name = DOWNLOAD_PROFILE_NAME,
            maxStreamingBitrate = streamingBitrate(quality),
            maxStaticBitrate = MAX_STATIC_BITRATE,
            musicStreamingTranscodingBitrate = MAX_MUSIC_TRANSCODING_BITRATE,
            directPlayProfiles =
                listOf(DirectPlayProfile(type = DlnaProfileType.VIDEO, container = "")),
            transcodingProfiles =
                listOf(
                    TranscodingProfile(
                        type = DlnaProfileType.VIDEO,
                        container = DOWNLOAD_TRANSCODE_CONTAINER,
                        videoCodec = "h264",
                        audioCodec = "aac,ac3,eac3",
                        protocol = MediaStreamProtocol.HTTP,
                        context = EncodingContext.STREAMING,
                        maxAudioChannels = maxAudioChannels.toString(),
                        conditions = emptyList(),
                    ),
                ),
            containerProfiles = emptyList(),
            codecProfiles = listOfNotNull(globalVideoConditions(quality, allowHdrPassthrough)),
            subtitleProfiles = DOWNLOAD_SUBTITLE_PROFILES,
        )

    fun createMusicProfile(maxStreamingBitrate: Int? = null): DeviceProfile {
        val directPlayProfiles = mutableListOf<DirectPlayProfile>()

        DeviceCodecs.CONTAINERS.forEachIndexed { index, container ->
            val audioCodecs = capabilities.audioCodecsFor(index)
            if (audioCodecs.isNotEmpty()) {
                directPlayProfiles.add(
                    DirectPlayProfile(
                        type = DlnaProfileType.AUDIO,
                        container = container,
                        audioCodec = audioCodecs.joinToString(","),
                    ),
                )
            }
        }

        val mp4AudioCodecs = capabilities.audioCodecsFor(DeviceCodecs.CONTAINERS.indexOf("mp4"))
        if (mp4AudioCodecs.isNotEmpty()) {
            directPlayProfiles.add(
                DirectPlayProfile(
                    type = DlnaProfileType.AUDIO,
                    container = MP4_AUDIO_CONTAINERS,
                    audioCodec = mp4AudioCodecs.joinToString(","),
                ),
            )
        }

        return DeviceProfile(
            name = MUSIC_PROFILE_NAME,
            maxStreamingBitrate = maxStreamingBitrate ?: MAX_STREAMING_BITRATE,
            maxStaticBitrate = MAX_STATIC_BITRATE,
            musicStreamingTranscodingBitrate = MAX_MUSIC_TRANSCODING_BITRATE,
            directPlayProfiles = directPlayProfiles,
            transcodingProfiles =
                listOf(
                    TranscodingProfile(
                        type = DlnaProfileType.AUDIO,
                        container = "ts",
                        videoCodec = "",
                        audioCodec = "aac",
                        protocol = MediaStreamProtocol.HLS,
                        context = EncodingContext.STREAMING,
                        conditions = emptyList(),
                    ),
                ),
            containerProfiles = emptyList(),
            codecProfiles = emptyList(),
            subtitleProfiles = emptyList(),
        )
    }

    private fun globalVideoConditions(
        quality: VideoQuality,
        allowHdrPassthrough: Boolean,
        supportedRanges: Set<VideoRangeType> = capabilities.videoRanges,
    ): CodecProfile? {
        val conditions = mutableListOf<ProfileCondition>()

        quality.maxWidth?.let { width ->
            conditions.add(
                ProfileCondition(
                    condition = ProfileConditionType.LESS_THAN_EQUAL,
                    property = ProfileConditionValue.WIDTH,
                    value = width.toString(),
                    isRequired = true,
                ),
            )
        }

        videoRangeCondition(allowHdrPassthrough, supportedRanges)?.let(conditions::add)

        if (conditions.isEmpty()) return null

        return CodecProfile(
            type = CodecType.VIDEO,
            applyConditions = emptyList(),
            conditions = conditions,
        )
    }

    private fun videoRangeCondition(
        allowHdrPassthrough: Boolean,
        supportedRanges: Set<VideoRangeType>,
    ): ProfileCondition? {
        val ranges = if (allowHdrPassthrough) supportedRanges else setOf(VideoRangeType.SDR)
        if (ranges.isEmpty()) return null

        return ProfileCondition(
            condition = ProfileConditionType.EQUALS_ANY,
            property = ProfileConditionValue.VIDEO_RANGE_TYPE,
            value = ranges.joinToString("|") { it.serialName },
            isRequired = true,
        )
    }

    private fun streamingBitrate(quality: VideoQuality): Int =
        if (quality.maxBitrate > 0) quality.maxBitrate else MAX_STREAMING_BITRATE

    private fun transcodingAudioCodecs(): String {
        val supported = TS_AUDIO_CODECS.filter { it in capabilities.audioCodecs }
        return (if ("aac" in supported) supported else supported + "aac").joinToString(",")
    }

    private fun transcodingProfiles(maxAudioChannels: Int): List<TranscodingProfile> =
        listOf(
            TranscodingProfile(
                type = DlnaProfileType.VIDEO,
                container = "ts",
                videoCodec = "h264",
                audioCodec = transcodingAudioCodecs(),
                protocol = MediaStreamProtocol.HLS,
                context = EncodingContext.STREAMING,
                maxAudioChannels = maxAudioChannels.toString(),
                minSegments = 1,
                breakOnNonKeyFrames = false,
                conditions = emptyList(),
            ),
            TranscodingProfile(
                type = DlnaProfileType.AUDIO,
                container = "mp3",
                videoCodec = "",
                audioCodec = "mp3",
                protocol = MediaStreamProtocol.HTTP,
                context = EncodingContext.STREAMING,
                conditions = emptyList(),
            ),
        )

    companion object {
        const val DOWNLOAD_TRANSCODE_CONTAINER = "mp4"

        private const val PROFILE_NAME = "AFinity Android"
        private const val MPV_PROFILE_NAME = "AFinity Android (MPV)"
        private const val MUSIC_PROFILE_NAME = "AFinity Android (Music)"
        private const val MP4_AUDIO_CONTAINERS = "m4a,m4b"
        private const val DOWNLOAD_PROFILE_NAME = "AFinity Android (Download)"

        private const val MAX_STREAMING_BITRATE = 120_000_000
        private const val MAX_STATIC_BITRATE = 100_000_000
        private const val MAX_MUSIC_TRANSCODING_BITRATE = 384_000

        private const val HEVC = "hevc"
        private const val HEVC_MAIN_10 = "Main 10"

        private val MPV_BASE_LAYER_RANGES =
            setOf(VideoRangeType.DOVI_WITH_EL, VideoRangeType.DOVI_WITH_ELHDR10_PLUS)

        private val TS_AUDIO_CODECS =
            listOf("mp1", "mp2", "mp3", "aac", "ac3", "eac3", "dts", "mlp", "truehd")

        val DOWNLOAD_TEXT_SUBTITLE_CODECS =
            setOf("srt", "subrip", "vtt", "webvtt", "ass", "ssa", "ttml", "mov_text")

        private val DOWNLOAD_SUBTITLE_PROFILES =
            listOf("srt", "subrip", "vtt", "webvtt", "ass", "ssa", "ttml").map {
                SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EXTERNAL)
            } +
                listOf("pgssub", "dvdsub", "dvbsub").map {
                    SubtitleProfile(format = it, method = SubtitleDeliveryMethod.ENCODE)
                }

        private val EXO_SUBTITLE_PROFILES =
            listOf("subrip", "srt", "ttml", "pgssub", "dvbsub").map {
                SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EMBED)
            } +
                listOf("srt", "subrip", "ttml", "vtt", "webvtt", "ass", "ssa").map {
                    SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EXTERNAL)
                }

        private val MPV_SUBTITLE_PROFILES =
            listOf("subrip", "srt", "ttml", "ass", "ssa", "pgssub", "dvbsub").map {
                SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EMBED)
            } +
                listOf("srt", "subrip", "ttml", "vtt", "webvtt", "ass", "ssa", "sub", "idx").map {
                    SubtitleProfile(format = it, method = SubtitleDeliveryMethod.EXTERNAL)
                }
    }
}
