package com.makd.afinity.ui.player

import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import com.makd.afinity.data.models.media.AfinityVideo
import java.util.UUID
import timber.log.Timber

object PlayerLauncher {

    @UnstableApi
    fun launch(
        context: Context,
        itemId: UUID,
        mediaSourceId: String,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        startPositionMs: Long = 0L,
        seasonId: UUID? = null,
        shuffle: Boolean = false,
        playlistId: UUID? = null,
        collectionId: UUID? = null,
        explicitStart: Boolean = false,
    ) {
        Timber.d(
            "PlayerLauncher: Launching player for item $itemId, seasonId=$seasonId, shuffle=$shuffle",
        )

        val intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra("itemId", itemId.toString())
                putExtra("mediaSourceId", mediaSourceId)
                audioStreamIndex?.let { putExtra("audioStreamIndex", it) }
                subtitleStreamIndex?.let { putExtra("subtitleStreamIndex", it) }
                putExtra("startPositionMs", startPositionMs)
                playlistId?.let { putExtra("playlistId", it.toString()) }
                collectionId?.let { putExtra("collectionId", it.toString()) }
                seasonId?.let { putExtra("seasonId", it.toString()) }
                putExtra("shuffle", shuffle)
                putExtra("explicitStart", explicitStart)

                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

        context.startActivity(intent)
    }

    @UnstableApi
    fun launchTrailer(context: Context, trailer: AfinityVideo): Boolean {
        val mediaSourceId = trailer.sources.firstOrNull()?.id ?: return false
        launch(context = context, itemId = trailer.id, mediaSourceId = mediaSourceId)
        return true
    }

    @UnstableApi
    fun launchCastRemote(
        context: Context,
        itemId: UUID,
        mediaSourceId: String,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        positionMs: Long,
    ) {
        Timber.d("PlayerLauncher: Opening cast remote for item $itemId")

        val intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra("itemId", itemId.toString())
                putExtra("mediaSourceId", mediaSourceId)
                audioStreamIndex?.let { putExtra("audioStreamIndex", it) }
                subtitleStreamIndex?.let { putExtra("subtitleStreamIndex", it) }
                putExtra("startPositionMs", positionMs.coerceAtLeast(1L))
                putExtra("attachToCast", true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

        context.startActivity(intent)
    }

    @UnstableApi
    fun launchLiveChannel(context: Context, channelId: UUID, channelName: String) {
        Timber.d("PlayerLauncher: Launching live channel $channelName ($channelId)")

        val intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra("itemId", channelId.toString())
                putExtra("mediaSourceId", channelId.toString())
                putExtra("isLiveChannel", true)
                putExtra("channelName", channelName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

        context.startActivity(intent)
    }
}
