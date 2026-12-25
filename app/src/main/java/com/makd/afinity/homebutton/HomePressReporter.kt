package com.makd.afinity.homebutton

import android.content.BroadcastReceiver
import android.content.ContentProviderClient
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.RemoteException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.makd.afinity.homebutton.shared.HomeButtonProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

@Singleton
class HomePressReporter
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val homeButtonManager: HomeButtonManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val isStarted = AtomicBoolean(false)
    private val background = MutableStateFlow<Int?>(null)

    fun onBackgroundChanged(color: Int) {
        background.value = color
    }

    fun onHomeScreenOpened() {
        val process = ProcessLifecycleOwner.get().lifecycle
        if (process.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            homeButtonManager.onPressedInAfinity()
        }
    }

    fun start() {
        if (!isStarted.compareAndSet(false, true)) return
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                homeButtonManager.state
                    .map { it.isRedirecting }
                    .distinctUntilChanged()
                    .collectLatest { isRedirecting -> if (isRedirecting) reportHomePresses() }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun reportHomePresses() {
        val thread = HandlerThread("HomePress", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
        val handler = Handler(thread.looper)
        val presses = HomePresses()
        handler.post { presses.connect() }
        context.registerReceiver(
            presses,
            IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
            null,
            handler,
            Context.RECEIVER_NOT_EXPORTED,
        )
        try {
            background.filterNotNull().collect { color ->
                handler.post { presses.reportBackground(color) }
            }
        } finally {
            context.unregisterReceiver(presses)
            handler.post { presses.disconnect() }
            thread.quitSafely()
        }
    }

    private inner class HomePresses : BroadcastReceiver() {
        private var helper: ContentProviderClient? = null

        fun connect() {
            helper = openHelper()
        }

        fun disconnect() {
            helper?.close()
            helper = null
        }

        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getStringExtra(EXTRA_REASON) != REASON_HOME_KEY) return
            homeButtonManager.onPressedInAfinity()
            report(HomeButtonProtocol.METHOD_HOME_PRESSED)
        }

        fun reportBackground(color: Int) =
            report(HomeButtonProtocol.METHOD_COVER_COLOR, color.toString())

        private fun report(method: String, value: String? = null) {
            if (helper?.send(method, value) == true) return
            disconnect()
            connect()
            helper?.send(method, value)
        }
    }

    private fun openHelper(): ContentProviderClient? =
        try {
            context.contentResolver.acquireUnstableContentProviderClient(
                HomeButtonProtocol.AUTHORITY,
            )
        } catch (e: SecurityException) {
            Timber.w(e, "Not allowed to reach AFinity Home Button")
            null
        }

    private fun ContentProviderClient.send(method: String, value: String?): Boolean =
        try {
            call(method, value, null)
            true
        } catch (e: RemoteException) {
            Timber.w(e, "AFinity Home Button went away")
            false
        } catch (e: SecurityException) {
            Timber.w(e, "AFinity Home Button is signed with another key")
            true
        }

    private companion object {
        const val EXTRA_REASON = "reason"
        const val REASON_HOME_KEY = "homekey"
    }
}
