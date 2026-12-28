package com.makd.afinity.homebutton

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.makd.afinity.homebutton.shared.musicService
import com.makd.afinity.homebutton.shared.musicSessionsUri

class OtherAppSessions(private val context: Context) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private var isListening = false

    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        show(controllers.orEmpty())
    }

    var tokens: List<MediaSession.Token> = emptyList()
        private set

    val isOn: Boolean
        get() =
            context.packageManager.getComponentEnabledSetting(musicService) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    val isAllowed: Boolean
        get() = notificationManager?.isNotificationListenerAccessGranted(musicService) == true

    fun setOn(isOn: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            musicService,
            if (isOn) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        if (!isOn) stop()
    }

    fun start() {
        val manager = sessionManager ?: return
        if (isListening) return
        try {
            manager.addOnActiveSessionsChangedListener(
                listener,
                musicService,
                Handler(Looper.getMainLooper()),
            )
            isListening = true
            show(manager.getActiveSessions(musicService))
        } catch (e: SecurityException) {
            Log.w(TAG, "This TV doesn't let AFinity Home Button see what is playing", e)
        }
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        sessionManager?.removeOnActiveSessionsChangedListener(listener)
        show(emptyList())
    }

    private fun show(controllers: List<MediaController>) {
        tokens = controllers.map { it.sessionToken }
        context.contentResolver.notifyChange(musicSessionsUri, null)
    }
}
