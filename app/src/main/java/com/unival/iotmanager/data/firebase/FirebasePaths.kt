package com.unival.iotmanager.data.firebase

object FirebasePaths {

    const val DEVICES = "devices"
    const val HISTORY = "history"

    fun device(deviceId: String): String = "$DEVICES/$deviceId"
    fun telemetry(deviceId: String): String = "${device(deviceId)}/telemetry"
    fun control(deviceId: String): String = "${device(deviceId)}/control"
    fun settings(deviceId: String): String = "${device(deviceId)}/settings"
    fun status(deviceId: String): String = "${device(deviceId)}/status"
    fun sensorHistory(deviceId: String): String = "$HISTORY/$deviceId/sensor"
    fun pumpHistory(deviceId: String): String = "$HISTORY/$deviceId/pump"
}
