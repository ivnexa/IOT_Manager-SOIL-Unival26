package com.unival.iotmanager.domain.model

import com.unival.iotmanager.data.model.DeviceSettings

/**
 * Visual condition of the soil.
 *
 * DRY   -> below dryThreshold (red / danger)
 * IDEAL -> between dry and wet thresholds (green / desired condition)
 * WET   -> above wetThreshold (yellow / warning, watering should be stopped)
 */
enum class SoilCondition(val label: String, val description: String) {
    DRY("Tanah Kering", "Kelembapan berada di bawah batas bawah. Penyiraman diperlukan."),
    IDEAL("Kelembapan Ideal", "Tanah berada pada rentang kelembapan yang diinginkan."),
    WET("Terlalu Basah", "Kelembapan melewati batas atas. Pompa harus dalam kondisi mati.");

    companion object {
        fun from(moisture: Double?, settings: DeviceSettings): SoilCondition? {
            if (moisture == null) return null
            return when {
                moisture < settings.dryThreshold.toDouble() -> DRY
                moisture > settings.wetThreshold.toDouble() -> WET
                else -> IDEAL
            }
        }
    }
}
