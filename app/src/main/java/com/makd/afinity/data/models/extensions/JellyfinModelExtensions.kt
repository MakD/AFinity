package com.makd.afinity.data.models.extensions

import android.net.Uri
import androidx.core.net.toUri
import com.makd.afinity.data.image.ImageRef
import com.makd.afinity.data.models.livetv.AfinityChannel
import com.makd.afinity.data.models.livetv.AfinityProgram
import com.makd.afinity.data.models.livetv.ChannelType
import com.makd.afinity.data.models.media.AfinityAudiobook
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityExternalUrl
import com.makd.afinity.data.models.media.AfinityFolder
import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityMusicVideoArtist
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityPersonDetail
import com.makd.afinity.data.models.media.AfinityPersonImage
import com.makd.afinity.data.models.media.AfinityPhoto
import com.makd.afinity.data.models.media.AfinityPhotoAlbum
import com.makd.afinity.data.models.media.AfinityPhotoExif
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinitySource
import com.makd.afinity.data.models.media.AfinitySourceType
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.data.models.media.AfinityVideoPlaylist
import com.makd.afinity.data.models.media.BookFormat
import com.makd.afinity.data.models.media.toAfinityExternalUrl
import com.makd.afinity.data.models.media.toAfinityMediaStream
import com.makd.afinity.data.models.media.toAfinityTrickplayInfoMap
import com.makd.afinity.data.models.media.uprightAspectRatio
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.BaseItemPerson
import org.jellyfin.sdk.model.api.ImageFormat
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.LocationType
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.PlayAccess
import org.jellyfin.sdk.model.api.RecordingStatus

fun BaseItemDto.toAfinityExternalUrls(): List<AfinityExternalUrl>? {
    return externalUrls?.map { it.toAfinityExternalUrl() }
}

fun BaseItemDto.toAfinityItem(baseUrl: String): AfinityItem? {
    return when (type) {
        BaseItemKind.MOVIE -> toAfinityMovie(baseUrl)
        BaseItemKind.EPISODE -> toAfinityEpisode(baseUrl)
        BaseItemKind.SEASON -> toAfinitySeason(baseUrl)
        BaseItemKind.SERIES -> toAfinityShow(baseUrl)
        BaseItemKind.BOX_SET -> toAfinityBoxSet(baseUrl)
        BaseItemKind.PLAYLIST -> toAfinityVideoPlaylist(baseUrl)
        BaseItemKind.FOLDER -> toAfinityFolder(baseUrl)
        BaseItemKind.VIDEO -> toAfinityVideo(baseUrl)
        BaseItemKind.MUSIC_VIDEO -> toAfinityMusicVideo(baseUrl)
        BaseItemKind.PHOTO -> toAfinityPhoto(baseUrl)
        BaseItemKind.PHOTO_ALBUM -> toAfinityPhotoAlbum(baseUrl)
        BaseItemKind.BOOK -> toAfinityBook(baseUrl)
        BaseItemKind.AUDIO_BOOK -> toAfinityAudiobook(baseUrl)
        else -> null
    }
}

private fun BaseItemDto.toAfinitySources(baseUrl: String): List<AfinitySource> =
    mediaSources?.map { mediaSource ->
        AfinitySource(
            id = mediaSource.id.orEmpty(),
            name = mediaSource.name.orEmpty(),
            type = AfinitySourceType.REMOTE,
            path = mediaSource.path.orEmpty(),
            size = mediaSource.size ?: 0L,
            bitrate = mediaSource.bitrate?.toLong(),
            container = mediaSource.container,
            mediaStreams =
                mediaSource.mediaStreams?.map { mediaStream ->
                    mediaStream.toAfinityMediaStream(baseUrl)
                } ?: emptyList(),
            runtimeTicks = mediaSource.runTimeTicks,
            isGrouped = mediaSource.type == MediaSourceType.GROUPING,
        )
    } ?: emptyList()

