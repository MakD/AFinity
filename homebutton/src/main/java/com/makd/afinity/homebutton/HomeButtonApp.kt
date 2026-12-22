package com.makd.afinity.homebutton

import android.app.Application
import android.content.Context

class HomeButtonApp : Application() {
    val store: HomeButtonStore by lazy { HomeButtonStore(this) }

    val manager: HomeButtonManager by lazy { HomeButtonManager(this, store) }
}

val Context.homeButtonApp: HomeButtonApp
    get() = applicationContext as HomeButtonApp
