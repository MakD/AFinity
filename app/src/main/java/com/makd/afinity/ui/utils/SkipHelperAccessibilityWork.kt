package com.makd.afinity.ui.utils

import android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
import android.os.Build
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityManager.AccessibilityServicesStateChangeListener
import android.view.accessibility.AccessibilityManager.AccessibilityStateChangeListener
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeViewContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.findViewTreeComposeViewContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.makd.afinity.homebutton.shared.HomeButtonProtocol
import java.lang.reflect.Field
import timber.log.Timber

private const val SERVICES_FIELD = "_enabledServices"

private val servicesField: Field? by lazy {
    runCatching {
        ComposeViewContext::class.java.getDeclaredField(SERVICES_FIELD).apply {
            check(type == List::class.java)
            isAccessible = true
        }
    }
        .onFailure { Timber.w(it, "Compose no longer keeps its accessibility services here") }
        .getOrNull()
}

internal fun isOnlyOurHelper(serviceIds: List<String?>): Boolean =
    serviceIds.isNotEmpty() &&
        serviceIds.all { it?.substringBefore('/') == HomeButtonProtocol.HELPER_PACKAGE }

@Composable
internal fun SkipHelperAccessibilityWork() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val view = LocalView.current
    val work = remember(view) { HelperAccessibilityWork(view) }
    DisposableEffect(work) {
        work.start()
        onDispose { work.stop() }
    }
    LifecycleResumeEffect(work) {
        work.updateSoon()
        onPauseOrDispose {}
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class HelperAccessibilityWork(private val view: View) {
    private val manager = view.context.getSystemService(AccessibilityManager::class.java)
    private val onServices = AccessibilityServicesStateChangeListener { updateSoon() }
    private val onState = AccessibilityStateChangeListener { updateSoon() }
    private val update = Runnable { update() }
    private var isSkipping = false

    fun start() {
        manager.addAccessibilityServicesStateChangeListener(onServices)
        manager.addAccessibilityStateChangeListener(onState)
    }

    fun stop() {
        manager.removeAccessibilityServicesStateChangeListener(onServices)
        manager.removeAccessibilityStateChangeListener(onState)
        view.removeCallbacks(update)
    }

    fun updateSoon() {
        view.removeCallbacks(update)
        view.post(update)
    }

    private fun update() {
        val field = servicesField ?: return
        val services = manager.getEnabledAccessibilityServiceList(FEEDBACK_ALL_MASK).map { it.id }
        val skip = isOnlyOurHelper(services)
        if (!skip && !isSkipping) return
        val composeContext = view.findViewTreeComposeViewContext() ?: return
        runCatching { field.set(composeContext, if (skip) emptyList<Any>() else null) }
            .onSuccess { isSkipping = skip }
            .onFailure { Timber.w(it, "Failed to skip accessibility work for the helper") }
    }
}