fun BaseItemDto.toAfinityMovie(baseUrl: String): AfinityMovie {
    return AfinityMovie(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = toAfinitySources(baseUrl),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        premiereDate = premiereDate,
        dateCreated = dateCreated,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        genres = genres ?: emptyList(),
        communityRating = communityRating,
        officialRating = officialRating,
        criticRating = criticRating,
        status = status ?: "Ended",
        productionYear = productionYear,
        endDate = endDate,
        trailer = remoteTrailers?.firstOrNull()?.url,
        tagline = taglines?.firstOrNull(),
        images = toAfinityImages(baseUrl),
        chapters = toAfinityChapters(),
        trickplayInfo = trickplay?.toAfinityTrickplayInfoMap(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinityShow(baseUrl: String): AfinityShow {
    return AfinityShow(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = toAfinitySources(baseUrl),
        seasons = emptyList(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        unplayedItemCount = userData?.unplayedItemCount,
        genres = genres ?: emptyList(),
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        runtimeTicks = runTimeTicks ?: 0,
        communityRating = communityRating,
        officialRating = officialRating,
        status = status ?: "Ended",
        productionYear = productionYear,
        premiereDate = premiereDate,
        dateCreated = dateCreated,
        dateLastContentAdded = dateLastMediaAdded,
        endDate = endDate,
        trailer = remoteTrailers?.firstOrNull()?.url,
        tagline = taglines?.firstOrNull(),
        seasonCount = childCount,
        episodeCount = recursiveItemCount,
        images = toAfinityImages(baseUrl),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinitySeason(baseUrl: String): AfinitySeason {
    return AfinitySeason(
        id = id,
        name = name.orEmpty(),
        seriesId = seriesId!!,
        seriesName = seriesName.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = emptyList(),
        indexNumber = indexNumber ?: 0,
        episodes = emptyList(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        episodeCount = childCount,
        productionYear = productionYear,
        premiereDate = premiereDate,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
        missing = locationType == LocationType.VIRTUAL && recursiveItemCount == 0,
    )
}

fun BaseItemDto.toAfinityEpisode(baseUrl: String): AfinityEpisode? {
    return try {
        AfinityEpisode(
            id = id,
            name = name.orEmpty(),
            originalTitle = originalTitle,
            overview = overview.orEmpty(),
            indexNumber = indexNumber ?: 0,
            indexNumberEnd = indexNumberEnd,
            parentIndexNumber = parentIndexNumber ?: 0,
            sources =
                mediaSources?.map { mediaSource ->
                    AfinitySource(
                        id = mediaSource.id.orEmpty(),
                        name = mediaSource.name.orEmpty(),
                        type = AfinitySourceType.REMOTE,
                        path = mediaSource.path.orEmpty(),
                        size = mediaSource.size ?: 0L,
                        bitrate = mediaSource.bitrate?.toLong(),
                        container = mediaSource.container,
                        mediaStreams =
                            mediaSource.mediaStreams?.map { mediaStream ->
                                mediaStream.toAfinityMediaStream(baseUrl)
                            } ?: emptyList(),
                        runtimeTicks = mediaSource.runTimeTicks,
                        isGrouped = mediaSource.type == MediaSourceType.GROUPING,
                    )
                } ?: emptyList(),
            played = userData?.played == true,
            favorite = userData?.isFavorite == true,
            canPlay = playAccess != PlayAccess.NONE,
            canDownload = canDownload == true,
            runtimeTicks = runTimeTicks ?: 0,
            playbackPositionTicks = userData?.playbackPositionTicks ?: 0L,
            premiereDate = premiereDate,
            seriesName = seriesName.orEmpty(),
            seriesId = seriesId!!,
            seriesLogo = null,
            seriesLogoBlurHash = null,
            seasonId = seasonId!!,
            communityRating = communityRating,
            people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
            missing = locationType == LocationType.VIRTUAL,
            images = toAfinityImages(baseUrl),
            chapters = toAfinityChapters(),
            trickplayInfo = trickplay?.toAfinityTrickplayInfoMap(),
            providerIds =
                providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
            externalUrls = toAfinityExternalUrls(),
            liked = userData?.likes == true,
        )
    } catch (_: NullPointerException) {
        null
    }
}

fun BaseItemDto.toAfinityBoxSet(baseUrl: String): AfinityBoxSet {
    return AfinityBoxSet(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        chapters = toAfinityChapters(),
        items = emptyList(),
        itemCount = childCount,
        playedPercentage = userData?.playedPercentage,
        productionYear = productionYear,
        genres = genres ?: emptyList(),
        communityRating = communityRating,
        officialRating = officialRating,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinityVideoPlaylist(baseUrl: String): AfinityVideoPlaylist {
    return AfinityVideoPlaylist(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl, ImageFormat.JPG),
        chapters = toAfinityChapters(),
        items = emptyList(),
        itemCount = childCount,
        genres = genres ?: emptyList(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinityFolder(baseUrl: String): AfinityFolder {
    return AfinityFolder(
        id = id,
        name = name.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinityPersonDetail(baseUrl: String): AfinityPersonDetail {
    return AfinityPersonDetail(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        images = toAfinityImages(baseUrl),
        premiereDate = premiereDate,
        endDate = endDate,
        productionLocations = productionLocations ?: emptyList(),
        externalUrls = externalUrls?.map { it.toAfinityExternalUrl() },
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        favorite = userData?.isFavorite ?: false,
    )
}

fun BaseItemDto.toAfinityImages(baseUrl: String, imageFormat: ImageFormat? = null): AfinityImages {
    val baseUri = ImageRef.jellyfinBaseOr(serverId, baseUrl).toUri()

    fun Uri.Builder.withFormat(): Uri.Builder =
        if (imageFormat == null) this else appendQueryParameter("format", imageFormat.serialName)

    fun imageUri(itemId: UUID, path: String, tag: String): Uri =
        baseUri
            .buildUpon()
            .appendEncodedPath("Items/$itemId/Images/$path")
            .appendQueryParameter("tag", tag)
            .build()

    val ownPrimaryTag = imageTags?.get(ImageType.PRIMARY)
    val viewPrimaryOwner = parentPrimaryImageItemId
    val viewPrimaryTag = parentPrimaryImageTag.takeIf {
        ownPrimaryTag == null &&
            viewPrimaryOwner != null &&
            (type == BaseItemKind.USER_VIEW || type == BaseItemKind.COLLECTION_FOLDER)
    }

    return AfinityImages(
        primary =
            ownPrimaryTag?.let { tag ->
                baseUri
                    .buildUpon()
                    .appendEncodedPath("Items/$id/Images/Primary")
                    .appendQueryParameter("tag", tag)
                    .withFormat()
                    .build()
            }
                ?: viewPrimaryTag?.let { tag ->
                    baseUri
                        .buildUpon()
                        .appendEncodedPath("Items/$viewPrimaryOwner/Images/Primary")
                        .appendQueryParameter("tag", tag)
                        .withFormat()
                        .build()
                },
        thumb =
            imageTags?.get(ImageType.THUMB)?.let { tag ->
                baseUri
                    .buildUpon()
                    .appendEncodedPath("Items/$id/Images/Thumb")
                    .appendQueryParameter("tag", tag)
                    .withFormat()
                    .build()
            },
        backdrop =
            backdropImageTags?.firstOrNull()?.let { tag ->
                baseUri
                    .buildUpon()
                    .appendEncodedPath("Items/$id/Images/Backdrop/0")
                    .appendQueryParameter("tag", tag)
                    .withFormat()
                    .build()
            },
        logo =
            imageTags?.get(ImageType.LOGO)?.let { tag ->
                baseUri
                    .buildUpon()
                    .appendEncodedPath("Items/$id/Images/Logo")
                    .appendQueryParameter("tag", tag)
                    .build()
            },
        showPrimary =
            seriesPrimaryImageTag?.let { tag ->
                baseUri
                    .buildUpon()
                    .appendEncodedPath("Items/$seriesId/Images/Primary")
                    .appendQueryParameter("tag", tag)
                    .build()
            },
        showBackdrop =
            run {
                val backdropTag = parentBackdropImageTags?.firstOrNull()
                val backdropOwner = parentBackdropItemId ?: seriesId
                if (backdropTag != null && backdropOwner != null)
                    imageUri(backdropOwner, "Backdrop/0", backdropTag)
                else null
            },
        showThumb =
            run {
                val seriesThumbTag = seriesThumbImageTag
                val seriesThumbOwner = seriesId
                val parentThumbTag = parentThumbImageTag
                val parentThumbOwner = parentThumbItemId
                when {
                    seriesThumbTag != null && seriesThumbOwner != null ->
                        imageUri(seriesThumbOwner, "Thumb", seriesThumbTag)

                    parentThumbTag != null && parentThumbOwner != null ->
                        imageUri(parentThumbOwner, "Thumb", parentThumbTag)

                    else -> null
                }
            },
        showLogo =
            run {
                val logoTag = parentLogoImageTag
                val logoOwner = parentLogoItemId ?: seriesId
                if (logoTag != null && logoOwner != null) imageUri(logoOwner, "Logo", logoTag)
                else null
            },
        primaryImageBlurHash =
            imageBlurHashes?.get(ImageType.PRIMARY)?.let { hashes ->
                if (viewPrimaryTag != null) hashes[viewPrimaryTag]
                else ownPrimaryTag?.let { hashes[it] } ?: hashes.values.firstOrNull()
            },
        backdropImageBlurHash = imageBlurHashes?.get(ImageType.BACKDROP)?.values?.firstOrNull(),
        thumbImageBlurHash = imageBlurHashes?.get(ImageType.THUMB)?.values?.firstOrNull(),
        logoImageBlurHash = imageBlurHashes?.get(ImageType.LOGO)?.values?.firstOrNull(),
    )
}

fun BaseItemDto.toAfinityChapters(): List<AfinityChapter> {
    return chapters?.mapIndexed { index, chapter ->
        AfinityChapter(
            startPosition = chapter.startPositionTicks / 10000,
            name = chapter.name,
            imageIndex = if (chapter.imagePath.isNullOrEmpty()) null else index,
            imageTag = chapter.imageTag,
        )
    } ?: emptyList()
}

fun BaseItemDto.toAfinityVideo(baseUrl: String): AfinityVideo {
    return AfinityVideo(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = toAfinitySources(baseUrl),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        premiereDate = premiereDate,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        genres = genres ?: emptyList(),
        communityRating = communityRating,
        officialRating = officialRating,
        criticRating = criticRating,
        status = status ?: "Ended",
        productionYear = productionYear,
        endDate = endDate,
        trailer = remoteTrailers?.firstOrNull()?.url,
        tagline = taglines?.firstOrNull(),
        images = toAfinityImages(baseUrl),
        chapters = toAfinityChapters(),
        trickplayInfo = null,
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
        extraType = extraType,
    )
}

fun BaseItemDto.toAfinityMusicVideo(baseUrl: String): AfinityMusicVideo {
    return AfinityMusicVideo(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = toAfinitySources(baseUrl),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        liked = userData?.likes == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        chapters = toAfinityChapters(),
        trickplayInfo = trickplay?.toAfinityTrickplayInfoMap(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        artists = artists?.filter { it.isNotBlank() }.orEmpty(),
        artistItems =
            artistItems
                ?.mapNotNull { pair ->
                    pair.name
                        ?.takeIf { it.isNotBlank() }
                        ?.let { AfinityMusicVideoArtist(pair.id, it) }
                }
                .orEmpty(),
        album = album?.takeIf { it.isNotBlank() },
        albumId = albumId,
        parentId = parentId,
        premiereDate = premiereDate,
        dateCreated = dateCreated,
        productionYear = productionYear,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        genres = genres ?: emptyList(),
        studios = studios?.mapNotNull { it.name?.takeIf { name -> name.isNotBlank() } }.orEmpty(),
        tags = tags ?: emptyList(),
        communityRating = communityRating,
        officialRating = officialRating,
        criticRating = criticRating,
        tagline = taglines?.firstOrNull(),
        mediaSourceCount = mediaSourceCount,
    )
}

fun BaseItemDto.toAfinityPhoto(baseUrl: String): AfinityPhoto {
    return AfinityPhoto(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        liked = userData?.likes == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        images = toAfinityImages(baseUrl),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        parentId = parentId,
        albumId = albumId,
        album = album?.takeIf { it.isNotBlank() },
        width = width,
        height = height,
        orientation = imageOrientation,
        aspectRatio = uprightAspectRatio(primaryImageAspectRatio, width, height, imageOrientation),
        dateTaken = premiereDate,
        dateCreated = dateCreated,
        productionYear = productionYear,
        genres = genres ?: emptyList(),
        tags = tags ?: emptyList(),
        communityRating = communityRating,
        exif =
            AfinityPhotoExif(
                cameraMake = cameraMake?.takeIf { it.isNotBlank() },
                cameraModel = cameraModel?.takeIf { it.isNotBlank() },
                software = software?.takeIf { it.isNotBlank() },
                exposureTime = exposureTime,
                focalLength = focalLength,
                aperture = aperture,
                shutterSpeed = shutterSpeed,
                isoSpeedRating = isoSpeedRating,
                latitude = latitude,
                longitude = longitude,
                altitude = altitude,
            ),
        fileName =
            path?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() },
    )
}

fun BaseItemDto.toAfinityPhotoAlbum(baseUrl: String): AfinityPhotoAlbum {
    return AfinityPhotoAlbum(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        liked = userData?.likes == true,
        canPlay = playAccess != PlayAccess.NONE,
        images = toAfinityImages(baseUrl),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        parentId = parentId,
        childCount = recursiveItemCount ?: childCount,
        aspectRatio = primaryImageAspectRatio?.takeIf { it > 0.0 }?.toFloat(),
        dateCreated = dateCreated,
    )
}

fun BaseItemDto.toAfinityBook(baseUrl: String): AfinityBook {
    return AfinityBook(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        liked = userData?.likes == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls()?.distinctBy { it.url },
        seriesName = seriesName?.takeIf { it.isNotBlank() },
        seriesIndex = indexNumber,
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        publisher = studios?.firstOrNull()?.name,
        premiereDate = premiereDate,
        productionYear = productionYear,
        genres = genres ?: emptyList(),
        tags = tags ?: emptyList(),
        communityRating = communityRating,
        dateCreated = dateCreated,
        format = BookFormat.fromPath(path),
        parentId = parentId,
        lastPlayedDate = userData?.lastPlayedDate,
    )
}

fun BaseItemDto.toAfinityAudiobook(baseUrl: String): AfinityAudiobook {
    return AfinityAudiobook(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        liked = userData?.likes == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        unplayedItemCount = userData?.unplayedItemCount,
        images = toAfinityImages(baseUrl),
        chapters = toAfinityChapters(),
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls()?.distinctBy { it.url },
        album = album?.takeIf { it.isNotBlank() },
        people = people?.map { it.toAfinityPerson(baseUrl, serverId) } ?: emptyList(),
        publisher = studios?.firstOrNull()?.name,
        premiereDate = premiereDate,
        productionYear = productionYear,
        genres = genres ?: emptyList(),
        communityRating = communityRating,
        dateCreated = dateCreated,
        parentId = parentId,
        trackNumber = indexNumber,
        discNumber = parentIndexNumber,
        container = container,
        lastPlayedDate = userData?.lastPlayedDate,
    )
}

fun BaseItemPerson.toAfinityPerson(baseUrl: String, serverId: String? = null): AfinityPerson {
    val baseUri = ImageRef.jellyfinBaseOr(serverId, baseUrl).toUri()

    val personImage =
        AfinityPersonImage(
            uri =
                primaryImageTag?.let { tag ->
                    baseUri
                        .buildUpon()
                        .appendEncodedPath("Items/$id/Images/Primary")
                        .appendQueryParameter("tag", tag)
                        .build()
                },
            blurHash = imageBlurHashes?.get(ImageType.PRIMARY)?.get(primaryImageTag),
        )

    return AfinityPerson(
        id = id,
        name = name.orEmpty(),
        type = type,
        role = role.orEmpty(),
        image = personImage,
    )
}

fun BaseItemDto.toAfinityChannel(
    baseUrl: String,
    currentProgram: AfinityProgram? = null,
): AfinityChannel {
    val afinityChannelType =
        when (channelType) {
            org.jellyfin.sdk.model.api.ChannelType.RADIO -> ChannelType.RADIO
            org.jellyfin.sdk.model.api.ChannelType.TV -> ChannelType.TV
            else -> ChannelType.TV
        }

    return AfinityChannel(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        favorite = userData?.isFavorite == true,
        images = toAfinityImages(baseUrl),
        channelNumber = channelNumber,
        channelType = afinityChannelType,
        currentProgram = currentProgram,
        serviceName = null,
        providerIds = providerIds?.mapNotNull { (key, value) -> value?.let { key to it } }?.toMap(),
        externalUrls = toAfinityExternalUrls(),
        liked = userData?.likes == true,
    )
}

fun BaseItemDto.toAfinityProgram(baseUrl: String): AfinityProgram {
    return AfinityProgram(
        id = id,
        channelId = channelId ?: id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        startDate = startDate,
        endDate = endDate,
        images = toAfinityImages(baseUrl),
        isLive = isLive == true,
        isNew = isSeries == true && isRepeat != true,
        isPremiere = isPremiere == true,
        isRepeat = isRepeat == true,
        isSeries = isSeries == true,
        isMovie = isMovie == true,
        isNews = isNews == true,
        isKids = isKids == true,
        isSports = isSports == true,
        isHd = isHd == true,
        audio = audio,
        episodeTitle = episodeTitle,
        seriesName = seriesName,
        seasonNumber = parentIndexNumber,
        episodeNumber = indexNumber,
        productionYear = productionYear,
        originalAirDate = premiereDate,
        genres = genres ?: emptyList(),
        tags = tags ?: emptyList(),
        officialRating = officialRating,
        communityRating = communityRating,
        externalUrls = toAfinityExternalUrls(),
        channelName = channelName,
        channelNumber = channelNumber,
        channelLogo =
            channelId?.let { channel ->
                channelPrimaryImageTag?.let { tag ->
                    ImageRef.jellyfinBaseOr(serverId, baseUrl)
                        .toUri()
                        .buildUpon()
                        .appendEncodedPath("Items/$channel/Images/Primary")
                        .appendQueryParameter("tag", tag)
                        .build()
                }
            },
        timerId = timerId,
        seriesTimerId = seriesTimerId,
        timerStatus =
            status?.let { value -> RecordingStatus.entries.firstOrNull { it.serialName == value } },
    )
}
