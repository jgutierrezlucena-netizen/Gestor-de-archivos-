package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
        "$bytes B"
    } else {
        String.format(Locale("es", "ES"), "%.1f %s", value, units[digitGroups])
    }
}

fun formatDateTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("es", "ES"))
    return sdf.format(Date(timestamp))
}

fun formatShortDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yy HH:mm", Locale("es", "ES"))
    return sdf.format(Date(timestamp))
}

fun formatTrashRemaining(deletedAt: Long?, purgeDays: Int): String {
    if (purgeDays <= 0 || deletedAt == null) return "Sin autovaciado"
    val expiresAt = deletedAt + purgeDays * 86_400_000L
    val remainingMs = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
    val days = (remainingMs / 86_400_000L).toInt()
    val hours = ((remainingMs % 86_400_000L) / 3_600_000L).toInt()
    return when {
        days >= 1 -> "Quedan $days días"
        hours >= 1 -> "Quedan $hours h"
        else -> "Expira pronto"
    }
}
