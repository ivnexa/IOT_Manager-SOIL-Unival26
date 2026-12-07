package com.unival.iotmanager.data.model

data class DeviceSnapshot(
    val deviceId: String,
    val telemetry: DeviceTelemetry? = null,
    val control: ControlState? = null,
    val settings: DeviceSettings = DeviceSettings(),
    val status: DeviceStatus? = null,
    val now: Long = System.currentTimeMillis(),
) {
    val isOnline: Boolean
        get() = telemetry?.isOnline(now) == true

    val protectionActive: Boolean
        get() = status?.protectionActive == true || telemetry?.protectionActive == true
}
