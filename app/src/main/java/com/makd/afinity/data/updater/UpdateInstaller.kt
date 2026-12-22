package com.makd.afinity.data.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.IntentCompat
import com.makd.afinity.MainActivity
import com.makd.afinity.R
import com.makd.afinity.data.updater.models.GitHubAsset
import com.makd.afinity.data.updater.notification.UpdateNotificationManager
import com.makd.afinity.di.ApplicationScope
import com.makd.afinity.ui.utils.isTelevision
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@Singleton
class UpdateInstaller
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val gitHubApiService: GitHubApiService,
    private val notificationManager: UpdateNotificationManager,
    @ApplicationScope private val coroutineScope: CoroutineScope,
) {
    private companion object {
        const val APK_ENTRY = "base.apk"
        const val PROFILE_ENTRY = "base.dm"
        const val EXTRA_APK_PATH = "apk_path"
        const val EXTRA_HAS_PROFILE = "has_profile"
    }

    private val installer
        get() = context.packageManager.packageInstaller

    private var installJob: Job? = null

    @Volatile private var activeSessionId: Int? = null

    fun install(apk: File, profileAsset: GitHubAsset?) {
        if (installJob?.isActive == true) return
        toast(R.string.update_install_preparing)
        installJob =
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val profile = profileAsset?.let { gitHubApiService.downloadProfile(it) }
                    Timber.d("Installing ${apk.name}, speed profile: ${profile != null}")
                    commit(apk, profile)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to install update")
                    withContext(Dispatchers.Main) { toast(R.string.update_install_failed) }
                }
            }
    }

    fun onInstallStatus(intent: Intent) {
        val status =
            intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_SUCCESS) {
            onInstalled()
            return
        }

        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val active = activeSessionId
        if (active != null && active != sessionId) return

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            askUser(intent)
            return
        }

        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Timber.w("Update not installed, status $status: $message")
        activeSessionId = null
        val apk = intent.getStringExtra(EXTRA_APK_PATH)?.let(::File)
        val hadProfile = intent.getBooleanExtra(EXTRA_HAS_PROFILE, false)
        when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED -> toast(R.string.update_install_cancelled)
            PackageInstaller.STATUS_FAILURE_STORAGE -> toast(R.string.update_install_no_space)
            PackageInstaller.STATUS_FAILURE_INVALID ->
                if (hadProfile && apk?.exists() == true) install(apk, profileAsset = null)
                else toast(R.string.update_install_failed)
            else -> toast(R.string.update_install_failed)
        }
    }

    private fun askUser(intent: Intent) {
        val confirmation =
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        if (confirmation == null) {
            toast(R.string.update_install_failed)
            return
        }
        try {
            context.startActivity(confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to ask for the install")
            toast(R.string.update_install_failed)
        }
    }

    private fun onInstalled() {
        activeSessionId = null
        if (!context.isTelevision()) {
            notificationManager.showUpdateInstalledNotification()
            return
        }
        try {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Could not reopen after the update")
        }
    }

    private fun commit(apk: File, profile: ByteArray?) {
        activeSessionId = null
        abandonOldSessions()
        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setInstallReason(PackageManager.INSTALL_REASON_USER)
                setSize(apk.length() + (profile?.size ?: 0))
            }
        val sessionId = installer.createSession(params)
        activeSessionId = sessionId
        try {
            installer.openSession(sessionId).use { session ->
                session.write(APK_ENTRY, apk.length(), apk.inputStream())
                if (profile != null) {
                    session.write(PROFILE_ENTRY, profile.size.toLong(), profile.inputStream())
                }
                session.commit(statusSender(sessionId, apk, profile != null).intentSender)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            activeSessionId = null
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    private fun abandonOldSessions() {
        installer.mySessions.forEach { session ->
            runCatching { installer.abandonSession(session.sessionId) }
        }
    }

    private fun PackageInstaller.Session.write(name: String, size: Long, input: InputStream) {
        input.use { source ->
            openWrite(name, 0, size).use { target ->
                source.copyTo(target)
                fsync(target)
            }
        }
    }

    private fun statusSender(sessionId: Int, apk: File, hasProfile: Boolean): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            sessionId,
            Intent(context, UpdateInstallReceiver::class.java)
                .putExtra(EXTRA_APK_PATH, apk.path)
                .putExtra(EXTRA_HAS_PROFILE, hasProfile),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )

    private fun toast(@StringRes message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
