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

class AppOpenDailyLimitTest {
    private val h = 60L * 60 * 1000
    private val d = "2026-01-01"
    private val empty = AppOpenDailyLimit.State(null, 0, 0L)

    @Test fun firstOpenShows() {
        assertEquals(true, AppOpenDailyLimit.evaluate(empty, d, 1000L, 3).second)
    }

    @Test fun insideEightHourGapSkipsAndDoesNotCount() {
        val (s1, _) = AppOpenDailyLimit.evaluate(empty, d, 1000L, 3)
        val (s2, allow) = AppOpenDailyLimit.evaluate(s1, d, 1000L + 2 * h, 3)
        assertEquals(false, allow)
        assertEquals(1, s2.count)
    }

    @Test fun afterGapShowsAgainUpToLimit() {
        var s = empty
        val shown = (0..4).map { i ->
            val (n, a) = AppOpenDailyLimit.evaluate(s, d, 1000L + i * 9 * h, 3)
            s = n; a
        }
        assertEquals(listOf(true, true, true, false, false), shown)
    }

    @Test fun newDayResetsCount() {
        val old = AppOpenDailyLimit.State("2025-12-31", 3, 1000L)
        val (s, allow) = AppOpenDailyLimit.evaluate(old, d, 1000L + h, 3)
        assertEquals(true, allow)
        assertEquals(1, s.count)
    }

    @Test fun nullLimitAlwaysAllows() {
        assertEquals(true, AppOpenDailyLimit.evaluate(AppOpenDailyLimit.State(d, 99, 5L), d, 6L, null).second)
    }

    @Test fun zeroLimitNeverAllows() {
        assertEquals(false, AppOpenDailyLimit.evaluate(empty, d, 1000L, 0).second)
    }

    @Test fun clockSetBackDoesNotBlock() {
        val s = AppOpenDailyLimit.State(d, 1, 10 * h)
        assertEquals(true, AppOpenDailyLimit.evaluate(s, d, 5 * h, 3).second)
    }
}
