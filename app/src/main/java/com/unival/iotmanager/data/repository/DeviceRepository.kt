package com.unival.iotmanager.data.repository

import com.unival.iotmanager.data.model.DeviceSettings
import com.unival.iotmanager.data.model.DeviceSnapshot
import com.unival.iotmanager.data.model.HistoryData
import com.unival.iotmanager.data.model.HistoryRange
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.domain.model.PumpCommandResult
import kotlinx.coroutines.flow.Flow

interface DeviceRepository {

    /** Real-time combination of telemetry, control, settings and status. */
    fun observeDevice(deviceId: String): Flow<DeviceSnapshot>

    fun observeHistory(
        deviceId: String,
        range: HistoryRange,
        limit: Long = com.unival.iotmanager.util.AppConstants.HISTORY_LIMIT,
    ): Flow<HistoryData>

    suspend fun setMode(deviceId: String, mode: PumpMode)

    /**
     * Writes the manual command and waits for the ESP8266 acknowledgement. A successful
     * write alone is never treated as a successful pump action.
     */
    suspend fun sendPumpCommand(deviceId: String, pumpOn: Boolean): PumpCommandResult

    suspend fun updateSettings(deviceId: String, settings: DeviceSettings)
}
