package com.makd.afinity.data.models.media

import java.time.LocalDateTime
import java.util.UUID
import org.jellyfin.sdk.model.api.PersonKind

data class AfinityPersonDetail(
    val id: UUID,
    val name: String,
    val overview: String,
    val images: AfinityImages,
    val premiereDate: LocalDateTime?,
    val endDate: LocalDateTime?,
    val productionLocations: List<String>,
    val externalUrls: List<AfinityExternalUrl>?,
    val providerIds: Map<String, String>? = null,
    val favorite: Boolean = false,
)

fun AfinityPersonDetail.toPerson(): AfinityPerson =
    AfinityPerson(
        id = id,
        name = name,
        type = PersonKind.UNKNOWN,
        role = "",
        image = AfinityPersonImage(uri = images.primary, blurHash = images.primaryImageBlurHash),
    )

fun AfinityPerson.toPersonDetail(): AfinityPersonDetail =
    AfinityPersonDetail(
        id = id,
        name = name,
        overview = "",
        images = AfinityImages(primary = image.uri, primaryImageBlurHash = image.blurHash),
        premiereDate = null,
        endDate = null,
        productionLocations = emptyList(),
        externalUrls = null,
    )
