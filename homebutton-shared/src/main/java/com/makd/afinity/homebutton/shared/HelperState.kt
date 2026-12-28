package com.makd.afinity.homebutton.shared

data class HelperState(
    val isAllowed: Boolean = false,
    val isKept: Boolean = false,
    val trialEndsAt: Long? = null,
    val stoppedItself: Boolean = false,
    val isMusicOn: Boolean? = null,
    val isMusicAllowed: Boolean = false,
) {
    val isOn: Boolean
        get() = isKept || trialEndsAt != null

    fun toValues(): Map<String, Any> = buildMap {
        put(KEY_ALLOWED, isAllowed)
        put(KEY_KEPT, isKept)
        trialEndsAt?.let { put(KEY_TRIAL_ENDS_AT, it) }
        put(KEY_STOPPED_ITSELF, stoppedItself)
        isMusicOn?.let { put(KEY_MUSIC_ON, it) }
        put(KEY_MUSIC_ALLOWED, isMusicAllowed)
    }

    companion object {
        const val KEY_ALLOWED = "allowed"
        const val KEY_KEPT = "kept"
        const val KEY_TRIAL_ENDS_AT = "trial_ends_at"
        const val KEY_STOPPED_ITSELF = "stopped_itself"
        const val KEY_MUSIC_ON = "music_on"
        const val KEY_MUSIC_ALLOWED = "music_allowed"

        fun fromValues(read: (String) -> Any?): HelperState =
            HelperState(
                isAllowed = read(KEY_ALLOWED) as? Boolean ?: false,
                isKept = read(KEY_KEPT) as? Boolean ?: false,
                trialEndsAt = read(KEY_TRIAL_ENDS_AT) as? Long,
                stoppedItself = read(KEY_STOPPED_ITSELF) as? Boolean ?: false,
                isMusicOn = read(KEY_MUSIC_ON) as? Boolean,
                isMusicAllowed = read(KEY_MUSIC_ALLOWED) as? Boolean ?: false,
            )
    }
}
