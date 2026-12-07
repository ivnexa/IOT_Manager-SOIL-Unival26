package com.unival.iotmanager.data.model

/**
 * Content of `/devices/{deviceId}/control`.
 *
 * The app never treats a successful write as "pump turned on". It waits for [CommandAck]
 * with the same command id, and then checks the actual pump state in telemetry.
 */
data class PumpCommand(
    val id: String = "",
    val pumpOn: Boolean = false,
    val action: String = "",
    val issuedAt: Long = 0L,
    val status: String = "PENDING",
)

data class CommandAck(
    val id: String = "",
    val success: Boolean = false,
    val executedAt: Long = 0L,
    val message: String? = null,
)

data class ControlState(
    val mode: PumpMode = PumpMode.AUTO,
    val manualPumpCommand: Boolean = false,
    val command: PumpCommand? = null,
    val commandAck: CommandAck? = null,
)
