package com.makd.afinity.player

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.makd.afinity.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol

class ServerStreamAuth(val authorization: String, serverUrls: Collection<String>) {
    private val servers = serverUrls.mapNotNull { it.toHttpUrlOrNull() }

    fun covers(url: HttpUrl): Boolean = servers.any {
        it.host == url.host && (url.isHttps || !it.isHttps)
    }
}

@UnstableApi
object ServerStreamHttp {
    const val USER_AGENT = "AFinity/${BuildConfig.VERSION_NAME} (Android; ExoPlayer)"

    private val baseClient by lazy {
        OkHttpClient.Builder().protocols(listOf(Protocol.HTTP_1_1)).build()
    }

    fun dataSourceFactory(
        timeoutMs: Long,
        currentAuth: () -> ServerStreamAuth?,
    ): OkHttpDataSource.Factory =
        OkHttpDataSource.Factory(client(timeoutMs, currentAuth)).setUserAgent(USER_AGENT)

    private fun client(timeoutMs: Long, currentAuth: () -> ServerStreamAuth?): OkHttpClient =
        baseClient
            .newBuilder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val auth = currentAuth()?.takeIf { it.covers(request.url) }
                chain.proceed(
                    if (auth == null) {
                        request
                    } else {
                        request.newBuilder().header("Authorization", auth.authorization).build()
                    },
                )
            }
            .build()
}
