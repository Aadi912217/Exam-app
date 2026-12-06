package com.azanahmed.cadreprep.feature.mockexam.presentation

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCountdownMmSs(remainingMs: Long): String {
    val safeMs = remainingMs.coerceAtLeast(0L)
    if (safeMs == 0L) return "00:00"
    val totalSeconds = (safeMs + 999L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun formatDurationHuman(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        minutes > 0 && seconds > 0 -> "${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes} min"
        else -> "${seconds}s"
    }
}

fun formatBigDecimalCompact(value: BigDecimal): String {
    val scaled = value.setScale(2, RoundingMode.HALF_UP)
    val stripped = scaled.stripTrailingZeros()
    return if (stripped.scale() <= 0) {
        stripped.toPlainString()
    } else {
        scaled.toPlainString()
    }
}

fun formatMockDate(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
    return formatter.format(Date(epochMs))
}

fun formatMockShortDate(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
    return formatter.format(Date(epochMs))
}
