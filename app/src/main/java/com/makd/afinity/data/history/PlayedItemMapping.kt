package com.makd.afinity.data.history

import com.makd.afinity.data.database.entities.PlayedItemEntity
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType

internal fun BaseItemDto.toPlayedItem(serverId: String, itemId: UUID, now: Long) =
    PlayedItemEntity(
        serverId = serverId,
        itemId = itemId,
        state = PlayedItemEntity.STATE_OK,
        type = type.serialName,
        name = name,
        seriesId = seriesId,
        seriesName = seriesName,
        seasonNumber = parentIndexNumber,
        episodeNumber = indexNumber,
        albumId = albumId,
        albumName = album,
        albumArtist = albumArtist,
        artistIds = artistItems.orEmpty().map { it.id.toString() },
        artistNames = artistItems?.mapNotNull { it.name } ?: artists.orEmpty(),
        genres = genres.orEmpty(),
        runtimeTicks = runTimeTicks ?: 0L,
        productionYear = productionYear,
        primaryImageTag = imageTags?.get(ImageType.PRIMARY),
        fetchedAt = now,
    )
