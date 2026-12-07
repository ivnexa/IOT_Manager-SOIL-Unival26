package com.unival.iotmanager.data.model

import com.unival.iotmanager.util.AppConstants

/**
 * Telemetry written by the ESP8266 under `/devices/{deviceId}/telemetry`.
 *
 * [soilMoisture] is a calibrated percentage (0..100), not a raw ADC value.
 */
data class DeviceTelemetry(
    val soilMoisture: Double? = null,
    val rawSensor: Int? = null,
    val pumpStatus: Boolean = false,
    val lastUpdate: Long = 0L,
    val deviceOnline: Boolean = false,
    val sensorValid: Boolean = true,
    val protectionActive: Boolean = false,
) {
    val hasData: Boolean get() = lastUpdate > 0L

    fun isOnline(now: Long = System.currentTimeMillis()): Boolean =
        hasData && now - lastUpdate <= AppConstants.OFFLINE_TIMEOUT_MS

    val moisturePercentText: String
        get() = soilMoisture?.let { "${it.roundToPercent()}%" } ?: "--%"

    private fun Double.roundToPercent(): Int = kotlin.math.round(this).toInt().coerceIn(0, 100)
}
