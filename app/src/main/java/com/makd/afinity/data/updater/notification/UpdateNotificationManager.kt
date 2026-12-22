package com.makd.afinity.data.updater.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.makd.afinity.MainActivity
import com.makd.afinity.R
import com.makd.afinity.data.updater.models.GitHubRelease
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateNotificationManager
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        private const val CHANNEL_ID = "app_updates"
        private const val NOTIFICATION_ID = 1001
        private const val INSTALLED_TIMEOUT_MS = 10 * 60 * 1000L
        const val EXTRA_AUTO_DOWNLOAD_UPDATE = "auto_download_update"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel =
            NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_updates),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
                .apply {
                    description = context.getString(R.string.notif_channel_updates_desc)
                    enableLights(true)
                    enableVibration(true)
                }
        notificationManager.createNotificationChannel(channel)
    }

    fun showUpdateAvailableNotification(release: GitHubRelease) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_AUTO_DOWNLOAD_UPDATE, true)
            }

        val pendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_system_update)
                .setContentTitle(context.getString(R.string.notif_update_available_title))
                .setContentText(
                    context.getString(R.string.notif_update_available_fmt, release.tagName),
                )
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(
                            context.getString(
                                R.string.notif_update_tap_to_download_fmt,
                                release.tagName,
                            ),
                        ),
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun showUpdateInstalledNotification() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val pendingIntent =
            PendingIntent.getActivity(
                context,
                1,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_system_update)
                .setContentTitle(context.getString(R.string.notif_update_installed_title))
                .setContentText(context.getString(R.string.notif_update_installed_text))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setTimeoutAfter(INSTALLED_TIMEOUT_MS)
                .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun cancelUpdateNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
