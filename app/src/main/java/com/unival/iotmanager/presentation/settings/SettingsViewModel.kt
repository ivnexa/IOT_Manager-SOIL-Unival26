package com.unival.iotmanager.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unival.iotmanager.data.model.DeviceSettings
import com.unival.iotmanager.data.model.PumpMode
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.util.AppConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val dryThreshold: String = "30",
    val wetThreshold: String = "60",
    val maxPumpDuration: String = "30",
    val sensorInterval: String = "5",
    val mode: PumpMode = PumpMode.AUTO,
    val errors: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
)

class SettingsViewModel(
    private val deviceRepository: DeviceRepository,
) : ViewModel() {

    private val deviceId = AppConstants.DEVICE_ID
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadCurrentSettings()
    }

    private fun loadCurrentSettings() {
        viewModelScope.launch {
            try {
                val snapshot = deviceRepository.observeDevice(deviceId).first()
                _uiState.update {
                    it.copy(
                        dryThreshold = snapshot.settings.dryThreshold.toString(),
                        wetThreshold = snapshot.settings.wetThreshold.toString(),
                        maxPumpDuration = snapshot.settings.maxPumpDuration.toString(),
                        sensorInterval = snapshot.settings.sensorInterval.toString(),
                        mode = snapshot.control?.mode ?: PumpMode.AUTO,
                        isLoading = false,
                    )
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        message = error.message ?: "Gagal memuat pengaturan.",
                        messageIsError = true,
                    )
                }
            }
        }
    }

    fun updateDryThreshold(value: String) =
        _uiState.update {
            it.copy(
                dryThreshold = value,
                message = null,
                errors = it.errors - "dryThreshold" - "wetThreshold",
            )
        }

    fun updateWetThreshold(value: String) =
        _uiState.update {
            it.copy(
                wetThreshold = value,
                message = null,
                errors = it.errors - "wetThreshold",
            )
        }

    fun updateMaxPumpDuration(value: String) =
        _uiState.update {
            it.copy(
                maxPumpDuration = value,
                message = null,
                errors = it.errors - "maxPumpDuration",
            )
        }

    fun updateSensorInterval(value: String) =
        _uiState.update {
            it.copy(
                sensorInterval = value,
                message = null,
                errors = it.errors - "sensorInterval",
            )
        }

    fun updateMode(mode: PumpMode) =
        _uiState.update { it.copy(mode = mode, message = null) }

    fun save() {
        val current = _uiState.value
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }

        val settings = DeviceSettings(
            dryThreshold = current.dryThreshold.toInt(),
            wetThreshold = current.wetThreshold.toInt(),
            maxPumpDuration = current.maxPumpDuration.toInt(),
            sensorInterval = current.sensorInterval.toInt(),
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSaving = true, errors = emptyMap(), message = null)
            }
            try {
                deviceRepository.updateSettings(deviceId, settings)
                deviceRepository.setMode(deviceId, current.mode)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        message = "Pengaturan berhasil dikirim ke ESP8266 melalui Firebase.",
                        messageIsError = false,
                    )
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        message = error.message ?: "Gagal menyimpan pengaturan.",
                        messageIsError = true,
                    )
                }
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun validate(state: SettingsUiState): Map<String, String> {
        val errors = mutableMapOf<String, String>()
        val dry = state.dryThreshold.toIntOrNull()
        val wet = state.wetThreshold.toIntOrNull()
        val maxDuration = state.maxPumpDuration.toIntOrNull()
        val interval = state.sensorInterval.toIntOrNull()

        if (dry == null || dry !in 0..100) {
            errors["dryThreshold"] = "Batas kering harus berupa angka 0-100."
        }
        if (wet == null || wet !in 0..100) {
            errors["wetThreshold"] = "Batas basah harus berupa angka 0-100."
        }
        if (dry != null && wet != null && dry >= wet) {
            errors["wetThreshold"] = "Batas basah harus lebih besar dari batas kering."
        }
        if (maxDuration == null || maxDuration !in 1..120) {
            errors["maxPumpDuration"] = "Durasi maksimum harus 1-120 menit."
        }
        if (interval == null || interval !in 2..3_600) {
            errors["sensorInterval"] = "Interval sensor harus 2-3600 detik."
        }
        return errors
    }
}
