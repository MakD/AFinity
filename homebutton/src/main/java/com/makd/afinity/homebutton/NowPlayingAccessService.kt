package com.makd.afinity.homebutton

import android.service.notification.NotificationListenerService

class NowPlayingAccessService : NotificationListenerService() {
    override fun onListenerConnected() = homeButtonApp.manager.onMusicAccessChanged(true)

    override fun onListenerDisconnected() = homeButtonApp.manager.onMusicAccessChanged(false)

    override fun onDestroy() {
        homeButtonApp.manager.onMusicAccessChanged(false)
        super.onDestroy()
    }
}
