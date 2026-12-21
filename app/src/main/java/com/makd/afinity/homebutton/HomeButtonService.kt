package com.makd.afinity.homebutton

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.makd.afinity.MainActivity
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class HomeButtonService : AccessibilityService() {

    @Inject lateinit var manager: HomeButtonManager

    @Inject lateinit var store: HomeButtonStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingJob: Job? = null
    private var openJob: Job? = null
    private var tvHome: TvHomeApp? = null
    private var somethingElseOpened = false
    private var isListening = false

    private val homePresses =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getStringExtra(EXTRA_REASON) == REASON_HOME_KEY) onHomePressed()
            }
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        manager.onServiceConnected()
        settingJob?.cancel()
        settingJob = scope.launch {
            manager.state
                .map { it.isRedirecting }
                .distinctUntilChanged()
                .collect { isRedirecting -> setRedirecting(isRedirecting) }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        settingJob?.cancel()
        openJob?.cancel()
        listenForHomePresses(false)
        manager.onServiceDisconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    private fun setRedirecting(isRedirecting: Boolean) {
        openJob?.cancel()
        tvHome = if (isRedirecting) findTvHomeApp(this) else null
        if (isRedirecting && tvHome == null) Timber.w("No home app found on this TV")
        serviceInfo = serviceInfo?.apply {
            eventTypes =
                if (isRedirecting) AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED else NO_EVENTS
        }
        listenForHomePresses(tvHome != null)
        if (tvHome != null) checkScreenAfterBoot()
    }

    @Suppress("DEPRECATION")
    private fun listenForHomePresses(listen: Boolean) {
        if (listen == isListening) return
        isListening = listen
        if (listen) {
            ContextCompat.registerReceiver(
                this,
                homePresses,
                IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } else {
            unregisterReceiver(homePresses)
        }
    }

    private fun checkScreenAfterBoot() {
        val boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
        if (boot == store.lastCheckedBoot) return
        store.lastCheckedBoot = boot
        if (SystemClock.elapsedRealtime() > BootTime.inWholeMilliseconds) return
        tryToStart(
            Intent(this, HomeButtonCheckActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val home = tvHome ?: return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: return
        val window = frontWindow(home, packageName, className)
        if (window == FrontWindow.PANEL && !home.isFrom(packageName)) {
            somethingElseOpened = true
        }
        when (manager.windows.onWindow(window, SystemClock.elapsedRealtime())) {
            WindowReaction.OPEN_AFINITY -> openAfinitySoon()
            WindowReaction.LEAVE_IT -> {
                somethingElseOpened = true
                openJob?.cancel()
            }
            WindowReaction.NOTHING -> Unit
        }
    }

    private fun frontWindow(
        home: TvHomeApp,
        windowPackage: String,
        className: String,
    ): FrontWindow =
        when {
            windowPackage == packageName -> FrontWindow.AFINITY
            home.isHomeScreen(windowPackage, className) -> FrontWindow.TV_HOME
            windowPackage == VOICE_SEARCH_PACKAGE -> FrontWindow.VOICE_SEARCH
            !isActivity(windowPackage, className) -> FrontWindow.PANEL
            home.isFrom(windowPackage) -> FrontWindow.TV_HOME_PAGE
            else -> FrontWindow.OTHER_APP
        }

    private fun isActivity(packageName: String, className: String): Boolean =
        try {
            packageManager.getActivityInfo(
                ComponentName(packageName, className),
                PackageManager.ComponentInfoFlags.of(0L),
            )
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun onHomePressed() {
        openJob?.cancel()
        if (!manager.windows.mayOpenOnPress(SystemClock.elapsedRealtime())) return
        openJob = scope.launch {
            delay(TvHomeStartWait)
            openAfinityAndCheck()
        }
    }

    private fun openAfinitySoon() {
        openJob?.cancel()
        openJob = scope.launch {
            delay(OtherAppWait)
            if (manager.isAfinityInFront) return@launch
            if (!manager.windows.mayOpen(SystemClock.elapsedRealtime())) return@launch
            openAfinityAndCheck()
        }
    }

    private suspend fun openAfinityAndCheck() {
        somethingElseOpened = false
        openAfinity()
        repeat(SECOND_LOOKS) {
            delay(SecondLookWait)
            if (manager.isAfinityInFront || somethingElseOpened) return
            openAfinity()
        }
    }

    private fun openAfinity() {
        if (!manager.mayStart()) return
        tryToStart(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setComponent(ComponentName(this, MainActivity::class.java))
                .putExtra(HomeButtonManager.EXTRA_HOME_PRESSED, true)
                .addFlags(
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                ),
        )
    }

    private companion object {
        const val NO_EVENTS = 0
        const val SECOND_LOOKS = 2
        const val VOICE_SEARCH_PACKAGE = "com.google.android.katniss"
        const val EXTRA_REASON = "reason"
        const val REASON_HOME_KEY = "homekey"
        val TvHomeStartWait = 80.milliseconds
        val OtherAppWait = 150.milliseconds
        val SecondLookWait = 1_500.milliseconds
        val BootTime = 3.minutes
    }
}
