package com.makd.afinity.homebutton

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.session.MediaSession
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.makd.afinity.BuildConfig
import com.makd.afinity.homebutton.shared.HelperState
import com.makd.afinity.homebutton.shared.HomeButtonProtocol
import com.makd.afinity.homebutton.shared.findTvHomeApp
import com.makd.afinity.homebutton.shared.getPackageInfoCompat
import com.makd.afinity.homebutton.shared.helperService
import com.makd.afinity.homebutton.shared.helperUri
import com.makd.afinity.homebutton.shared.musicService
import com.makd.afinity.homebutton.shared.musicSessionsUri
import com.makd.afinity.homebutton.shared.toHelperState
import com.makd.afinity.homebutton.shared.toMusicSessions
import com.makd.afinity.util.tryToStart
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

enum class HomeButtonHelper {
    NOT_INSTALLED,
    OTHER_SIGNATURE,
    READY,
}

@Immutable
data class HomeButtonState(
    val helper: HomeButtonHelper = HomeButtonHelper.NOT_INSTALLED,
    val isAllowed: Boolean = false,
    val isKept: Boolean = false,
    val trialEndsAt: Long? = null,
    val stoppedItself: Boolean = false,
    val replacement: HomeReplacement = HomeReplacement(),
    val isMusicOn: Boolean? = null,
    val isMusicAllowed: Boolean = false,
) {
    val isInstalled: Boolean
        get() = helper != HomeButtonHelper.NOT_INSTALLED

    val isOn: Boolean
        get() = isKept || trialEndsAt != null

    val isRedirecting: Boolean
        get() = isAllowed && isOn && !replacement.isRealHome

    val opensAfinity: Boolean
        get() = isRedirecting || replacement.isRealHome

    val isHomeScreen: Boolean
        get() = isOn || replacement.isRealHome

    val knowsMusic: Boolean
        get() = isMusicOn != null

    val hearsMusic: Boolean
        get() = isHomeScreen && isMusicOn == true && isMusicAllowed
}

