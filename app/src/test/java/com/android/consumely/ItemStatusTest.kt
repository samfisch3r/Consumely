package com.android.consumely

import com.android.consumely.data.local.model.LocationType
import com.android.consumely.ui.inventory.ItemStatusGroup
import com.android.consumely.ui.inventory.calculateItemStatusGroup
import com.android.consumely.ui.inventory.isExpiryDateExpired
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ItemStatusTest {

    private val today = LocalDate.of(2026, 10, 15)
    private val utcZone = ZoneOffset.UTC

    private fun LocalDate.toUtcMidnightMillis(): Long =
        atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun testFreshFreezerItem() {
        val status = calculateItemStatusGroup(
            expiryDate = null,
            dateAdded = today.minusDays(30).toUtcMidnightMillis(),
            locationType = LocationType.FREEZER,
            yellowMonths = 6,
            redMonths = 9,
            today = today,
            zoneId = utcZone
        )
        assertEquals(ItemStatusGroup.FRESH, status)
    }

    @Test
    fun testFreezerYellowWarning() {
        val status = calculateItemStatusGroup(
            expiryDate = null,
            dateAdded = today.minusDays(200).toUtcMidnightMillis(),
            locationType = LocationType.FREEZER,
            yellowMonths = 6,
            redMonths = 9,
            today = today,
            zoneId = utcZone
        )
        assertEquals(ItemStatusGroup.EXPIRING_SOON, status)
    }

    @Test
    fun testFreezerRedAlert() {
        val status = calculateItemStatusGroup(
            expiryDate = null,
            dateAdded = today.minusDays(300).toUtcMidnightMillis(),
            locationType = LocationType.FREEZER,
            yellowMonths = 6,
            redMonths = 9,
            today = today,
            zoneId = utcZone
        )
        assertEquals(ItemStatusGroup.EXPIRED, status)
    }

    @Test
    fun testExplicitExpiryDateTakesPrecedence() {
        val status = calculateItemStatusGroup(
            expiryDate = today.plusDays(10).toUtcMidnightMillis(),
            dateAdded = today.minusDays(300).toUtcMidnightMillis(),
            locationType = LocationType.FREEZER,
            yellowMonths = 6,
            redMonths = 9,
            today = today,
            zoneId = utcZone
        )
        assertEquals(ItemStatusGroup.FRESH, status)
    }

    @Test
    fun testExpiryDateBoundaries() {
        val yesterdayMillis = today.minusDays(1).toUtcMidnightMillis()
        val todayMillis = today.toUtcMidnightMillis()
        val inThreeDaysMillis = today.plusDays(3).toUtcMidnightMillis()
        val inFourDaysMillis = today.plusDays(4).toUtcMidnightMillis()

        assertEquals(
            ItemStatusGroup.EXPIRED,
            calculateItemStatusGroup(yesterdayMillis, todayMillis, LocationType.FRIDGE, 6, 9, today, utcZone)
        )
        assertTrue(isExpiryDateExpired(yesterdayMillis, today))

        assertEquals(
            ItemStatusGroup.EXPIRING_SOON,
            calculateItemStatusGroup(todayMillis, todayMillis, LocationType.FRIDGE, 6, 9, today, utcZone)
        )
        assertFalse(isExpiryDateExpired(todayMillis, today))

        assertEquals(
            ItemStatusGroup.EXPIRING_SOON,
            calculateItemStatusGroup(inThreeDaysMillis, todayMillis, LocationType.FRIDGE, 6, 9, today, utcZone)
        )

        assertEquals(
            ItemStatusGroup.FRESH,
            calculateItemStatusGroup(inFourDaysMillis, todayMillis, LocationType.FRIDGE, 6, 9, today, utcZone)
        )
    }

    @Test
    fun testGroupPriorities() {
        assertEquals(0, ItemStatusGroup.EXPIRED.priority)
        assertEquals(1, ItemStatusGroup.EXPIRING_SOON.priority)
        assertEquals(2, ItemStatusGroup.FRESH.priority)
    }
}
