package com.makd.afinity.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import timber.log.Timber

fun Context.tryToStart(intent: Intent): Boolean =
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "Nothing on this device opens ${intent.action} ${intent.component}")
        false
    } catch (e: SecurityException) {
        Timber.w(e, "Not allowed to open ${intent.action} ${intent.component}")
        false
    }