@Singleton
class HomeButtonManager
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val isWatching = AtomicBoolean(false)

    private val _state = MutableStateFlow(HomeButtonState())
    val state: StateFlow<HomeButtonState> = _state.asStateFlow()

    private val _pressesInAfinity = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val pressesInAfinity: SharedFlow<Unit> = _pressesInAfinity.asSharedFlow()

    private val helperChanges =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = refresh()
        }

    fun prepareOnTv() {
        checkHomeScreen()
        refresh()
    }

    fun onPressedInAfinity() {
        _pressesInAfinity.tryEmit(Unit)
    }

    fun refresh() = send(HomeButtonProtocol.METHOD_STATE)

    fun tryOut() {
        if (state.value.isAllowed) send(HomeButtonProtocol.METHOD_TRY_OUT)
    }

    fun keep() = send(HomeButtonProtocol.METHOD_KEEP)

    fun turnOff() = send(HomeButtonProtocol.METHOD_TURN_OFF)

    fun onStopNoticeSeen() = send(HomeButtonProtocol.METHOD_STOP_NOTICE_SEEN)

    fun useMusic(isOn: Boolean) = send(HomeButtonProtocol.METHOD_USE_MUSIC, isOn.toString())

    val musicSessions: Flow<List<MediaSession.Token>> = callbackFlow {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
        try {
            context.contentResolver.registerContentObserver(
                musicSessionsUri,
                false,
                observer,
            )
        } catch (e: SecurityException) {
            Timber.w(e, "Can't watch AFinity Home Button for music")
        }
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }
        .conflate()
        .map { readMusicSessions() }
        .flowOn(Dispatchers.IO)

    private fun readMusicSessions(): List<MediaSession.Token> =
        try {
            context.contentResolver
                .call(
                    HomeButtonProtocol.AUTHORITY,
                    HomeButtonProtocol.METHOD_MUSIC_SESSIONS,
                    null,
                    null,
                )
                ?.toMusicSessions()
                .orEmpty()
        } catch (e: SecurityException) {
            Timber.w(e, "AFinity Home Button is signed with another key")
            emptyList()
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "AFinity Home Button didn't answer about music")
            emptyList()
        }

    private fun send(method: String, value: String? = null) {
        scope.launch {
            val answer = withContext(Dispatchers.IO) { callHelper(method, value) }
            _state.update { answer.applyTo(it) }
        }
    }

    private fun callHelper(method: String, value: String? = null): HelperAnswer {
        if (!isHelperInstalled()) return HelperAnswer.NotInstalled
        watchHelper()
        return try {
            context.contentResolver
                .call(HomeButtonProtocol.AUTHORITY, method, value, null)
                ?.toHelperState()
                ?.let(HelperAnswer::Ready) ?: HelperAnswer.Unreachable
        } catch (e: SecurityException) {
            Timber.w(e, "AFinity Home Button is signed with another key")
            HelperAnswer.OtherSignature
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "AFinity Home Button didn't answer $method")
            HelperAnswer.Unreachable
        }
    }

    private fun watchHelper() {
        if (!isWatching.compareAndSet(false, true)) return
        try {
            context.contentResolver.registerContentObserver(helperUri, false, helperChanges)
        } catch (e: SecurityException) {
            isWatching.set(false)
            Timber.w(e, "Can't watch AFinity Home Button yet")
        }
    }

    private fun isHelperInstalled(): Boolean =
        try {
            context.packageManager.getPackageInfoCompat(HomeButtonProtocol.HELPER_PACKAGE)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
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
        refresh()
    }

    fun setHomeCommand(): String =
        "adb shell cmd package set-home-activity --user 0 " +
            homeScreenComponent(context).flattenToString()

    fun onAfinityOpened() {
        checkHomeScreen()
        refresh()
    }

    fun openTvHome(): Boolean {
        val home = findTvHomeApp(context) ?: return false
        if (state.value.isRedirecting) callHelper(HomeButtonProtocol.METHOD_STAY_ON_TV_HOME)
        return context.tryToStart(home.launchIntent())
    }

    fun startScreensaver(): Boolean =
        context.tryToStart(Intent(SCREENSAVER_ACTION)) ||
            context.tryToStart(
                Intent(Intent.ACTION_MAIN).setClassName(SYSTEM_UI_PACKAGE, SYSTEM_UI_SCREENSAVER),
            )

    fun isTurnedOnInTvSettings(): Boolean =
        servicesInTvSettings().any {
            ComponentName.unflattenFromString(it) == helperService
        }

    fun helperFileName(): String =
        "afinity-home-button-v${BuildConfig.HOME_BUTTON_VERSION}-release.apk"

    fun installCommand(): String = "adb install --user 0 ${helperFileName()}"

    fun allowMusicCommand(): String =
        "adb shell cmd notification allow_listener ${musicService.flattenToString()}"

    fun allowCommands(): List<String> =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            emptyList()
        } else {
            listOf(
                "adb shell appops set ${HomeButtonProtocol.HELPER_PACKAGE} " +
                    "ACCESS_RESTRICTED_SETTINGS allow",
            )
        }

    fun autoStartCommands(): List<String> {
        val isTcl = listOf(Build.MANUFACTURER, Build.BRAND).any { it.contains(TCL, true) }
        if (!isTcl) return emptyList()
        return listOf("APP_AUTO_START", "AUTO_START").map {
            "adb shell appops set ${HomeButtonProtocol.HELPER_PACKAGE} $it allow"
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

    private sealed interface HelperAnswer {
        fun applyTo(state: HomeButtonState): HomeButtonState

        data object NotInstalled : HelperAnswer {
            override fun applyTo(state: HomeButtonState) =
                state.copy(
                    helper = HomeButtonHelper.NOT_INSTALLED,
                    isAllowed = false,
                    isKept = false,
                    trialEndsAt = null,
                    stoppedItself = false,
                    isMusicOn = null,
                    isMusicAllowed = false,
                )
        }

        data object OtherSignature : HelperAnswer {
            override fun applyTo(state: HomeButtonState) =
                NotInstalled.applyTo(state).copy(helper = HomeButtonHelper.OTHER_SIGNATURE)
        }

        data object Unreachable : HelperAnswer {
            override fun applyTo(state: HomeButtonState) =
                state.copy(helper = HomeButtonHelper.READY)
        }

        data class Ready(val helper: HelperState) : HelperAnswer {
            override fun applyTo(state: HomeButtonState) =
                state.copy(
                    helper = HomeButtonHelper.READY,
                    isAllowed = helper.isAllowed,
                    isKept = helper.isKept,
                    trialEndsAt = helper.trialEndsAt,
                    stoppedItself = helper.stoppedItself,
                    isMusicOn = helper.isMusicOn,
                    isMusicAllowed = helper.isMusicAllowed,
                )
        }
    }

    companion object {
        const val EXTRA_HOME_PRESSED = HomeButtonProtocol.EXTRA_HOME_PRESSED
        private const val TCL = "TCL"
        private const val SCREENSAVER_ACTION = "com.google.android.pano.action.SLEEP"
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val SYSTEM_UI_SCREENSAVER = "com.android.systemui.Somnambulator"
    }
}
