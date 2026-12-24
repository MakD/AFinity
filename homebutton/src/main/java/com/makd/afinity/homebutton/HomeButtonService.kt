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
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.makd.afinity.homebutton.shared.FrontWindow
import com.makd.afinity.homebutton.shared.HomeButtonProtocol
import com.makd.afinity.homebutton.shared.HomePressSignals
import com.makd.afinity.homebutton.shared.HomePressSource
import com.makd.afinity.homebutton.shared.TvHomeApp
import com.makd.afinity.homebutton.shared.WindowReaction
import com.makd.afinity.homebutton.shared.findTvHomeApp
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class HomeButtonService : AccessibilityService() {

    private val manager: HomeButtonManager
        get() = homeButtonApp.manager

    private val store: HomeButtonStore
        get() = homeButtonApp.store

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingJob: Job? = null
    private var openJob: Job? = null
    private var tvHome: TvHomeApp? = null
    private var somethingElseOpened = false
    private var isListening = false
    private var lastHomePress = 0L
    private val pressSignals = HomePressSignals()
    private val cover by lazy { HomeCover(this, scope) }

    private val homePresses =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getStringExtra(EXTRA_REASON) != REASON_HOME_KEY) return
                onHomePressed(HomePressSource.ANDROID)
            }
        }

    private val updates =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.data?.schemeSpecificPart == manager.afinityPackage) onAfinityUpdated()
            }
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        manager.onServiceConnected()
        settingJob?.cancel()
        settingJob = scope.launch {
            launch { manager.coverColor.collect { cover.setColor(it) } }
            combine(manager.state, manager.afinityIsHome) { state, afinityIsHome ->
                    state.isAllowed && state.isOn && !afinityIsHome
                }
                .distinctUntilChanged()
                .collect { isRedirecting -> setRedirecting(isRedirecting) }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        settingJob?.cancel()
        openJob?.cancel()
        listenToSystem(false)
        manager.onPressInAfinity = null
        cover.detach()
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
        tvHome = if (isRedirecting) findTvHomeApp(this, ignoredPackages) else null
        if (isRedirecting && tvHome == null) Log.w(TAG, "No home app found on this TV")
        serviceInfo = serviceInfo?.apply {
            eventTypes =
                if (isRedirecting) AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED else NO_EVENTS
        }
        listenToSystem(tvHome != null)
        manager.onPressInAfinity = { if (tvHome != null) onHomePressed(HomePressSource.AFINITY) }
        if (tvHome != null) cover.attach() else cover.detach()
        if (tvHome != null) checkScreenAfterBoot()
    }

    @Suppress("DEPRECATION")
    private fun listenToSystem(listen: Boolean) {
        if (listen == isListening) return
        isListening = listen
        if (listen) {
            registerReceiver(
                homePresses,
                IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                RECEIVER_NOT_EXPORTED,
            )
            registerReceiver(
                updates,
                IntentFilter(Intent.ACTION_PACKAGE_REPLACED).apply { addDataScheme("package") },
                RECEIVER_NOT_EXPORTED,
            )
        } else {
            unregisterReceiver(homePresses)
            unregisterReceiver(updates)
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
        val now = SystemClock.elapsedRealtime()
        if (window == FrontWindow.PANEL && !home.isFrom(packageName)) {
            somethingElseOpened = true
        }
        when {
            packageName in HomeButtonProtocol.AfinityPackages -> {
                manager.onAfinityOpened()
                cover.hideSoon()
            }
            window != FrontWindow.PANEL ->
                manager.onAfinityLeft(
                    mayHaveCrashed = manager.windows.isCrashOfAfinity(window, now, lastHomePress),
                )
        }
        when (manager.windows.onWindow(window, now)) {
            WindowReaction.OPEN_AFINITY -> {
                Log.i(TAG, "The TV's home is in front")
                val opensFromOtherApp = !pressSignals.wasPressedInAfinity(now)
                if (opensFromOtherApp && manager.windows.willOpen(now)) cover.show()
                openAfinitySoon()
            }
            WindowReaction.LEAVE_IT -> {
                somethingElseOpened = true
                openJob?.cancel()
                cover.hide("something else opened")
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
            windowPackage in ignoredPackages -> FrontWindow.AFINITY
            home.isHomeScreen(windowPackage, className) -> FrontWindow.TV_HOME
            windowPackage == VOICE_SEARCH_PACKAGE -> FrontWindow.VOICE_SEARCH
            !isActivity(windowPackage, className) -> FrontWindow.PANEL
            home.isFrom(windowPackage) -> FrontWindow.TV_HOME_PAGE
            else -> FrontWindow.OTHER_APP
        }

    private val ignoredPackages: Set<String>
        get() = HomeButtonProtocol.AfinityPackages + packageName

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

    private fun onHomePressed(source: HomePressSource) {
        lastHomePress = SystemClock.elapsedRealtime()
        manager.onHomePressed()
        val isNew =
            pressSignals.isNewPress(source, lastHomePress) &&
                !(source == HomePressSource.ANDROID &&
                    manager.windows.isAlreadyCounted(lastHomePress))
        Log.i(TAG, "Home press from $source, new: $isNew")
        if (!isNew) return
        openJob?.cancel()
        if (!manager.windows.mayOpenOnPress(lastHomePress)) {
            cover.hide("staying on the TV's home")
            return
        }
        openJob = scope.launch {
            delay(TvHomeStartWait)
            openAfinityAndCheck()
        }
    }

    private fun onAfinityUpdated() {
        manager.onAfinityUpdated()
        if (manager.windows.onAfinityUpdated() == WindowReaction.OPEN_AFINITY) openAfinitySoon()
    }

    private fun openAfinitySoon() {
        openJob?.cancel()
        openJob = scope.launch {
            delay(OtherAppWait)
            if (manager.isAfinityInFront) return@launch
            if (!manager.windows.mayOpen(SystemClock.elapsedRealtime())) {
                cover.hide("staying on the TV's home")
                return@launch
            }
            openAfinityAndCheck()
        }
    }

    private suspend fun openAfinityAndCheck() {
        somethingElseOpened = false
        openAfinity()
        repeat(SECOND_LOOKS) {
            delay(SecondLookWait)
            if (manager.isAfinityInFront) {
                manager.confirmStartSoon()
                return
            }
            if (somethingElseOpened) return
            openAfinity()
        }
    }

    private fun openAfinity() {
        if (!manager.mayStart()) return
        Log.i(TAG, "Opening AFinity")
        tryToStart(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setComponent(
                    ComponentName(
                        manager.afinityPackage,
                        HomeButtonProtocol.AFINITY_MAIN_ACTIVITY,
                    ),
                )
                .putExtra(HomeButtonProtocol.EXTRA_HOME_PRESSED, true)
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
