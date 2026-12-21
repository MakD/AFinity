package com.makd.afinity.homebutton.shared

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle

val helperUri: Uri = Uri.Builder().scheme("content").authority(HomeButtonProtocol.AUTHORITY).build()

val helperService: ComponentName =
    ComponentName(HomeButtonProtocol.HELPER_PACKAGE, HomeButtonProtocol.SERVICE_CLASS)

fun HelperState.toBundle(): Bundle =
    Bundle().apply {
        toValues().forEach { (key, value) ->
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Long -> putLong(key, value)
            }
        }
    }

@Suppress("DEPRECATION")
fun Bundle.toHelperState(): HelperState = HelperState.fromValues { key -> get(key) }
