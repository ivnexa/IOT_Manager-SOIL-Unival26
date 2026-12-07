package com.unival.iotmanager.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unival.iotmanager.data.model.HistoryData
import com.unival.iotmanager.data.model.HistoryRange
import com.unival.iotmanager.data.repository.DeviceRepository
import com.unival.iotmanager.util.AppConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(
    val range: HistoryRange = HistoryRange.TODAY,
    val data: HistoryData = HistoryData(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val deviceRepository: DeviceRepository,
) : ViewModel() {

    private val deviceId = AppConstants.DEVICE_ID
    private val selectedRange = MutableStateFlow(HistoryRange.TODAY)

    val uiState = selectedRange
        .flatMapLatest { range ->
            deviceRepository.observeHistory(deviceId, range)
                .map { data ->
                    HistoryUiState(
                        range = range,
                        data = data,
                        isLoading = false,
                    )
                }
                .onStart {
                    emit(HistoryUiState(range = range, isLoading = true))
                }
                .catch { error ->
                    emit(
                        HistoryUiState(
                            range = range,
                            isLoading = false,
                            error = error.message ?: "Gagal memuat riwayat.",
                        ),
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HistoryUiState(),
        )

    fun selectRange(range: HistoryRange) {
        selectedRange.value = range
    }
}
