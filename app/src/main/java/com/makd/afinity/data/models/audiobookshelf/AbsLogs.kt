package com.makd.afinity.data.models.audiobookshelf

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object AbsLogLevels {
    const val TRACE = 0
    const val DEBUG = 1
    const val INFO = 2
    const val WARN = 3
    const val ERROR = 4
    const val FATAL = 5
    const val NOTE = 6
}

@Serializable
data class AbsLogLine(
    @SerialName("timestamp") val timestamp: String = "",
    @SerialName("source") val source: String = "",
    @SerialName("message") val message: String = "",
    @SerialName("levelName") val levelName: String = "",
    @SerialName("level") val level: Int = AbsLogLevels.INFO,
)

@Serializable
data class AbsLoggerDataResponse(
    @SerialName("currentDailyLogs") val currentDailyLogs: List<AbsLogLine> = emptyList(),
)

data class AbsServerLog(val lines: List<AbsLogLine>, val level: Int)
