package com.makd.afinity.homebutton

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log

internal const val TAG = "HomeButton"

fun Context.tryToStart(intent: Intent): Boolean =
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Nothing on this device opens ${intent.action} ${intent.component}", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to open ${intent.action} ${intent.component}", e)
        false
    }
