package com.unfollowlens.app.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Thread-safe cached [DateTimeFormatter] instances (zero per-call SimpleDateFormat allocations).
 */
object DateFormatters {
    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    private val snapshotTimestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy • h:mm a", Locale.getDefault())

    fun formatEpochSecDate(epochSec: Long?): String? {
        if (epochSec == null || epochSec <= 0L) return null
        return try {
            Instant.ofEpochSecond(epochSec)
                .atZone(ZoneId.systemDefault())
                .format(shortDateFormatter)
        } catch (_: Exception) {
            null
        }
    }

    fun formatSnapshotTimestamp(epochMillis: Long): String {
        return try {
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .format(snapshotTimestampFormatter)
        } catch (_: Exception) {
            ""
        }
    }

    fun formatShortSnapshotDate(epochMillis: Long): String {
        return try {
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .format(shortDateFormatter)
        } catch (_: Exception) {
            ""
        }
    }
}
