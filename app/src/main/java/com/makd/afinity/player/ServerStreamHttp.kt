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

    private val TOKEN_QUERY_KEYS = setOf("apikey", "api_key")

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
            .addInterceptor { chain ->
                val request = chain.request()
                val auth = currentAuth()
                val url =
                    if (auth?.covers(request.url) == true) {
                        withoutToken(request.url)
                    } else {
                        request.url
                    }
                chain.proceed(
                    request.newBuilder().url(url).tag(ServerStreamAuth::class.java, auth).build(),
                )
            }
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val auth =
                    request.tag(ServerStreamAuth::class.java)?.takeIf { it.covers(request.url) }
                chain.proceed(
                    if (auth == null) {
                        request
                    } else {
                        request.newBuilder().header("Authorization", auth.authorization).build()
                    },
                )
            }
            .build()

    private fun withoutToken(url: HttpUrl): HttpUrl {
        val names = url.queryParameterNames.filter { it.lowercase() in TOKEN_QUERY_KEYS }
        if (names.isEmpty()) return url
        return url.newBuilder().apply { names.forEach { removeAllQueryParameters(it) } }.build()
    }
}
