package com.unival.iotmanager.data.firebase

import com.unival.iotmanager.data.model.CommandAck
import com.unival.iotmanager.data.model.ControlState
import com.unival.iotmanager.data.model.DeviceSettings
import com.unival.iotmanager.data.model.DeviceStatus
import com.unival.iotmanager.data.model.DeviceTelemetry
import com.unival.iotmanager.data.model.PumpCommand
import com.unival.iotmanager.data.model.PumpEvent
import com.unival.iotmanager.data.model.PumpEventType
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.data.model.SensorReading
import com.google.firebase.database.DataSnapshot

/**
 * Firebase returns numbers as Long or Double depending on how they were written.
 * These helpers normalise the access and make the mappers resilient to small type changes.
 */
internal fun DataSnapshot.numberOrNull(key: String): Double? {
    val value = child(key).value ?: return null
    return when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }
}

internal fun DataSnapshot.longOrNull(key: String): Long? = numberOrNull(key)?.toLong()

internal fun DataSnapshot.intOrNull(key: String): Int? = numberOrNull(key)?.toInt()

internal fun DataSnapshot.booleanOrNull(key: String): Boolean? {
    val value = child(key).value ?: return null
    return when (value) {
        is Boolean -> value
        is String -> value.equals("true", ignoreCase = true)
        is Number -> value.toInt() != 0
        else -> null
    }
}

internal fun DataSnapshot.stringOrNull(key: String): String? =
    child(key).value?.toString()?.takeIf { it.isNotBlank() }

internal fun DataSnapshot.toTelemetry(): DeviceTelemetry = DeviceTelemetry(
    soilMoisture = numberOrNull("soilMoisture"),
    rawSensor = intOrNull("rawSensor"),
    pumpStatus = booleanOrNull("pumpStatus") ?: false,
    lastUpdate = longOrNull("lastUpdate") ?: 0L,
    deviceOnline = booleanOrNull("deviceOnline") ?: false,
    sensorValid = booleanOrNull("sensorValid") ?: true,
    protectionActive = booleanOrNull("protectionActive") ?: false,
)

internal fun DataSnapshot.toControl(): ControlState {
    val commandSnapshot = child("command")
    val command = if (commandSnapshot.exists()) {
        PumpCommand(
            id = commandSnapshot.stringOrNull("id") ?: "",
            pumpOn = commandSnapshot.booleanOrNull("pumpOn") ?: false,
            action = commandSnapshot.stringOrNull("action") ?: "",
            issuedAt = commandSnapshot.longOrNull("issuedAt") ?: 0L,
            status = commandSnapshot.stringOrNull("status") ?: "PENDING",
        )
    } else {
        null
    }

    val ackSnapshot = child("commandAck")
    val ack = if (ackSnapshot.exists()) {
        CommandAck(
            id = ackSnapshot.stringOrNull("id") ?: "",
            success = ackSnapshot.booleanOrNull("success") ?: false,
            executedAt = ackSnapshot.longOrNull("executedAt") ?: 0L,
            message = ackSnapshot.stringOrNull("message"),
        )
    } else {
        null
    }

    return ControlState(
        mode = PumpMode.fromWire(stringOrNull("mode")),
        manualPumpCommand = booleanOrNull("manualPumpCommand") ?: false,
        command = command,
        commandAck = ack,
    )
}

internal fun DataSnapshot.toSettings(): DeviceSettings = DeviceSettings(
    dryThreshold = intOrNull("dryThreshold") ?: 30,
    wetThreshold = intOrNull("wetThreshold") ?: 60,
    maxPumpDuration = intOrNull("maxPumpDuration") ?: 30,
    sensorInterval = intOrNull("sensorInterval") ?: 5,
)

internal fun DataSnapshot.toStatus(): DeviceStatus = DeviceStatus(
    protectionActive = booleanOrNull("protectionActive") ?: false,
    protectionReason = stringOrNull("protectionReason"),
    sensorValid = booleanOrNull("sensorValid") ?: true,
    lastPumpEvent = longOrNull("lastPumpEvent") ?: 0L,
    pumpOnSince = longOrNull("pumpOnSince") ?: 0L,
)

internal fun DataSnapshot.toSensorReading(): SensorReading? {
    val timestamp = longOrNull("timestamp")
        ?: key?.removePrefix("t_")?.toLongOrNull()
        ?: 0L
    val moisture = numberOrNull("soilMoisture") ?: return null
    return SensorReading(
        timestamp = timestamp,
        soilMoisture = moisture,
        rawSensor = intOrNull("rawSensor"),
    )
}

internal fun DataSnapshot.toPumpEvent(): PumpEvent? {
    val timestamp = longOrNull("timestamp")
        ?: key?.removePrefix("p_")?.toLongOrNull()
        ?: 0L
    val eventValue = stringOrNull("event") ?: stringOrNull("status") ?: return null
    return PumpEvent(
        timestamp = timestamp,
        event = PumpEventType.fromWire(eventValue),
        mode = PumpMode.fromWire(stringOrNull("mode")),
        durationSeconds = longOrNull("durationSeconds"),
        reason = stringOrNull("reason"),
    )
}
