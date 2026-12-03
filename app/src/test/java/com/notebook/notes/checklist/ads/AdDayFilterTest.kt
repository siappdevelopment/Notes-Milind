package com.notebook.notes.checklist.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AdDayFilterTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, mo - 1, d, h, mi) }.timeInMillis

    @Test fun installDayIsOne() {
        val t = ms(2026, 1, 1, 10, 0)
        assertEquals(1, AdDayFilter.dayNumber(t, t, utc))
    }

    @Test fun nextCalendarDayIsDay2EvenUnder24h() {
        assertEquals(2, AdDayFilter.dayNumber(ms(2026, 1, 1, 23, 50), ms(2026, 1, 2, 0, 10), utc))
    }

    @Test fun clockBeforeInstallIsDay1() {
        assertEquals(1, AdDayFilter.dayNumber(ms(2026, 1, 5, 10, 0), ms(2026, 1, 1, 10, 0), utc))
    }

    @Test fun pastLastEntryUsesDefault() {
        val m = mapOf("1" to listOf("a"), "default" to listOf("b"))
        assertEquals(setOf("b"), AdDayFilter.allowedKeys(m, 9))
    }

    @Test fun noEntryNoDefaultIsNull() {
        assertNull(AdDayFilter.allowedKeys(mapOf("1" to listOf("a")), 2))
    }

    @Test fun emptyDayListAllowsNothing() {
        assertEquals(emptySet<String>(), AdDayFilter.allowedKeys(mapOf("3" to emptyList()), 3))
    }

    @Test fun applyDisablesUnlistedUnits() {
        val units = mapOf("a" to AdUnitConfig(id = "1", isEnable = true), "b" to AdUnitConfig(id = "2", isEnable = true))
        val out = AdDayFilter.apply(units, mapOf("1" to listOf("a")), 1)
        assertEquals(true, out["a"]!!.isEnable)
        assertEquals(false, out["b"]!!.isEnable)
    }
}

class AdDayFilterIntervalTest {
    private val m = mapOf("1" to 300, "2" to 240, "default" to 120)

    @Test fun dayEntryWins() {
        assertEquals(300, AdDayFilter.intervalSeconds(m, 1))
        assertEquals(240, AdDayFilter.intervalSeconds(m, 2))
    }

    @Test fun missingDayUsesDefault() = assertEquals(120, AdDayFilter.intervalSeconds(m, 9))

    @Test fun unknownDayUsesDefault() = assertEquals(120, AdDayFilter.intervalSeconds(m, -1))

    @Test fun noDefaultNoEntryIsZero() = assertEquals(0, AdDayFilter.intervalSeconds(mapOf("1" to 300), 2))

    @Test fun emptyMapIsZero() = assertEquals(0, AdDayFilter.intervalSeconds(emptyMap(), 1))

    @Test fun negativeIsZero() = assertEquals(0, AdDayFilter.intervalSeconds(mapOf("1" to -5), 1))
}
