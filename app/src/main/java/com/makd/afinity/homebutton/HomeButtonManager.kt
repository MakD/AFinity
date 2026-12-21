package com.makd.afinity.homebutton

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Immutable
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@Immutable
data class HomeButtonState(
    val isAllowed: Boolean = false,
    val isKept: Boolean = false,
    val trialEndsAt: Long? = null,
    val stoppedItself: Boolean = false,
    val replacement: HomeReplacement = HomeReplacement(),
) {
    val isOn: Boolean
        get() = isKept || trialEndsAt != null

    val isRedirecting: Boolean
        get() = isAllowed && isOn && !replacement.isRealHome

    val opensAfinity: Boolean
        get() = isRedirecting || replacement.isRealHome

    val isHomeScreen: Boolean
        get() = isOn || replacement.isRealHome
}

@Singleton
class HomeButtonManager
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val store: HomeButtonStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val processId = UUID.randomUUID().toString()
    private var trialJob: Job? = null
    private var openedJob: Job? = null

    private val _state =
        MutableStateFlow(
            HomeButtonState(isKept = store.isKept, stoppedItself = store.stoppedItself),
        )
    val state: StateFlow<HomeButtonState> = _state.asStateFlow()

    internal val windows = HomeButtonWindows()

    var isAfinityInFront = false
        private set

    fun prepareOnTv() {
        checkHomeScreen()
        listOf(HomeButtonService::class.java, HomeButtonCheckActivity::class.java).forEach {
            val component = ComponentName(context, it)
            val packageManager = context.packageManager
            val enabled = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            if (packageManager.getComponentEnabledSetting(component) != enabled) {
                packageManager.setComponentEnabledSetting(
                    component,
                    enabled,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        showInTvSettings()
    }

    fun showInTvSettings() {
        if (isShownInTvSettings()) return
        val packageManager = context.packageManager
        val enabled = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val current = packageManager.getApplicationEnabledSetting(context.packageName)
        packageManager.setApplicationEnabledSetting(
            context.packageName,
            if (current == enabled) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else enabled,
            PackageManager.DONT_KILL_APP,
        )
    }

    private fun isShownInTvSettings(): Boolean {
        val service = ComponentName(context, HomeButtonService::class.java)
        return context
            .getSystemService(AccessibilityManager::class.java)
            .installedAccessibilityServiceList
            .any { ComponentName.unflattenFromString(it.id) == service }
    }

    internal fun onServiceConnected() = _state.update { it.copy(isAllowed = true) }

    internal fun onServiceDisconnected() {
        endTrial()
        _state.update { it.copy(isAllowed = false) }
    }

    fun tryOut() {
        if (!state.value.isAllowed) return
        store.stoppedItself = false
        store.unfinishedStart = HomeButtonStart()
        trialJob?.cancel()
        _state.update {
            it.copy(
                trialEndsAt = SystemClock.elapsedRealtime() + TRIAL_TIME.inWholeMilliseconds,
                stoppedItself = false,
            )
        }
        trialJob = scope.launch {
            delay(TRIAL_TIME)
            endTrial()
        }
    }

    fun keep() {
        trialJob?.cancel()
        store.isKept = true
        _state.update { it.copy(isKept = true, trialEndsAt = null) }
    }

    fun turnOff() {
        store.isKept = false
        endTrial()
        _state.update { it.copy(isKept = false) }
    }

    private fun endTrial() {
        trialJob?.cancel()
        _state.update { it.copy(trialEndsAt = null) }
    }

    fun onStopNoticeSeen() {
        store.stoppedItself = false
        _state.update { it.copy(stoppedItself = false) }
    }

    internal fun mayStart(): Boolean {
        val previous = store.unfinishedStart
        val start = previous.next(processId, SystemClock.elapsedRealtime())
        if (start.hasFailedTooOften) {
            Timber.w("AFinity didn't open twice in a row, leaving the TV's home alone")
            store.unfinishedStart = HomeButtonStart()
            store.stoppedItself = true
            turnOff()
            _state.update { it.copy(stoppedItself = true) }
            return false
        }
        if (start != previous) store.unfinishedStart = start
        return true
    }

    fun checkHomeScreen() {
        scope.launch {
            val replacement = withContext(Dispatchers.Default) { findHomeReplacement(context) }
            _state.update { it.copy(replacement = replacement) }
        }
    }

    fun prepareReplacement() = setReplacement(PackageManager.COMPONENT_ENABLED_STATE_ENABLED)

    fun endReplacement(): Boolean {
        if (!findHomeReplacement(context).hasOtherHome) {
            checkHomeScreen()
            return false
        }
        setReplacement(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        return true
    }

    private fun setReplacement(enabledState: Int) {
        context.packageManager.setComponentEnabledSetting(
            homeScreenComponent(context),
            enabledState,
            PackageManager.DONT_KILL_APP,
        )
        checkHomeScreen()
    }

    fun setHomeCommand(): String =
        "adb shell cmd package set-home-activity --user 0 " +
            homeScreenComponent(context).flattenToString()

    fun onAfinityOpened() {
        isAfinityInFront = true
        checkHomeScreen()
        openedJob?.cancel()
        openedJob = scope.launch {
            delay(STABLE_TIME)
            confirmStart()
        }
    }

    fun onAfinityLeft() {
        isAfinityInFront = false
        openedJob?.cancel()
        confirmStart()
    }

    private fun confirmStart() {
        if (store.unfinishedStart != HomeButtonStart()) store.unfinishedStart = HomeButtonStart()
    }

    fun openTvHome(): Boolean {
        val home = findTvHomeApp(context) ?: return false
        windows.stayOnTvHome()
        return context.tryToStart(home.launchIntent())
    }

    fun isTurnedOnInTvSettings(): Boolean {
        val service = ComponentName(context, HomeButtonService::class.java)
        return servicesInTvSettings().any { ComponentName.unflattenFromString(it) == service }
    }

    fun allowCommands(): List<String> =
        listOf(
            "adb shell appops set ${context.packageName} ACCESS_RESTRICTED_SETTINGS allow",
        )

    fun autoStartCommands(): List<String> {
        val isTcl = listOf(Build.MANUFACTURER, Build.BRAND).any { it.contains(TCL, true) }
        if (!isTcl) return emptyList()
        return listOf("APP_AUTO_START", "AUTO_START").map {
            "adb shell appops set ${context.packageName} $it allow"
        }
    }

    private fun servicesInTvSettings(): List<String> =
        Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
            .orEmpty()
            .split(':')
            .filter { it.isNotBlank() }

    companion object {
        const val EXTRA_HOME_PRESSED = "home_pressed"
        private const val TCL = "TCL"
        private val TRIAL_TIME = 60.seconds
        private val STABLE_TIME = 5.seconds
    }
}
