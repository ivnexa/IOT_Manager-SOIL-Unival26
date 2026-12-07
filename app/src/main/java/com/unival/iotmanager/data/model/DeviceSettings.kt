package com.unival.iotmanager.data.model

/**
 * Parameters that the ESP8266 also reads from `/devices/{deviceId}/settings`.
 */
data class DeviceSettings(
    val dryThreshold: Int = 30,
    val wetThreshold: Int = 60,
    val maxPumpDuration: Int = 30, // minutes
    val sensorInterval: Int = 5, // seconds
)
