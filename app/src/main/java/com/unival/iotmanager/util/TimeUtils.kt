package com.unival.iotmanager.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private val indonesian = Locale.forLanguageTag("id-ID")
private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", indonesian)
private val timeFormat = SimpleDateFormat("HH:mm", indonesian)
private val shortDateFormat = SimpleDateFormat("dd MMM", indonesian)

fun formatDateTime(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "-"
    return dateTimeFormat.format(Date(epochMillis))
}

fun formatTime(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "-"
    return timeFormat.format(Date(epochMillis))
}

fun formatShortDate(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "-"
    return shortDateFormat.format(Date(epochMillis))
}

fun formatRelativeTime(epochMillis: Long?, now: Long = System.currentTimeMillis()): String {
    if (epochMillis == null || epochMillis <= 0L) return "Belum ada data"
    val diff = (now - epochMillis).coerceAtLeast(0L)
    return when {
        diff < 5_000L -> "Baru saja"
        diff < 60_000L -> "${diff / 1_000L} detik lalu"
        diff < 3_600_000L -> "${diff / 60_000L} menit lalu"
        diff < 86_400_000L -> "${diff / 3_600_000L} jam lalu"
        else -> "${diff / 86_400_000L} hari lalu"
    }
}

fun formatDurationSeconds(totalSeconds: Long?): String {
    if (totalSeconds == null || totalSeconds <= 0L) return "0 detik"
    val hours = TimeUnit.SECONDS.toHours(totalSeconds)
    val minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60
    val seconds = totalSeconds % 60
    return buildString {
        if (hours > 0) append("${hours} jam ")
        if (minutes > 0) append("${minutes} menit ")
        if (seconds > 0 || (hours == 0L && minutes == 0L)) append("${seconds} detik")
    }.trim()
}
