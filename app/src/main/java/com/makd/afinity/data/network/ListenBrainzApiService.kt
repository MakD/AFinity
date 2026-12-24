package com.makd.afinity.data.network

import com.makd.afinity.data.models.listenbrainz.ListenBrainzRecording
import com.makd.afinity.data.models.listenbrainz.ListenBrainzTokenStatus
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

interface ListenBrainzApiService {
    @GET("1/popularity/top-recordings-for-artist/{artistMbid}")
    suspend fun getTopRecordings(
        @Path("artistMbid") artistMbid: String,
        @Header("Authorization") authorization: String,
    ): List<ListenBrainzRecording>

    @GET("1/validate-token")
    suspend fun validateToken(
        @Header("Authorization") authorization: String,
    ): ListenBrainzTokenStatus

    companion object {
        fun authorization(token: String): String = "Token $token"
    }
}
