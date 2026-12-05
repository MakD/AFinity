package com.makd.afinity.data.history

import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import org.jellyfin.sdk.model.DeviceInfo

@Singleton
class PlayHistoryDevice @Inject constructor(deviceInfo: DeviceInfo) {

    val key: String =
        MessageDigest.getInstance("SHA-256")
            .digest(deviceInfo.id.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(KEY_LENGTH)

    val name: String = deviceInfo.name

    private companion object {
        const val KEY_LENGTH = 16
    }
}
