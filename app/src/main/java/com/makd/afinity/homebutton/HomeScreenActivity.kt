package com.makd.afinity.homebutton

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.makd.afinity.AfinityApplication
import com.makd.afinity.MainActivity

class HomeScreenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as AfinityApplication).homePressReporter.get().onHomeScreenOpened()
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(HomeButtonManager.EXTRA_HOME_PRESSED, true)
                .addFlags(
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                ),
        )
        finish()
    }
}
