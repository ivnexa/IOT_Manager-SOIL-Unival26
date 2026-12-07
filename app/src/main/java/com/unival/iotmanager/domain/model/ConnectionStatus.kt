package com.unival.iotmanager.domain.model

import com.unival.iotmanager.util.AppConstants

enum class ConnectionStatus(val label: String) {
    ONLINE("Online"),
    OFFLINE("Offline"),
    UNKNOWN("Menunggu Data");

    companion object {
        fun from(
            lastUpdate: Long?,
            now: Long = System.currentTimeMillis(),
            timeoutMs: Long = AppConstants.OFFLINE_TIMEOUT_MS,
        ): ConnectionStatus {
            if (lastUpdate == null || lastUpdate <= 0L) return UNKNOWN
            return if (now - lastUpdate <= timeoutMs) ONLINE else OFFLINE
        }
    }
}
