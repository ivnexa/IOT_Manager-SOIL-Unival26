package com.unival.iotmanager.data.firebase

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import com.unival.iotmanager.data.model.ControlState
import com.unival.iotmanager.data.model.DeviceSettings
import com.unival.iotmanager.data.model.DeviceSnapshot
import com.unival.iotmanager.data.model.DeviceStatus
import com.unival.iotmanager.data.model.DeviceTelemetry
import com.unival.iotmanager.data.model.HistoryData
import com.unival.iotmanager.data.model.HistoryRange
import com.unival.iotmanager.data.model.PumpEvent
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.data.model.SensorReading
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.domain.model.PumpCommandResult
import com.unival.iotmanager.util.AppConstants
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class FirebaseDeviceRepository(
    private val database: FirebaseDatabase,
) : DeviceRepository {

    override fun observeDevice(deviceId: String): Flow<DeviceSnapshot> {
        return combine(
            observeTelemetry(deviceId),
            observeControl(deviceId),
            observeSettings(deviceId),
            observeStatus(deviceId),
        ) { telemetry, control, settings, status ->
            DeviceSnapshot(
                deviceId = deviceId,
                telemetry = telemetry,
                control = control,
                settings = settings,
                status = status,
            )
        }
    }

    override fun observeHistory(
        deviceId: String,
        range: HistoryRange,
        limit: Long,
    ): Flow<HistoryData> {
        val start = range.startMillis()
        return combine(
            observeSensorHistory(deviceId, start, limit),
            observePumpHistory(deviceId, start, limit),
        ) { sensors, events ->
            HistoryData(
                sensorReadings = sensors.filter { it.timestamp >= start }.sortedBy { it.timestamp },
                pumpEvents = events.filter { it.timestamp >= start }.sortedByDescending { it.timestamp },
            )
        }
    }

    override suspend fun setMode(deviceId: String, mode: PumpMode) {
        database.reference
            .child(FirebasePaths.control(deviceId))
            .child("mode")
            .setValue(mode.wireValue)
            .await()
    }

    override suspend fun sendPumpCommand(deviceId: String, pumpOn: Boolean): PumpCommandResult {
        val commandId = UUID.randomUUID().toString()
        val issuedAt = System.currentTimeMillis()
        val payload = mapOf(
            "mode" to PumpMode.MANUAL.wireValue,
            "manualPumpCommand" to pumpOn,
            "command" to mapOf(
                "id" to commandId,
                "pumpOn" to pumpOn,
                "action" to if (pumpOn) "PUMP_ON" else "PUMP_OFF",
                "issuedAt" to issuedAt,
                "status" to "PENDING",
            ),
        )

        try {
            database.reference
                .child(FirebasePaths.control(deviceId))
                .updateChildren(payload)
                .await()
        } catch (error: Exception) {
            return PumpCommandResult.Error(
                error.message ?: "Gagal mengirim perintah ke Firebase.",
            )
        }

        // A database write is only a request. Wait until the ESP8266 acknowledges this exact id.
        val ack = withTimeoutOrNull(AppConstants.COMMAND_TIMEOUT_MS) {
            observeControl(deviceId)
                .mapNotNull { it?.commandAck }
                .first { it.id == commandId }
        } ?: return PumpCommandResult.Timeout

        if (!ack.success) {
            return PumpCommandResult.Rejected(
                ack.message ?: "Perintah ditolak oleh perangkat (proteksi aktif atau sensor tidak valid).",
            )
        }

        // Even a positive acknowledgement must be verified against the actual relay state.
        val confirmed = withTimeoutOrNull(AppConstants.PUMP_STATE_CONFIRM_TIMEOUT_MS) {
            observeTelemetry(deviceId)
                .filterNotNull()
                .first { it.pumpStatus == pumpOn }
        }

        if (confirmed == null) {
            val latest = observeTelemetry(deviceId).filterNotNull().first()
            val actual = if (latest.pumpStatus) "ON" else "OFF"
            return PumpCommandResult.Error(
                "ESP8266 mengonfirmasi perintah, tetapi status pompa aktual masih $actual.",
            )
        }

        return PumpCommandResult.Success(pumpOn)
    }

    override suspend fun updateSettings(deviceId: String, settings: DeviceSettings) {
        val payload = mapOf(
            "dryThreshold" to settings.dryThreshold,
            "wetThreshold" to settings.wetThreshold,
            "maxPumpDuration" to settings.maxPumpDuration,
            "sensorInterval" to settings.sensorInterval,
        )
        database.reference
            .child(FirebasePaths.settings(deviceId))
            .updateChildren(payload)
            .await()
    }

    private fun observeTelemetry(deviceId: String): Flow<DeviceTelemetry?> =
        observeNode(FirebasePaths.telemetry(deviceId)) { snapshot ->
            if (snapshot.exists()) snapshot.toTelemetry() else null
        }

    private fun observeControl(deviceId: String): Flow<ControlState?> =
        observeNode(FirebasePaths.control(deviceId)) { snapshot ->
            if (snapshot.exists()) snapshot.toControl() else null
        }

    private fun observeSettings(deviceId: String): Flow<DeviceSettings> =
        observeNode(FirebasePaths.settings(deviceId)) { snapshot -> snapshot.toSettings() }
            .map { it ?: DeviceSettings() }

    private fun observeStatus(deviceId: String): Flow<DeviceStatus?> =
        observeNode(FirebasePaths.status(deviceId)) { snapshot ->
            if (snapshot.exists()) snapshot.toStatus() else null
        }

    private fun observeSensorHistory(
        deviceId: String,
        startMillis: Long,
        limit: Long,
    ): Flow<List<SensorReading>> {
        val query = database.reference
            .child(FirebasePaths.sensorHistory(deviceId))
            .orderByChild("timestamp")
            .startAt(startMillis.toDouble())
            .limitToLast(limit.toInt())
        return observeQuery(query) { snapshot ->
            snapshot.children.mapNotNull { it.toSensorReading() }
        }.map { it ?: emptyList() }
    }

    private fun observePumpHistory(
        deviceId: String,
        startMillis: Long,
        limit: Long,
    ): Flow<List<PumpEvent>> {
        val query = database.reference
            .child(FirebasePaths.pumpHistory(deviceId))
            .orderByChild("timestamp")
            .startAt(startMillis.toDouble())
            .limitToLast(limit.toInt())
        return observeQuery(query) { snapshot ->
            snapshot.children.mapNotNull { it.toPumpEvent() }
        }.map { it ?: emptyList() }
    }

    private fun <T> observeNode(path: String, mapper: (DataSnapshot) -> T): Flow<T?> =
        callbackFlow {
            val reference = database.reference.child(path)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    trySend(mapper(snapshot))
                }

                override fun onCancelled(error: DatabaseError) {
                    close(error.toException())
                }
            }
            reference.addValueEventListener(listener)
            awaitClose { reference.removeEventListener(listener) }
        }.conflate()

    private fun <T> observeQuery(query: Query, mapper: (DataSnapshot) -> T): Flow<T?> =
        callbackFlow {
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    trySend(mapper(snapshot))
                }

                override fun onCancelled(error: DatabaseError) {
                    close(error.toException())
                }
            }
            query.addValueEventListener(listener)
            awaitClose { query.removeEventListener(listener) }
        }.conflate()
}
