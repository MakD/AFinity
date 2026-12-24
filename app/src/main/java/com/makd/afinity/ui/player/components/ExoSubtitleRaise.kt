package com.makd.afinity.ui.player.components

import android.graphics.Rect
import android.view.View
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView

@UnstableApi
internal class ExoSubtitleRaise {
    private var view: PlayerView? = null
    private var player: Player? = null

    private val cueListener =
        object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) = apply()
        }

    var clearance = 0
        set(value) {
            if (field == value) return
            field = value
            apply()
        }

    fun attach(view: PlayerView, player: Player) {
        detach()
        this.view = view
        this.player = player
        player.addListener(cueListener)
    }

    fun detach() {
        player?.removeListener(cueListener)
        player = null
        view = null
    }

    fun apply() {
        val playerView = view ?: return
        val currentPlayer = player ?: return
        val subtitles = playerView.subtitleView ?: return
        val output = subtitles.getChildAt(0) ?: return
        val covered = coveredHeight(playerView, subtitles)
        val images = currentPlayer.currentCues.cues.filter { it.bitmap != null }

        val padding = if (images.isEmpty()) covered else 0
        if (output.paddingBottom != padding) {
            output.setPadding(0, 0, 0, padding)
            output.invalidate()
        }
        output.translationY =
            if (images.isEmpty() || covered == 0 || currentPlayer.showsStyledSubtitles()) 0f
            else -imageShift(images, output, covered)
    }

    private fun coveredHeight(playerView: PlayerView, subtitles: View): Int {
        if (clearance == 0 || subtitles.height == 0) return 0
        val bounds = Rect(0, 0, subtitles.width, subtitles.height)
        playerView.offsetDescendantRectToMyCoords(subtitles, bounds)
        val spaceBelow = playerView.height - bounds.bottom
        return (clearance - spaceBelow).coerceIn(0, subtitles.height / 2)
    }

    private fun imageShift(images: List<Cue>, output: View, covered: Int): Float {
        val spans = images.mapNotNull { it.verticalSpan(output.width, output.height) }
        if (spans.isEmpty()) return 0f
        val top = spans.minOf { it.first }.coerceAtLeast(0f)
        val bottom = spans.maxOf { it.second }
        return (bottom - (output.height - covered)).coerceIn(0f, top)
    }

    private fun Cue.verticalSpan(width: Int, height: Int): Pair<Float, Float>? {
        val image = bitmap ?: return null
        if (line == Cue.DIMEN_UNSET || lineType != Cue.LINE_TYPE_FRACTION) return null
        val imageHeight =
            when {
                bitmapHeight != Cue.DIMEN_UNSET -> bitmapHeight * height
                size != Cue.DIMEN_UNSET && image.width > 0 ->
                    size * width * image.height / image.width
                else -> return null
            }
        val anchor = line * height
        val top =
            when (lineAnchor) {
                Cue.ANCHOR_TYPE_END -> anchor - imageHeight
                Cue.ANCHOR_TYPE_MIDDLE -> anchor - imageHeight / 2
                else -> anchor
            }
        return top to top + imageHeight
    }

    private fun Player.showsStyledSubtitles(): Boolean =
        currentTracks.groups.any { group ->
            group.type == C.TRACK_TYPE_TEXT &&
                (0 until group.length).any { index ->
                    val format = group.getTrackFormat(index)
                    group.isTrackSelected(index) &&
                        (format.sampleMimeType == MimeTypes.TEXT_SSA ||
                            format.codecs == MimeTypes.TEXT_SSA)
                }
        }
}
