package com.unival.iotmanager.data.model

data class SensorReading(
    val timestamp: Long,
    val soilMoisture: Double,
    val rawSensor: Int? = null,
)

enum class PumpEventType(val wireValue: String, val label: String) {
    ON("ON", "Pompa Menyala"),
    OFF("OFF", "Pompa Mati");

    companion object {
        fun fromWire(value: String?): PumpEventType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: OFF
    }
}

data class PumpEvent(
    val timestamp: Long,
    val event: PumpEventType,
    val mode: PumpMode = PumpMode.AUTO,
    val durationSeconds: Long? = null,
    val reason: String? = null,
)

data class HistoryData(
    val sensorReadings: List<SensorReading> = emptyList(),
    val pumpEvents: List<PumpEvent> = emptyList(),
)
