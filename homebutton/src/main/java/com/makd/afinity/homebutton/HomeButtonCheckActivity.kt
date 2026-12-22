package com.makd.afinity.homebutton

import android.app.Activity
import android.os.Bundle

class HomeButtonCheckActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        window.decorView.post { finish() }
    }
}
