package com.makd.afinity.ui.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.makd.afinity.R
import timber.log.Timber

object IntentUtils {

    fun openYouTubeUrl(context: Context, youtubeUrl: String?, onError: (Int) -> Unit) {
        if (youtubeUrl.isNullOrBlank()) {
            onError(R.string.error_no_trailer)
            Timber.w("Attempted to open null or blank YouTube URL")
            return
        }

        try {
            val videoId = extractYouTubeVideoId(youtubeUrl)

            if (videoId != null) {
                val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
                appIntent.setPackage("com.google.android.youtube")

                try {
                    context.startActivity(appIntent)
                    Timber.d("Opened YouTube video in app: $videoId")
                } catch (e: ActivityNotFoundException) {
                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl))
                    context.startActivity(webIntent)
                    Timber.d("Opened YouTube video in browser: $youtubeUrl")
                }
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl))
                context.startActivity(webIntent)
                Timber.d("Opened trailer URL in browser: $youtubeUrl")
            }
        } catch (e: Exception) {
            onError(R.string.error_unable_open_trailer)
            Timber.e(e, "Failed to open YouTube URL: $youtubeUrl")
        }
    }

    fun openCustomTab(context: Context, url: String): Boolean =
        try {
            CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url))
            true
        } catch (e: ActivityNotFoundException) {
            Timber.w(e, "No browser available to open a custom tab")
            false
        }

    fun openWebLink(context: Context, url: String) {
        val uri = Uri.parse(url.trim())
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            Timber.w("Ignored external link with unsupported scheme: $scheme")
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            Timber.w(e, "No activity to open external link")
        }
    }

    fun shareText(context: Context, text: String) {
        val send =
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null))
    }

    fun openMapLocation(context: Context, location: String?, onError: (Int) -> Unit) {
        if (location.isNullOrBlank()) return

        val encoded = Uri.encode(location)
        try {
            val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
            try {
                context.startActivity(mapsIntent)
                Timber.d("Opened location in maps app: $location")
            } catch (e: ActivityNotFoundException) {
                val webIntent =
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded"),
                    )
                context.startActivity(webIntent)
                Timber.d("Opened location in browser: $location")
            }
        } catch (e: Exception) {
            onError(R.string.error_unable_open_location)
            Timber.e(e, "Failed to open location: $location")
        }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val patterns =
            listOf(
                "(?:youtube\\.com/watch\\?v=|youtu\\.be/|youtube\\.com/embed/)([a-zA-Z0-9_-]{11})"
                    .toRegex(),
                "v=([a-zA-Z0-9_-]{11})".toRegex(),
            )

        for (pattern in patterns) {
            val matchResult = pattern.find(url)
            if (matchResult != null) {
                return matchResult.groupValues[1]
            }
        }

        return null
    }
}
