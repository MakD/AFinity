package com.makd.afinity.data.manager

import android.content.Context
import com.makd.afinity.ui.utils.isTelevision
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceFeatures @Inject constructor(@ApplicationContext context: Context) {

    private val onTelevision = context.isTelevision()

    val downloads: Boolean = !onTelevision

    val casting: Boolean = !onTelevision

    val books: Boolean = !onTelevision

    val externalLinks: Boolean = !onTelevision

    val yearInReview: Boolean = !onTelevision

    val exoPlayerByDefault: Boolean = onTelevision

    val tvPlayback: Boolean = onTelevision

    val homeButton: Boolean = onTelevision

    val keepsHomeSettingsOnFirstSync: Boolean = !onTelevision
}
