package com.makd.afinity.homebutton.shared

object HomeButtonProtocol {
    const val HELPER_PACKAGE = "com.makd.afinity.homebutton"
    const val AUTHORITY = "com.makd.afinity.homebutton.state"
    const val SERVICE_CLASS = "com.makd.afinity.homebutton.HomeButtonService"
    const val MUSIC_SERVICE_CLASS = "com.makd.afinity.homebutton.NowPlayingAccessService"
    const val AFINITY_PACKAGE = "com.makd.afinity"
    const val AFINITY_MAIN_ACTIVITY = "com.makd.afinity.MainActivity"
    const val EXTRA_HOME_PRESSED = "home_pressed"

    const val METHOD_STATE = "state"
    const val METHOD_TRY_OUT = "tryOut"
    const val METHOD_KEEP = "keep"
    const val METHOD_TURN_OFF = "turnOff"
    const val METHOD_STOP_NOTICE_SEEN = "stopNoticeSeen"
    const val METHOD_STAY_ON_TV_HOME = "stayOnTvHome"
    const val METHOD_HOME_PRESSED = "homePressed"
    const val METHOD_COVER_COLOR = "coverColor"
    const val METHOD_USE_MUSIC = "useMusic"
    const val METHOD_MUSIC_SESSIONS = "musicSessions"

    const val KEY_MUSIC_SESSIONS = "music_sessions"

    val AfinityPackages =
        setOf(AFINITY_PACKAGE, "$AFINITY_PACKAGE.nightly", "$AFINITY_PACKAGE.debug")
}
