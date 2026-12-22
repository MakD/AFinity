package com.makd.afinity.data.updater

import com.makd.afinity.data.updater.models.GitHubAsset
import com.makd.afinity.data.updater.models.GitHubRelease
import com.makd.afinity.di.GitHubClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

@Singleton
class GitHubApiService
@Inject
constructor(@param:GitHubClient private val okHttpClient: OkHttpClient) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    companion object {
        private const val GITHUB_LATEST_URL =
            "https://api.github.com/repos/MakD/AFinity/releases/latest"
        private const val GITHUB_RELEASES_URL =
            "https://api.github.com/repos/MakD/AFinity/releases?per_page=10"
        private const val GITHUB_TAG_URL =
            "https://api.github.com/repos/MakD/AFinity/releases/tags/"
        private const val HTTP_NOT_FOUND = 404
        private const val PROFILE_TIMEOUT_SECONDS = 15L
        private const val USER_AGENT = "AFinity-Android-App"
    }

    suspend fun getLatestRelease(): Result<GitHubRelease> =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(GITHUB_LATEST_URL)
                        .addHeader("Accept", "application/vnd.github.v3+json")
                        .addHeader("User-Agent", USER_AGENT)
                        .build()

                val body =
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            Timber.e("GitHub API request failed: ${response.code}")
                            return@withContext Result.failure(
                                Exception("Failed to fetch release: HTTP ${response.code}"),
                            )
                        }
                        response.body.string()
                    }

                val release = json.decodeFromString<GitHubRelease>(body)

                Timber.d("Fetched latest stable release: ${release.tagName}")
                Result.success(release)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching latest release")
                Result.failure(e)
            }
        }

    suspend fun downloadProfile(asset: GitHubAsset): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(asset.downloadUrl)
                        .addHeader("User-Agent", USER_AGENT)
                        .build()
                val client =
                    okHttpClient
                        .newBuilder()
                        .callTimeout(PROFILE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                        .build()
                val bytes =
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) response.peekBody(asset.size + 1).bytes()
                        else null
                    }
                bytes?.takeIf { isAuthentic(it, asset) }
                    ?: null.also { Timber.w("Skipping speed profile ${asset.name}") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Speed profile not available: ${asset.name}")
                null
            }
        }

    suspend fun getLatestPrereleaseRelease(): Result<GitHubRelease> =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(GITHUB_RELEASES_URL)
                        .addHeader("Accept", "application/vnd.github.v3+json")
                        .addHeader("User-Agent", USER_AGENT)
                        .build()

                val body =
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            Timber.e("GitHub API request failed: ${response.code}")
                            return@withContext Result.failure(
                                Exception("Failed to fetch releases: HTTP ${response.code}"),
                            )
                        }
                        response.body.string()
                    }

                val releases = json.decodeFromString<List<GitHubRelease>>(body)
                val latest =
                    releases.firstOrNull { it.prerelease && !it.draft }
                        ?: return@withContext Result.failure(Exception("No nightly releases found"))

                Timber.d("Fetched latest nightly release: ${latest.tagName}")
                Result.success(latest)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching nightly releases")
                Result.failure(e)
            }
        }

    suspend fun getReleaseByTag(tag: String): Result<GitHubRelease?> =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request.Builder()
                        .url(GITHUB_TAG_URL + tag)
                        .addHeader("Accept", "application/vnd.github.v3+json")
                        .addHeader("User-Agent", USER_AGENT)
                        .build()

                val response =
                    try {
                        okHttpClient.newCall(request).execute()
                    } catch (e: IOException) {
                        Timber.d(e, "Release $tag not reachable, trying the HTTP cache")
                        okHttpClient
                            .newCall(
                                request.newBuilder().cacheControl(CacheControl.FORCE_CACHE).build(),
                            )
                            .execute()
                    }

                response.use {
                    when {
                        it.code == HTTP_NOT_FOUND -> Result.success(null)
                        !it.isSuccessful -> {
                            Timber.e("GitHub API request failed: ${it.code}")
                            Result.failure(
                                Exception("Failed to fetch release $tag: HTTP ${it.code}"),
                            )
                        }
                        else ->
                            Result.success(json.decodeFromString<GitHubRelease>(it.body.string()))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Error fetching release $tag")
                Result.failure(e)
            }
        }
}
