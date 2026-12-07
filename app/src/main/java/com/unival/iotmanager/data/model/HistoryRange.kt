package com.unival.iotmanager.data.model

import java.util.Calendar

enum class HistoryRange(val label: String) {
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari Terakhir"),
    LAST_30_DAYS("30 Hari Terakhir");

    /** Start of the selected period in Unix milliseconds. */
    fun startMillis(now: Long = System.currentTimeMillis()): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            if (this@HistoryRange == TODAY) {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            } else {
                add(Calendar.DAY_OF_YEAR, -(if (this@HistoryRange == LAST_7_DAYS) 7 else 30))
            }
        }
        return calendar.timeInMillis
    }
}
