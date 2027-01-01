package com.makd.afinity.di

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.makd.afinity.BuildConfig
import com.makd.afinity.core.AppConstants
import com.makd.afinity.data.network.AudiobookshelfApiService
import com.makd.afinity.data.network.AudnexusApiService
import com.makd.afinity.data.network.JellyseerrApiService
import com.makd.afinity.data.network.LastFmApiService
import com.makd.afinity.data.network.ListenBrainzApiService
import com.makd.afinity.data.network.MdbListApiService
import com.makd.afinity.data.network.OmdbApiService
import com.makd.afinity.data.network.OpenMeteoApiService
import com.makd.afinity.data.network.SeerrCookieJar
import com.makd.afinity.data.network.SubtitleDbApiService
import com.makd.afinity.data.network.TmdbApiService
import com.makd.afinity.data.network.TvMazeApiService
import com.makd.afinity.data.network.WikidataApiService
import com.makd.afinity.data.network.resolveDynamicBaseUrl
import com.makd.afinity.data.network.rewriteWithRequestPathAndQuery
import com.makd.afinity.data.repository.SecurePreferencesRepository
import com.makd.afinity.util.NetworkConnectivityMonitor
import com.makd.afinity.util.redactSecrets
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import timber.log.Timber

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class DownloadClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ImageClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class GitHubClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class JellyseerrClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class AudiobookshelfRetrofit

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class TmdbClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class MdbListClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class OmdbClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class AudnexusClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ProberClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class WikidataClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class LastFmClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ListenBrainzClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class SubtitleDbClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class OpenMeteoClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class TvMazeClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val DEVICE_PREFS = "afinity_device"
    private const val KEY_DEVICE_ID = "device_id"

    @Provides
    @Singleton
    fun provideClientInfo(): ClientInfo =
        ClientInfo(name = AppConstants.APP_NAME, version = AppConstants.VERSION_NAME)

    @Provides
    @Singleton
    fun provideDeviceInfo(@ApplicationContext context: Context): DeviceInfo {
        val base = androidDevice(context)
        return base.copy(
            id = persistentDeviceId(context, base.id),
            name = "${base.name} (${BuildConfig.BUILD_TYPE})",
            languages = preferredLanguages(context),
        )
    }

    private fun persistentDeviceId(context: Context, hardwareId: String?): String {
        val prefs = context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        prefs
            .getString(KEY_DEVICE_ID, null)
            ?.takeIf { it.isNotBlank() }
            ?.let {
                return it
            }
        val seed =
            hardwareId?.takeIf { it.isNotBlank() && it != "null" }
                ?: UUID.randomUUID().toString().replace("-", "")
        val deviceId = "$seed-${BuildConfig.APPLICATION_ID}"
        prefs.edit { putString(KEY_DEVICE_ID, deviceId) }
        return deviceId
    }

    private fun preferredLanguages(context: Context): List<String> {
        val appLocales =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context
                    .getSystemService(LocaleManager::class.java)
                    ?.applicationLocales
                    ?.takeUnless { it.isEmpty }
            } else {
                null
            }
        val locales = appLocales ?: context.resources.configuration.locales
        return (0 until locales.size()).mapNotNull { index ->
            locales[index]?.toLanguageTag()?.takeUnless { it.isBlank() || it == "und" }
        }
    }

    @Provides
    @Singleton
    fun provideBaseOkHttpClient(
        @ApplicationContext context: Context,
        networkMonitor: NetworkConnectivityMonitor,
    ): OkHttpClient {
        val dispatcher =
            Dispatcher(
                    Executors.newCachedThreadPool { runnable ->
                        Thread(runnable, "Jellyfin-OkHttp").apply { isDaemon = false }
                    },
                )
                .apply {
                    maxRequests = 45
                    maxRequestsPerHost = 10
                }

        val connectionPool =
            ConnectionPool(
                maxIdleConnections = 16,
                keepAliveDuration = 2,
                timeUnit = TimeUnit.MINUTES,
            )

        networkMonitor.evictOnNetworkChange(connectionPool)

        val builder =
            OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(connectionPool)
                .cache(
                    Cache(
                        directory = File(context.cacheDir, "http_cache"),
                        maxSize = 50L * 1024L * 1024L,
                    ),
                )
                .dns { hostname ->
                    Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
                }
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(45, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)

        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor { message ->
                val sanitizedMessage = redactSecrets(message)
                Timber.tag("Jellyfin-HTTP").d(sanitizedMessage)
            }
                .apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                    redactHeader("Authorization")
                    redactHeader("Cookie")
                    redactHeader("X-MediaBrowser-Token")
                    redactHeader("x-refresh-token")
                }
            builder.addInterceptor(loggingInterceptor)
        }

        return builder.build()
    }

    private val imageUserAgent = "AFinity/${BuildConfig.VERSION_NAME} (Android; Coil)"

    private val imageAcceptHeader =
        "image/avif,image/webp,image/svg+xml,image/png,image/jpeg,image/*;q=0.8"

    private val apiUserAgent =
        "AFinity/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})"

    private val wikidataUserAgent =
        "AFinity/${BuildConfig.VERSION_NAME} (https://github.com/MakD/AFinity; award and franchise lookups, cached client-side)"

    private val subtitleDbUserAgent =
        "subtitledb-afinity/${BuildConfig.VERSION_NAME} (+https://github.com/MakD/AFinity)"

    private const val SUBTITLE_DB_MAX_RETRY_AFTER_SECONDS = 5L

    private val popularityUserAgent =
        "AFinity/${BuildConfig.VERSION_NAME} (https://github.com/MakD/AFinity; popular tracks, cached client-side)"

    private val openMeteoUserAgent =
        "AFinity/${BuildConfig.VERSION_NAME} (https://github.com/MakD/AFinity)"

    private val tvMazeUserAgent =
        "AFinity/${BuildConfig.VERSION_NAME} (https://github.com/MakD/AFinity)"

    @Provides
    @Singleton
    @ImageClient
    fun provideImageOkHttpClient(baseOkHttpClient: OkHttpClient): OkHttpClient {
        val dispatcher =
            Dispatcher().apply {
                maxRequests = 16
                maxRequestsPerHost = 4
            }
        return baseOkHttpClient
            .newBuilder()
            .dispatcher(dispatcher)
            .cache(null)
            .addInterceptor { chain ->
                val request = chain.request()
                val builder = request.newBuilder().header("User-Agent", imageUserAgent)
                if (request.header("Accept") == null) builder.header("Accept", imageAcceptHeader)
                chain.proceed(builder.build())
            }
            .build()
    }

    @Provides
    @Singleton
    @GitHubClient
    fun provideGitHubOkHttpClient(@ApplicationContext context: Context): OkHttpClient =
        OkHttpClient.Builder()
            .cache(
                Cache(
                    directory = File(context.cacheDir, "github_http_cache"),
                    maxSize = 1L * 1024L * 1024L,
                ),
            )
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    @DownloadClient
    fun provideDownloadOkHttpClient(
        @ApplicationContext context: Context,
        networkMonitor: NetworkConnectivityMonitor,
    ): OkHttpClient {
        val dispatcher =
            Dispatcher(
                    Executors.newCachedThreadPool { runnable ->
                        Thread(runnable, "Download-OkHttp").apply { isDaemon = false }
                    },
                )
                .apply {
                    maxRequests = 5
                    maxRequestsPerHost = 2
                }

        val connectionPool =
            ConnectionPool(
                maxIdleConnections = 5,
                keepAliveDuration = 5,
                timeUnit = TimeUnit.MINUTES,
            )

        networkMonitor.evictOnNetworkChange(connectionPool)

        val builder =
            OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(connectionPool)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.MINUTES)
                .writeTimeout(5, TimeUnit.MINUTES)
                .callTimeout(0, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)

        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor { message ->
                val sanitizedMessage = redactSecrets(message)

                if (
                    sanitizedMessage.contains("ERROR") ||
                        sanitizedMessage.contains("FAILED") ||
                        sanitizedMessage.contains("-->") ||
                        sanitizedMessage.contains("<--")
                ) {
                    Timber.tag("Download-HTTP").d(sanitizedMessage)
                }
            }
                .apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                    redactHeader("Authorization")
                    redactHeader("Cookie")
                    redactHeader("X-MediaBrowser-Token")
                }
            builder.addInterceptor(loggingInterceptor)
        }

        return builder.build()
    }

    @Provides
    @Singleton
    fun provideOkHttpFactory(baseOkHttpClient: OkHttpClient): OkHttpFactory {
        return OkHttpFactory(base = baseOkHttpClient)
    }

    val JELLYFIN_HTTP_OPTIONS =
        HttpClientOptions(
            connectTimeout = 6.seconds,
            requestTimeout = 45.seconds,
            socketTimeout = 30.seconds,
        )

    val BACKGROUND_HTTP_OPTIONS =
        HttpClientOptions(
            connectTimeout = 6.seconds,
            requestTimeout = 180.seconds,
            socketTimeout = 120.seconds,
        )

    val PROBE_HTTP_OPTIONS =
        HttpClientOptions(
            connectTimeout = 1500.milliseconds,
            requestTimeout = 3.seconds,
            socketTimeout = 3.seconds,
        )

    @Provides
    @Singleton
    fun provideJellyfin(
        @ApplicationContext context: Context,
        clientInfo: ClientInfo,
        deviceInfo: DeviceInfo,
        okHttpFactory: OkHttpFactory,
    ): Jellyfin {
        return createJellyfin {
            this.context = context
            this.clientInfo = clientInfo
            this.deviceInfo = deviceInfo
            this.apiClientFactory = okHttpFactory
            this.socketConnectionFactory = okHttpFactory
        }
    }

    @Provides
    @Singleton
    fun provideApiClient(jellyfin: Jellyfin): ApiClient {
        return jellyfin.createApi(httpClientOptions = JELLYFIN_HTTP_OPTIONS)
    }

    @Provides
    @Singleton
    @ProberClient
    fun provideProberOkHttpClient(baseOkHttpClient: OkHttpClient): OkHttpClient =
        baseOkHttpClient
            .newBuilder()
            .dispatcher(
                Dispatcher(
                        Executors.newCachedThreadPool { runnable ->
                            Thread(runnable, "Jellyfin-Prober").apply { isDaemon = false }
                        },
                    )
                    .apply {
                        maxRequests = 8
                        maxRequestsPerHost = 4
                    },
            )
            .build()

    @Provides
    @Singleton
    @ProberClient
    fun provideProberJellyfin(
        @ApplicationContext context: Context,
        clientInfo: ClientInfo,
        deviceInfo: DeviceInfo,
        @ProberClient proberOkHttpClient: OkHttpClient,
    ): Jellyfin {
        val proberFactory = OkHttpFactory(base = proberOkHttpClient)
        return createJellyfin {
            this.context = context
            this.clientInfo = clientInfo
            this.deviceInfo = deviceInfo
            this.apiClientFactory = proberFactory
            this.socketConnectionFactory = proberFactory
        }
    }

    private fun serviceDispatcher(threadName: String): Dispatcher =
        Dispatcher(
                Executors.newCachedThreadPool { runnable ->
                    Thread(runnable, threadName).apply { isDaemon = false }
                },
            )
            .apply {
                maxRequests = 20
                maxRequestsPerHost = 10
            }

    @Provides
    @Singleton
    @JellyseerrClient
    fun provideJellyseerrOkHttpClient(
        baseOkHttpClient: OkHttpClient,
        securePreferencesRepository: SecurePreferencesRepository,
        seerrCookieJar: SeerrCookieJar,
    ): OkHttpClient {
        val seerrDispatcher = serviceDispatcher("Seerr-OkHttp")
        val csrfSeedClient =
            baseOkHttpClient
                .newBuilder()
                .dispatcher(seerrDispatcher)
                .cookieJar(seerrCookieJar)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
        val csrfNotRequiredHosts = ConcurrentHashMap.newKeySet<String>()

        return baseOkHttpClient
            .newBuilder()
            .dispatcher(seerrDispatcher)
            .cookieJar(seerrCookieJar)
            .addInterceptor { chain ->
                val originalRequest = chain.request()

                val currentBaseUrl =
                    resolveDynamicBaseUrl(
                        securePreferencesRepository.getCachedJellyseerrServerUrl(),
                        "Jellyseerr server URL not configured. Please configure the server URL first.",
                    )

                val baseHttpUrl =
                    currentBaseUrl.toHttpUrlOrNull()
                        ?: throw IOException("Failed to parse Jellyseerr URL")

                val isLoginRequest =
                    originalRequest.url.encodedPath.let {
                        it.endsWith("/auth/local") || it.endsWith("/auth/jellyfin")
                    }

                if (isLoginRequest) {
                    seerrCookieJar.clear(baseHttpUrl.host)
                } else {
                    seerrCookieJar.preloadSessionCookie(
                        baseHttpUrl,
                        securePreferencesRepository.getCachedJellyseerrCookie(),
                    )
                }

                val newUrl = baseHttpUrl.rewriteWithRequestPathAndQuery(originalRequest)

                val isMutating = originalRequest.method in listOf("POST", "PUT", "DELETE", "PATCH")

                if (
                    isMutating &&
                        !seerrCookieJar.hasXsrfToken(baseHttpUrl.host) &&
                        baseHttpUrl.host !in csrfNotRequiredHosts
                ) {
                    val seedUrl =
                        baseHttpUrl.newBuilder().addPathSegments("api/v1/settings/public").build()
                    try {
                        csrfSeedClient
                            .newCall(Request.Builder().url(seedUrl).get().build())
                            .execute()
                            .close()
                        if (!seerrCookieJar.hasXsrfToken(baseHttpUrl.host)) {
                            csrfNotRequiredHosts.add(baseHttpUrl.host)
                        }
                    } catch (e: Exception) {
                        Timber.w(e, "Jellyseerr: CSRF seed failed for $currentBaseUrl")
                    }
                }

                val newRequest =
                    originalRequest
                        .newBuilder()
                        .url(newUrl)
                        .apply {
                            addHeader("Content-Type", "application/json")
                            header("User-Agent", apiUserAgent)
                            seerrCookieJar.getXsrfToken(baseHttpUrl.host)?.let {
                                addHeader("XSRF-TOKEN", it)
                            }
                        }
                        .build()

                val response = chain.proceed(newRequest)

                if (response.code == 403) {
                    seerrCookieJar.clear(baseHttpUrl.host)
                    if (isMutating) csrfNotRequiredHosts.remove(baseHttpUrl.host)
                }

                response
            }
            .build()
    }

    private val jellyseerrJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideJellyseerrRetrofit(@JellyseerrClient okHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val baseUrl = "http://placeholder.jellyseerr/"

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(jellyseerrJson.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideJellyseerrApiService(retrofit: Retrofit): JellyseerrApiService {
        return retrofit.create(JellyseerrApiService::class.java)
    }

    private val absTokenRefreshLock = Any()

    @Provides
    @Singleton
    @AudiobookshelfClient
    fun provideAudiobookshelfOkHttpClient(
        baseOkHttpClient: OkHttpClient,
        securePreferencesRepository: SecurePreferencesRepository,
    ): OkHttpClient {
        return baseOkHttpClient
            .newBuilder()
            .dispatcher(serviceDispatcher("Audiobookshelf-OkHttp"))
            .addInterceptor { chain ->
                val originalRequest = chain.request()

                val currentBaseUrl =
                    resolveDynamicBaseUrl(
                        securePreferencesRepository.getCachedAudiobookshelfServerUrl(),
                        "Audiobookshelf server URL not configured. Please configure the server URL first.",
                    )

                val newUrl =
                    currentBaseUrl
                        .toHttpUrlOrNull()
                        ?.rewriteWithRequestPathAndQuery(originalRequest)
                        ?: throw IOException("Failed to build Audiobookshelf URL")

                val token = securePreferencesRepository.getCachedAudiobookshelfToken()
                val newRequest =
                    originalRequest
                        .newBuilder()
                        .url(newUrl)
                        .apply {
                            token?.let { addHeader("Authorization", "Bearer $it") }
                            addHeader("Content-Type", "application/json")
                            addHeader("x-return-tokens", "true")
                            header("User-Agent", apiUserAgent)
                        }
                        .build()

                val response = chain.proceed(newRequest)

                if (newUrl.encodedPath.contains("/play")) {
                    Timber.d("ABS Play Response [${response.code}]")
                }

                if (response.code == 401 && !newUrl.encodedPath.contains("auth")) {
                    response.close()

                    synchronized(absTokenRefreshLock) {
                        val currentToken =
                            securePreferencesRepository.getCachedAudiobookshelfToken()
                        if (currentToken != null && currentToken != token) {
                            val retryRequest =
                                originalRequest
                                    .newBuilder()
                                    .url(newUrl)
                                    .header("Authorization", "Bearer $currentToken")
                                    .header("Content-Type", "application/json")
                                    .header("x-return-tokens", "true")
                                    .build()
                            return@addInterceptor chain.proceed(retryRequest)
                        }

                        val refreshToken =
                            securePreferencesRepository.getCachedAudiobookshelfRefreshToken()
                        if (refreshToken != null) {
                            val refreshResult =
                                attemptAbsTokenRefresh(
                                    currentBaseUrl,
                                    refreshToken,
                                    baseOkHttpClient,
                                )
                            if (refreshResult != null) {
                                securePreferencesRepository.updateCachedAudiobookshelfTokens(
                                    refreshResult.first,
                                    refreshResult.second,
                                )
                                val retryRequest =
                                    originalRequest
                                        .newBuilder()
                                        .url(newUrl)
                                        .header("Authorization", "Bearer ${refreshResult.first}")
                                        .header("Content-Type", "application/json")
                                        .header("x-return-tokens", "true")
                                        .build()
                                return@addInterceptor chain.proceed(retryRequest)
                            } else {
                                Timber.w("ABS token refresh failed, clearing cached tokens")
                                securePreferencesRepository.clearCachedAudiobookshelfTokens()
                            }
                        }
                    }
                    securePreferencesRepository.onAbsAuthInvalidated?.invoke()
                    return@addInterceptor Response.Builder()
                        .request(originalRequest)
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(401)
                        .message("Unauthorized - token refresh failed")
                        .body("".toResponseBody(null))
                        .build()
                }

                response
            }
            .build()
    }

    private fun attemptAbsTokenRefresh(
        baseUrl: String,
        refreshToken: String,
        baseClient: OkHttpClient,
    ): Pair<String, String?>? {
        return try {
            val refreshUrl = "${baseUrl}auth/refresh"
            val refreshClient =
                baseClient
                    .newBuilder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .build()

            val request =
                Request.Builder()
                    .url(refreshUrl)
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .addHeader("x-refresh-token", refreshToken)
                    .addHeader("Content-Type", "application/json")
                    .build()

            val response = refreshClient.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body.string()
                val json = Json { ignoreUnknownKeys = true }
                val jsonObj = json.parseToJsonElement(body).jsonObject
                val userObj = jsonObj["user"]?.jsonObject
                val newAccessToken =
                    userObj?.get("accessToken")?.jsonPrimitive?.content
                        ?: jsonObj["accessToken"]?.jsonPrimitive?.content
                val newRefreshToken =
                    userObj?.get("refreshToken")?.jsonPrimitive?.content
                        ?: jsonObj["refreshToken"]?.jsonPrimitive?.content
                if (newAccessToken != null) {
                    Timber.d("ABS token refresh successful")
                    Pair(newAccessToken, newRefreshToken)
                } else {
                    Timber.w("ABS token refresh response missing accessToken")
                    null
                }
            } else {
                Timber.w("ABS token refresh failed: ${response.code}")
                response.close()
                null
            }
        } catch (e: Exception) {
            Timber.w(e, "ABS token refresh error")
            null
        }
    }

    private val audiobookshelfJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    @AudiobookshelfRetrofit
    fun provideAudiobookshelfRetrofit(@AudiobookshelfClient okHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val baseUrl = "http://placeholder.audiobookshelf/"

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(audiobookshelfJson.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideAudiobookshelfApiService(
        @AudiobookshelfRetrofit retrofit: Retrofit,
    ): AudiobookshelfApiService {
        return retrofit.create(AudiobookshelfApiService::class.java)
    }

    @Provides
    @Singleton
    @AudiobookshelfTransfer
    fun provideAudiobookshelfTransferService(
        @AudiobookshelfRetrofit retrofit: Retrofit,
        @AudiobookshelfClient okHttpClient: OkHttpClient,
    ): AudiobookshelfApiService {
        val transferClient =
            okHttpClient
                .newBuilder()
                .cache(null)
                .readTimeout(10, TimeUnit.MINUTES)
                .writeTimeout(5, TimeUnit.MINUTES)
                .callTimeout(0, TimeUnit.SECONDS)
                .build()
        return retrofit
            .newBuilder()
            .client(transferClient)
            .build()
            .create(AudiobookshelfApiService::class.java)
    }

    @Provides
    @Singleton
    @TmdbClient
    fun provideTmdbRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val tmdbClient = baseOkHttpClient.newBuilder().connectTimeout(5, TimeUnit.SECONDS).build()

        return Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/")
            .client(tmdbClient)
            .addConverterFactory(jellyseerrJson.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideTmdbApiService(@TmdbClient retrofit: Retrofit): TmdbApiService {
        return retrofit.create(TmdbApiService::class.java)
    }

    @Provides
    @Singleton
    @MdbListClient
    fun provideMdbListRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()

        return Retrofit.Builder()
            .baseUrl("https://api.mdblist.com/")
            .client(baseOkHttpClient)
            .addConverterFactory(jellyseerrJson.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideMdbListApiService(@MdbListClient retrofit: Retrofit): MdbListApiService {
        return retrofit.create(MdbListApiService::class.java)
    }

    @Provides
    @Singleton
    @OmdbClient
    fun provideOmdbRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        return Retrofit.Builder()
            .baseUrl("https://www.omdbapi.com/")
            .client(baseOkHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideOmdbApiService(@OmdbClient retrofit: Retrofit): OmdbApiService {
        return retrofit.create(OmdbApiService::class.java)
    }

    @Provides
    @Singleton
    @AudnexusClient
    fun provideAudnexusRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
        return Retrofit.Builder()
            .baseUrl("https://api.audnex.us/")
            .client(
                baseOkHttpClient
                    .newBuilder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .callTimeout(15, TimeUnit.SECONDS)
                    .build(),
            )
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideAudnexusApiService(@AudnexusClient retrofit: Retrofit): AudnexusApiService {
        return retrofit.create(AudnexusApiService::class.java)
    }

    @Provides
    @Singleton
    @WikidataClient
    fun provideWikidataRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val wikidataClient =
            baseOkHttpClient
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(25, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", wikidataUserAgent)
                            .header("Accept", "application/sparql-results+json")
                            .build(),
                    )
                }
                .build()

        return Retrofit.Builder()
            .baseUrl("https://query.wikidata.org/")
            .client(wikidataClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideWikidataApiService(@WikidataClient retrofit: Retrofit): WikidataApiService {
        return retrofit.create(WikidataApiService::class.java)
    }

    @Provides
    @Singleton
    @SubtitleDbClient
    fun provideSubtitleDbRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }

        val subtitleDbClient =
            baseOkHttpClient
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request =
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", subtitleDbUserAgent)
                            .build()
                    val response = chain.proceed(request)
                    val retryAfter = response.header("Retry-After")?.trim()?.toLongOrNull()
                    if (
                        response.code == 503 &&
                            retryAfter != null &&
                            retryAfter in 0..SUBTITLE_DB_MAX_RETRY_AFTER_SECONDS
                    ) {
                        response.close()
                        Thread.sleep(retryAfter.seconds.inWholeMilliseconds)
                        chain.proceed(request)
                    } else {
                        response
                    }
                }
                .addNetworkInterceptor { chain ->
                    val host = chain.request().url.host
                    if (host !in SubtitleDbApiService.ALLOWED_HOSTS) {
                        throw IOException("Refused redirect to an unexpected subtitle host")
                    }
                    chain.proceed(chain.request())
                }
                .build()

        return Retrofit.Builder()
            .baseUrl(SubtitleDbApiService.BASE_URL)
            .client(subtitleDbClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideSubtitleDbApiService(@SubtitleDbClient retrofit: Retrofit): SubtitleDbApiService {
        return retrofit.create(SubtitleDbApiService::class.java)
    }

    @Provides
    @Singleton
    @LastFmClient
    fun provideLastFmRetrofit(baseOkHttpClient: OkHttpClient): Retrofit =
        popularityRetrofit(baseOkHttpClient, "https://ws.audioscrobbler.com/")

    @Provides
    @Singleton
    @ListenBrainzClient
    fun provideListenBrainzRetrofit(baseOkHttpClient: OkHttpClient): Retrofit =
        popularityRetrofit(baseOkHttpClient, "https://api.listenbrainz.org/")

    private fun popularityRetrofit(baseOkHttpClient: OkHttpClient, baseUrl: String): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val client =
            baseOkHttpClient
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", popularityUserAgent)
                            .build(),
                    )
                }
                .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideLastFmApiService(@LastFmClient retrofit: Retrofit): LastFmApiService {
        return retrofit.create(LastFmApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideListenBrainzApiService(
        @ListenBrainzClient retrofit: Retrofit,
    ): ListenBrainzApiService {
        return retrofit.create(ListenBrainzApiService::class.java)
    }

    @Provides
    @Singleton
    @OpenMeteoClient
    fun provideOpenMeteoRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json { ignoreUnknownKeys = true }

        val openMeteoClient =
            baseOkHttpClient
                .newBuilder()
                .apply { interceptors().removeAll { it is HttpLoggingInterceptor } }
                .cache(null)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", openMeteoUserAgent)
                            .build(),
                    )
                }
                .build()

        return Retrofit.Builder()
            .baseUrl(OpenMeteoApiService.BASE_URL)
            .client(openMeteoClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideOpenMeteoApiService(@OpenMeteoClient retrofit: Retrofit): OpenMeteoApiService {
        return retrofit.create(OpenMeteoApiService::class.java)
    }

    @Provides
    @Singleton
    @TvMazeClient
    fun provideTvMazeRetrofit(baseOkHttpClient: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        val tvMazeClient =
            baseOkHttpClient
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder().header("User-Agent", tvMazeUserAgent).build(),
                    )
                }
                .build()

        return Retrofit.Builder()
            .baseUrl(TvMazeApiService.BASE_URL)
            .client(tvMazeClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideTvMazeApiService(@TvMazeClient retrofit: Retrofit): TvMazeApiService {
        return retrofit.create(TvMazeApiService::class.java)
    }
}
