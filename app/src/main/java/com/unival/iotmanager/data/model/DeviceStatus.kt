package com.unival.iotmanager.data.model

/**
 * Content of `/devices/{deviceId}/status`, written by the ESP8266.
 */
data class DeviceStatus(
    val protectionActive: Boolean = false,
    val protectionReason: String? = null,
    val sensorValid: Boolean = true,
    val lastPumpEvent: Long = 0L,
    val pumpOnSince: Long = 0L,
)
