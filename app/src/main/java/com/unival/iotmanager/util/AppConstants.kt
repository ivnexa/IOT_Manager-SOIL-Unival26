package com.unival.iotmanager.util

/**
 * Central place for values that must match between the Android app, the Firebase
 * database and the ESP8266 firmware.
 *
 * Replace [DEVICE_ID] (or expose it as a selectable device in a future version) if your
 * device node uses another key. The same key must be used in the firmware.
 */
object AppConstants {

    const val DEVICE_ID: String = "esp8266_001"

    /** Device is considered offline when no heartbeat/sensor update arrived for this long. */
    const val OFFLINE_TIMEOUT_MS: Long = 15_000L

    /** Time the app waits for the ESP8266 command acknowledgement. */
    const val COMMAND_TIMEOUT_MS: Long = 10_000L

    /** Time the app waits for the actual pump state to follow a successful acknowledgement. */
    const val PUMP_STATE_CONFIRM_TIMEOUT_MS: Long = 4_000L

    /** Maximum number of history rows loaded per category. */
    const val HISTORY_LIMIT: Long = 300L

    /** Cooldown for local notifications so the same condition is not repeated endlessly. */
    const val NOTIFICATION_COOLDOWN_MS: Long = 5 * 60 * 1000L
}
