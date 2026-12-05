package com.azanahmed.cadreprep.feature.practice

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatShortDateTime(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
    return formatter.format(Date(epochMs))
}

fun formatShortDate(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
    return formatter.format(Date(epochMs))
}
