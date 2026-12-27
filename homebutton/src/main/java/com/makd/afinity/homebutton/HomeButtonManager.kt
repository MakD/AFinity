package com.makd.afinity.homebutton

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.makd.afinity.homebutton.shared.HelperState
import com.makd.afinity.homebutton.shared.HomeButtonControls
import com.makd.afinity.homebutton.shared.HomeButtonCrashes
import com.makd.afinity.homebutton.shared.HomeButtonProtocol
import com.makd.afinity.homebutton.shared.HomeButtonStart
import com.makd.afinity.homebutton.shared.HomeButtonWindows
import com.makd.afinity.homebutton.shared.currentHomePackage
import com.makd.afinity.homebutton.shared.helperUri
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeButtonManager(private val context: Context, private val store: HomeButtonStore) :
    HomeButtonControls {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val processId = UUID.randomUUID().toString()
    private var trialJob: Job? = null
    private var openedJob: Job? = null
    private var crashJob: Job? = null
    private var lastUpdateDone = 0L
    val otherAppSessions = OtherAppSessions(context)

    private val _state =
        MutableStateFlow(
            HelperState(
                isKept = store.isKept,
                stoppedItself = store.stoppedItself,
                isMusicOn = otherAppSessions.isOn,
                isMusicAllowed = otherAppSessions.isAllowed,
            ),
        )
    val state: StateFlow<HelperState> = _state.asStateFlow()

    private val _afinityIsHome = MutableStateFlow(false)
    val afinityIsHome: StateFlow<Boolean> = _afinityIsHome.asStateFlow()

    private val _coverColor = MutableStateFlow(store.coverColor)
    val coverColor: StateFlow<Int> = _coverColor.asStateFlow()

    val windows = HomeButtonWindows()
    var onPressInAfinity: (() -> Unit)? = null
    private val crashes = HomeButtonCrashes()

    val afinityPackage: String
        get() = store.afinityPackage

    var isAfinityInFront = false
        private set

    init {
        scope.launch {
            state.drop(1).collect { context.contentResolver.notifyChange(helperUri, null) }
        }
    }

    fun onServiceConnected() {
        checkHome()
        _state.update { it.copy(isAllowed = true) }
    }

    fun onServiceDisconnected() {
        crashJob?.cancel()
        endTrial()
        _state.update { it.copy(isAllowed = false) }
    }

    fun checkHome() {
        _afinityIsHome.value = currentHomePackage(context) in HomeButtonProtocol.AfinityPackages
    }

    override fun state(): HelperState {
        checkHome()
        checkMusic()
        return state.value
    }

    override fun useMusic(isOn: Boolean) {
        otherAppSessions.setOn(isOn)
        checkMusic()
    }

    fun onMusicAccessChanged(isConnected: Boolean) {
        if (isConnected) otherAppSessions.start() else otherAppSessions.stop()
        checkMusic()
    }

    private fun checkMusic() {
        _state.update {
            it.copy(
                isMusicOn = otherAppSessions.isOn,
                isMusicAllowed = otherAppSessions.isAllowed,
            )
        }
    }

    override fun tryOut(caller: String?) {
        rememberAfinity(caller)
        if (!state.value.isAllowed) return
        store.stoppedItself = false
        store.unfinishedStart = HomeButtonStart()
        crashes.forget()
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

    override fun keep(caller: String?) {
        rememberAfinity(caller)
        trialJob?.cancel()
        store.isKept = true
        _state.update { it.copy(isKept = true, trialEndsAt = null) }
    }

    override fun turnOff() {
        crashJob?.cancel()
        store.isKept = false
        endTrial()
        _state.update { it.copy(isKept = false) }
    }

    private fun endTrial() {
        trialJob?.cancel()
        _state.update { it.copy(trialEndsAt = null) }
    }

    override fun onStopNoticeSeen() {
        store.stoppedItself = false
        _state.update { it.copy(stoppedItself = false) }
    }

    override fun stayOnTvHome() {
        windows.stayOnTvHome()
        confirmStart()
    }

    override fun homePressedInAfinity() {
        onPressInAfinity?.invoke()
    }

    override fun useCoverColor(color: Int) {
        if (color == coverColor.value) return
        store.coverColor = color
        _coverColor.value = color
    }

    private fun rememberAfinity(caller: String?) {
        if (caller == null || caller !in HomeButtonProtocol.AfinityPackages) return
        if (caller != store.afinityPackage) store.afinityPackage = caller
    }

    fun mayStart(): Boolean {
        if (isAfinityUpdating()) return true
        val previous = store.unfinishedStart
        val start = previous.next(processId, SystemClock.elapsedRealtime())
        if (start.hasFailedTooOften) {
            stopItself()
            return false
        }
        if (start != previous) store.unfinishedStart = start
        return true
    }

    private fun stopItself() {
        Log.w(TAG, "AFinity didn't open or crashed twice, leaving the TV's home alone")
        store.unfinishedStart = HomeButtonStart()
        crashes.forget()
        store.stoppedItself = true
        turnOff()
        _state.update { it.copy(stoppedItself = true) }
    }

    fun onAfinityOpened() {
        if (isAfinityInFront) return
        isAfinityInFront = true
        Log.i(TAG, "AFinity is in front")
        confirmStartSoon()
    }

    fun confirmStartSoon() {
        openedJob?.cancel()
        openedJob = scope.launch {
            delay(STABLE_TIME)
            confirmStart()
        }
    }

    fun onAfinityLeft(mayHaveCrashed: Boolean) {
        if (!isAfinityInFront) return
        isAfinityInFront = false
        openedJob?.cancel()
        crashJob?.cancel()
        if (!mayHaveCrashed) {
            confirmStart()
            return
        }
        crashJob = scope.launch {
            delay(LATE_HOME_PRESS_TIME)
            onAfinityCrashed()
        }
    }

    fun onHomePressed() {
        if (crashJob?.isActive != true) return
        crashJob?.cancel()
        confirmStart()
    }

    private fun isAfinityUpdating(): Boolean {
        val oldestStart = System.currentTimeMillis() - UPDATE_TIME.inWholeMilliseconds
        return context.packageManager.packageInstaller.allSessions.any { session ->
            session.isCommitted &&
                session.appPackageName == afinityPackage &&
                session.createdMillis > maxOf(oldestStart, lastUpdateDone)
        }
    }

    private fun onAfinityCrashed() {
        if (isAfinityUpdating()) return
        val previous = store.unfinishedStart
        val start = previous.afterCrash()
        val isSecondInAMinute = crashes.isSecondInAMinute(SystemClock.elapsedRealtime())
        if (start.hasFailedTooOften || isSecondInAMinute) {
            stopItself()
        } else if (start != previous) {
            store.unfinishedStart = start
        }
    }

    fun onAfinityUpdated() {
        lastUpdateDone = System.currentTimeMillis()
        crashJob?.cancel()
        crashes.forget()
        confirmStart()
    }

    private fun confirmStart() {
        if (store.unfinishedStart != HomeButtonStart()) store.unfinishedStart = HomeButtonStart()
    }

    private companion object {
        val TRIAL_TIME = 60.seconds
        val STABLE_TIME = 5.seconds
        val LATE_HOME_PRESS_TIME = 1_500.milliseconds
        val UPDATE_TIME = 10.minutes
    }
}
