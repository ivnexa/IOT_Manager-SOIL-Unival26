package com.unival.iotmanager.data.model

enum class PumpMode(val wireValue: String, val label: String) {
    AUTO("AUTO", "Otomatis"),
    MANUAL("MANUAL", "Manual");

    companion object {
        fun fromWire(value: String?): PumpMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: AUTO
    }
}
