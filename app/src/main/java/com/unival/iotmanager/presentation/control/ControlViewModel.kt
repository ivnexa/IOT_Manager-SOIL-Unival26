package com.unival.iotmanager.presentation.control

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unival.iotmanager.data.model.DeviceSnapshot
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.domain.model.ProtectionState
import com.unival.iotmanager.domain.model.PumpCommandResult
import com.unival.iotmanager.domain.model.SoilCondition
import com.unival.iotmanager.domain.usecase.AlertEngine
import com.unival.iotmanager.util.AppConstants
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CommandFeedback(
    val message: String,
    val isError: Boolean,
)

data class ControlUiState(
    val snapshot: DeviceSnapshot? = null,
    val connection: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val condition: SoilCondition? = null,
    val protection: ProtectionState = ProtectionState(),
    val isCommandInProgress: Boolean = false,
    val feedback: CommandFeedback? = null,
    val now: Long = System.currentTimeMillis(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ControlViewModel(
    private val deviceRepository: DeviceRepository,
    private val alertEngine: AlertEngine,
) : ViewModel() {

    private val deviceId = AppConstants.DEVICE_ID
    private val reloadTrigger = MutableStateFlow(0L)
    private val feedback = MutableStateFlow<CommandFeedback?>(null)
    private val commandInProgress = MutableStateFlow(false)
    private val loadError = MutableStateFlow<String?>(null)

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState = combine(
        reloadTrigger.flatMapLatest {
            combine(
                deviceRepository.observeDevice(deviceId),
                ticker,
            ) { snapshot, now -> snapshot.copy(now = now) }
                .onEach { loadError.value = null }
                .catch { error ->
                    loadError.value = error.message ?: "Koneksi realtime terputus."
                    emit(DeviceSnapshot(deviceId = deviceId))
                }
        },
        feedback,
        commandInProgress,
        ticker,
        loadError,
    ) { snapshot, currentFeedback, inProgress, now, error ->
        ControlUiState(
            snapshot = snapshot,
            connection = ConnectionStatus.from(snapshot.telemetry?.lastUpdate, now),
            condition = SoilCondition.from(snapshot.telemetry?.soilMoisture, snapshot.settings),
            protection = ProtectionState.from(
                protectionActive = snapshot.protectionActive,
                protectionReason = snapshot.status?.protectionReason,
                sensorValid = snapshot.status?.sensorValid
                    ?: snapshot.telemetry?.sensorValid ?: true,
                lastUpdate = snapshot.telemetry?.lastUpdate ?: 0L,
                now = now,
            ),
            isCommandInProgress = inProgress,
            feedback = currentFeedback,
            now = now,
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ControlUiState(),
    )

    fun refresh() {
        reloadTrigger.value = reloadTrigger.value + 1
    }

    fun setMode(mode: PumpMode) {
        viewModelScope.launch {
            try {
                deviceRepository.setMode(deviceId, mode)
                feedback.value = CommandFeedback(
                    message = "Mode diubah ke ${mode.label}. Perangkat akan menerapkan mode ini.",
                    isError = false,
                )
            } catch (error: Exception) {
                feedback.value = CommandFeedback(
                    message = error.message ?: "Gagal mengubah mode.",
                    isError = true,
                )
            }
        }
    }

    fun setPump(pumpOn: Boolean) {
        if (commandInProgress.value) return
        viewModelScope.launch {
            commandInProgress.value = true
            feedback.value = null
            when (val result = deviceRepository.sendPumpCommand(deviceId, pumpOn)) {
                is PumpCommandResult.Success -> {
                    feedback.value = CommandFeedback(
                        message = if (result.pumpOn) {
                            "Pompa berhasil dinyalakan dan dikonfirmasi oleh ESP8266."
                        } else {
                            "Pompa berhasil dimatikan dan dikonfirmasi oleh ESP8266."
                        },
                        isError = false,
                    )
                }
                is PumpCommandResult.Rejected -> {
                    feedback.value = CommandFeedback(result.message, isError = true)
                    alertEngine.notifyCommandRejected(result.message)
                }
                is PumpCommandResult.Error -> {
                    feedback.value = CommandFeedback(result.message, isError = true)
                    alertEngine.notifyCommandRejected(result.message)
                }
                PumpCommandResult.Timeout -> {
                    feedback.value = CommandFeedback(
                        message = "ESP8266 tidak mengonfirmasi perintah. Periksa koneksi perangkat.",
                        isError = true,
                    )
                    alertEngine.notifyCommandTimeout()
                }
            }
            commandInProgress.value = false
        }
    }

    fun consumeFeedback() {
        feedback.value = null
    }
}
