package com.unival.iotmanager.domain.usecase

import android.content.Context
import android.content.SharedPreferences
import com.unival.iotmanager.data.model.DeviceSnapshot
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.notifications.NotificationHelper
import com.unival.iotmanager.util.AppConstants
import com.unival.iotmanager.util.formatRelativeTime
import com.unival.iotmanager.util.formatTime

/**
 * Evaluates alert conditions locally on the phone.
 *
 * Restrictions:
 *  - The same alert is not repeated more often than [AppConstants.NOTIFICATION_COOLDOWN_MS].
 *  - Notifications are only generated while the app is alive (initial scope). Moving this class
 *    to a WorkManager/foreground service is the natural next step for background monitoring.
 */
class AlertEngine(
    context: Context,
    private val notificationHelper: NotificationHelper,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun evaluate(snapshot: DeviceSnapshot, now: Long = System.currentTimeMillis()) {
        val telemetry = snapshot.telemetry ?: return
        if (!telemetry.hasData) return

        val settings = snapshot.settings
        val connection = ConnectionStatus.from(telemetry.lastUpdate, now)
        val status = snapshot.status

        if (connection == ConnectionStatus.OFFLINE) {
            alert(
                key = KEY_DEVICE_OFFLINE,
                id = ID_DEVICE_OFFLINE,
                title = "ESP8266 Tidak Terhubung",
                message = "Perangkat ${snapshot.deviceId} tidak mengirim data. " +
                    "Pembaruan terakhir ${formatRelativeTime(telemetry.lastUpdate, now)}.",
                now = now,
            )
            return
        }

        val sensorValid = status?.sensorValid ?: telemetry.sensorValid
        if (!sensorValid || telemetry.soilMoisture == null) {
            alert(
                key = KEY_SENSOR_INVALID,
                id = ID_SENSOR_INVALID,
                title = "Data Sensor Tidak Valid",
                message = "Sensor kelembapan tidak memberikan pembacaan yang valid. " +
                    "Pompa dinonaktifkan sampai sensor kembali normal.",
                now = now,
            )
        } else if (telemetry.soilMoisture < settings.dryThreshold.toDouble()) {
            alert(
                key = KEY_LOW_MOISTURE,
                id = ID_LOW_MOISTURE,
                title = "Kelembapan Tanah Rendah",
                message = "Kelembapan tanah ${telemetry.soilMoisture.toInt()}%, " +
                    "di bawah batas ${settings.dryThreshold}%. Periksa kondisi penyiraman.",
                now = now,
            )
        }

        if (snapshot.protectionActive) {
            alert(
                key = KEY_PROTECTION,
                id = ID_PROTECTION,
                title = "Proteksi Pompa Aktif",
                message = status?.protectionReason
                    ?: "Pompa dihentikan oleh sistem proteksi perangkat.",
                now = now,
            )
        }

        if (telemetry.pumpStatus) {
            val startedAt = status?.pumpOnSince ?: 0L
            if (startedAt > 0 && now - startedAt > settings.maxPumpDuration * 60_000L) {
                alert(
                    key = KEY_PUMP_TOO_LONG,
                    id = ID_PUMP_TOO_LONG,
                    title = "Pompa Menyala Terlalu Lama",
                    message = "Pompa sudah menyala sejak ${formatTime(startedAt)}. " +
                        "Batas maksimum adalah ${settings.maxPumpDuration} menit.",
                    now = now,
                )
            }
        }
    }

    fun notifyCommandTimeout() {
        alert(
            key = KEY_COMMAND_TIMEOUT,
            id = ID_COMMAND_TIMEOUT,
            title = "Pompa Tidak Merespons",
            message = "ESP8266 tidak mengonfirmasi perintah pompa dalam waktu yang ditentukan. " +
                "Periksa koneksi perangkat.",
        )
    }

    fun notifyCommandRejected(message: String) {
        alert(
            key = KEY_COMMAND_REJECTED,
            id = ID_COMMAND_REJECTED,
            title = "Perintah Pompa Ditolak",
            message = message,
        )
    }

    private fun alert(
        key: String,
        id: Int,
        title: String,
        message: String,
        now: Long = System.currentTimeMillis(),
    ) {
        val lastShown = prefs.getLong(key, 0L)
        if (now - lastShown < AppConstants.NOTIFICATION_COOLDOWN_MS) return
        prefs.edit().putLong(key, now).apply()
        notificationHelper.show(id, title, message)
    }

    private companion object {
        const val PREFS_NAME = "iot_alert_throttle"

        const val KEY_DEVICE_OFFLINE = "device_offline"
        const val KEY_SENSOR_INVALID = "sensor_invalid"
        const val KEY_LOW_MOISTURE = "low_moisture"
        const val KEY_PROTECTION = "protection"
        const val KEY_PUMP_TOO_LONG = "pump_too_long"
        const val KEY_COMMAND_TIMEOUT = "command_timeout"
        const val KEY_COMMAND_REJECTED = "command_rejected"

        const val ID_DEVICE_OFFLINE = 1001
        const val ID_SENSOR_INVALID = 1002
        const val ID_LOW_MOISTURE = 1003
        const val ID_PROTECTION = 1004
        const val ID_PUMP_TOO_LONG = 1005
        const val ID_COMMAND_TIMEOUT = 1006
        const val ID_COMMAND_REJECTED = 1007
    }
}
