package com.unival.iotmanager.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unival.iotmanager.data.model.DeviceSnapshot
import com.unival.iotmanager.data.model.HistoryData
import com.unival.iotmanager.data.model.HistoryRange
import com.unival.iotmanager.data.model.PumpEvent
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.domain.model.ConnectionStatus
import com.unival.iotmanager.domain.model.ProtectionState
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val snapshot: DeviceSnapshot? = null,
    val history: HistoryData = HistoryData(),
    val connection: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val condition: SoilCondition? = null,
    val protection: ProtectionState = ProtectionState(),
    val lastPumpEvent: PumpEvent? = null,
    val now: Long = System.currentTimeMillis(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val deviceRepository: DeviceRepository,
    private val alertEngine: AlertEngine,
) : ViewModel() {

    private val deviceId = AppConstants.DEVICE_ID
    private val reloadTrigger = MutableStateFlow(0L)

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState = reloadTrigger
        .flatMapLatest {
            combine(
                deviceRepository.observeDevice(deviceId),
                deviceRepository.observeHistory(deviceId, HistoryRange.TODAY, 120),
                ticker,
            ) { snapshot, history, now ->
                val current = snapshot.copy(now = now)
                DashboardUiState(
                    snapshot = current,
                    history = history,
                    connection = ConnectionStatus.from(
                        lastUpdate = current.telemetry?.lastUpdate,
                        now = now,
                    ),
                    condition = SoilCondition.from(
                        moisture = current.telemetry?.soilMoisture,
                        settings = current.settings,
                    ),
                    protection = ProtectionState.from(
                        protectionActive = current.protectionActive,
                        protectionReason = current.status?.protectionReason,
                        sensorValid = current.status?.sensorValid
                            ?: current.telemetry?.sensorValid ?: true,
                        lastUpdate = current.telemetry?.lastUpdate ?: 0L,
                        now = now,
                    ),
                    lastPumpEvent = history.pumpEvents.firstOrNull(),
                    now = now,
                    isLoading = false,
                )
            }.catch { error ->
                emit(
                    DashboardUiState(
                        error = error.message ?: "Gagal membaca data dari Firebase.",
                        isLoading = false,
                    ),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DashboardUiState(),
        )

    init {
        viewModelScope.launch {
            uiState.collect { state ->
                val snapshot = state.snapshot
                if (snapshot != null && state.error == null) {
                    alertEngine.evaluate(snapshot, state.now)
                }
            }
        }
    }

    fun refresh() {
        reloadTrigger.value = reloadTrigger.value + 1
    }
}
