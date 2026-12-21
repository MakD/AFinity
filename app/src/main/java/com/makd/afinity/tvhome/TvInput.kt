package com.makd.afinity.tvhome

import androidx.compose.runtime.Immutable

enum class TvInputKind {
    HDMI,
    OTHER,
    TUNER,
}

@Immutable
data class TvInput(val id: String, val name: String, val device: String?, val kind: TvInputKind)

internal data class FoundInput(
    val id: String,
    val name: String,
    val givenName: String? = null,
    val parentId: String? = null,
    val isHdmi: Boolean = false,
    val isPassthrough: Boolean = true,
    val isBuiltInTuner: Boolean = false,
)

private val HardwareInput = Regex(".*/HW\\d+$")

internal fun shownInputs(found: List<FoundInput>): List<TvInput> {
    val ids = found.map { it.id }.toSet()
    val (devices, ports) = found.filter { it.isPassthrough }.partition { it.parentId in ids }
    val devicesByPort = devices.groupBy { it.parentId }

    val shownPorts =
        ports
            .sortedWith(compareByDescending<FoundInput> { it.isHdmi }.thenBy { it.name })
            .flatMap { port ->
                val onPort = devicesByPort[port.id].orEmpty()
                if (onPort.isEmpty()) {
                    listOf(port.shownAs(id = port.id, device = port.givenName))
                } else {
                    onPort.map { device ->
                        port.shownAs(
                            id = device.id,
                            device = device.givenName ?: port.givenName ?: device.name,
                        )
                    }
                }
            }
    val tuner =
        found
            .filter { it.isBuiltInTuner }
            .minWithOrNull(
                compareBy<FoundInput> { !HardwareInput.matches(it.id) }
                    .thenBy { it.id.contains("analog", ignoreCase = true) }
                    .thenBy { it.id },
            )
            ?.let { TvInput(it.id, it.name, device = null, kind = TvInputKind.TUNER) }
    return shownPorts + listOfNotNull(tuner)
}

private fun FoundInput.shownAs(id: String, device: String?): TvInput {
    val portName = if (isHdmi && !name.contains("HDMI", ignoreCase = true)) "HDMI $name" else name
    return TvInput(
        id = id,
        name = portName,
        device = device?.takeIf { it.isNotBlank() && it != portName },
        kind = if (isHdmi) TvInputKind.HDMI else TvInputKind.OTHER,
    )
}
