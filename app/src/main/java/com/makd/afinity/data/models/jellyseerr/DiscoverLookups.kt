package com.makd.afinity.data.models.jellyseerr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbCompany(
    @SerialName("id") val id: Int,
    @SerialName("name") val name: String,
    @SerialName("logo_path") val logoPath: String? = null,
)

@Serializable
data class TmdbCompanySearchResponse(
    @SerialName("page") val page: Int = 1,
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_results") val totalResults: Int = 0,
    @SerialName("results") val results: List<TmdbCompany> = emptyList(),
)

@Serializable
data class SeerrLanguage(
    @SerialName("iso_639_1") val isoCode: String,
    @SerialName("english_name") val englishName: String = "",
    @SerialName("name") val name: String = "",
)
