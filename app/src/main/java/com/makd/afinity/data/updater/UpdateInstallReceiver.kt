package com.makd.afinity.data.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class UpdateInstallReceiver : BroadcastReceiver() {
    @Inject lateinit var updateInstaller: UpdateInstaller

    override fun onReceive(context: Context, intent: Intent) {
        updateInstaller.onInstallStatus(intent)
    }
}
