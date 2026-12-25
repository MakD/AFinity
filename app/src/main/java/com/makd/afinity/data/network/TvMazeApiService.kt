package com.makd.afinity.data.network

import com.makd.afinity.data.models.tvmaze.TvMazeEpisode
import com.makd.afinity.data.models.tvmaze.TvMazeShow
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TvMazeApiService {
    @GET("lookup/shows")
    suspend fun findShow(
        @Query("thetvdb") tvdbId: String? = null,
        @Query("imdb") imdbId: String? = null,
    ): TvMazeShow

    @GET("shows/{show_id}/episodes")
    suspend fun getEpisodes(@Path("show_id") showId: Int): List<TvMazeEpisode>

    companion object {
        const val BASE_URL = "https://api.tvmaze.com/"
    }
}
