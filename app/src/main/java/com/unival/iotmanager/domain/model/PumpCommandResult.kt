package com.unival.iotmanager.domain.model

sealed interface PumpCommandResult {
    data class Success(val pumpOn: Boolean, val acknowledged: Boolean = true) : PumpCommandResult
    data class Rejected(val message: String) : PumpCommandResult
    data class Error(val message: String) : PumpCommandResult
    data object Timeout : PumpCommandResult
}

/**
 * App-side mirror of the protection rules. The authoritative checks are implemented in the
 * ESP8266 firmware; this helper is used to disable controls and explain the current state.
 */
data class ProtectionState(
    val active: Boolean = false,
    val reason: String? = null,
) {
    companion object {
        fun from(
            protectionActive: Boolean,
            protectionReason: String?,
            sensorValid: Boolean,
            lastUpdate: Long,
            now: Long,
        ): ProtectionState {
            if (protectionActive) {
                return ProtectionState(true, protectionReason ?: "Proteksi pompa aktif")
            }
            if (!sensorValid) {
                return ProtectionState(true, "Data sensor tidak valid")
            }
            if (lastUpdate > 0 && now - lastUpdate > 15_000L) {
                return ProtectionState(true, "Perangkat tidak mengirim data")
            }
            return ProtectionState(false, null)
        }
    }
}
