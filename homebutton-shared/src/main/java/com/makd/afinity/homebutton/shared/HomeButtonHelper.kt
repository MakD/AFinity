package com.makd.afinity.homebutton.shared

import android.content.ComponentName
import android.media.session.MediaSession
import android.net.Uri
import android.os.Build
import android.os.Bundle

val helperUri: Uri = Uri.Builder().scheme("content").authority(HomeButtonProtocol.AUTHORITY).build()

val musicSessionsUri: Uri = helperUri.buildUpon().appendPath("music").build()

val helperService: ComponentName =
    ComponentName(HomeButtonProtocol.HELPER_PACKAGE, HomeButtonProtocol.SERVICE_CLASS)

val musicService: ComponentName =
    ComponentName(HomeButtonProtocol.HELPER_PACKAGE, HomeButtonProtocol.MUSIC_SERVICE_CLASS)

fun HelperState.toBundle(): Bundle =
    Bundle().apply {
        toValues().forEach { (key, value) ->
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Long -> putLong(key, value)
            }
        }
    }

fun List<MediaSession.Token>.toMusicBundle(): Bundle =
    Bundle().apply {
        putParcelableArrayList(HomeButtonProtocol.KEY_MUSIC_SESSIONS, ArrayList(this@toMusicBundle))
    }

fun Bundle.toMusicSessions(): List<MediaSession.Token> {
    val tokens =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayList(
                HomeButtonProtocol.KEY_MUSIC_SESSIONS,
                MediaSession.Token::class.java,
            )
        } else {
            @Suppress("DEPRECATION")
            getParcelableArrayList<MediaSession.Token>(HomeButtonProtocol.KEY_MUSIC_SESSIONS)
        }
    return tokens.orEmpty()
}

@Suppress("DEPRECATION")
fun Bundle.toHelperState(): HelperState = HelperState.fromValues { key -> get(key) }
