package com.android.consumely.ui.inventory

import androidx.compose.ui.graphics.Color
import com.android.consumely.data.local.model.LocationType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

enum class ItemStatusGroup(
    val priority: Int,
    val containerColorLight: Color,
    val containerColorDark: Color
) {
    EXPIRED(
        priority = 0,
        containerColorLight = Color(0xFFFFEBEE), // Soft Red
        containerColorDark = Color(0xFF5A2B2B)   // Lighter soft red for dark mode
    ),
    EXPIRING_SOON(
        priority = 1,
        containerColorLight = Color(0xFFFFF8E1), // Soft Yellow / Amber
        containerColorDark = Color(0xFF52441E)   // Lighter soft amber for dark mode
    ),
    FRESH(
        priority = 2,
        containerColorLight = Color(0xFFE8F5E9), // Soft Green
        containerColorDark = Color(0xFF29452E)   // Lighter soft green for dark mode
    )
}

/**
 * Calculates the status group for an item based on calendar days.
 *
 * [expiryDate] is interpreted in UTC (matching Material 3 DatePicker UTC-midnight timestamps).
 * [dateAdded] is interpreted in [zoneId] (local wall-clock time when the item was created).
 */
fun calculateItemStatusGroup(
    expiryDate: Long?,
    dateAdded: Long,
    locationType: LocationType,
    yellowMonths: Int,
    redMonths: Int,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault()
): ItemStatusGroup {
    if (expiryDate != null) {
        val expiryLocalDate = Instant.ofEpochMilli(expiryDate).atZone(ZoneOffset.UTC).toLocalDate()
        val daysRemaining = ChronoUnit.DAYS.between(today, expiryLocalDate)
        return when {
            daysRemaining < 0 -> ItemStatusGroup.EXPIRED
            daysRemaining <= 3 -> ItemStatusGroup.EXPIRING_SOON
            else -> ItemStatusGroup.FRESH
        }
    }

    if (locationType == LocationType.FREEZER) {
        val addedLocalDate = Instant.ofEpochMilli(dateAdded).atZone(zoneId).toLocalDate()
        val daysInFreezer = ChronoUnit.DAYS.between(addedLocalDate, today)
        val yellowDays = yellowMonths * 30L
        val redDays = redMonths * 30L

        return when {
            daysInFreezer >= redDays -> ItemStatusGroup.EXPIRED
            daysInFreezer >= yellowDays -> ItemStatusGroup.EXPIRING_SOON
            else -> ItemStatusGroup.FRESH
        }
    }

    return ItemStatusGroup.FRESH
}

fun isExpiryDateExpired(
    expiryDate: Long,
    today: LocalDate = LocalDate.now()
): Boolean {
    val expiryLocalDate = Instant.ofEpochMilli(expiryDate).atZone(ZoneOffset.UTC).toLocalDate()
    return expiryLocalDate.isBefore(today)
}

private val mediumDateFormatter: DateTimeFormatter
    get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun formatDateAdded(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
    return mediumDateFormatter.format(date)
}

fun formatExpiryDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    return mediumDateFormatter.format(date)
}
