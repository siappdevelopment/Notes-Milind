package com.notebook.notes.checklist.ads

import android.content.Context
import timber.log.Timber
import java.util.TimeZone

/**
 * Day-wise ad whitelist driven by `ads_by_day` in the ads JSON:
 * { "1": ["inter_splash"], "2": [...], "default": [...] }
 * Day 1 is the install date (device calendar date, midnight rollover). Only the ad keys listed for today
 * are allowed. A day with no entry uses "default"; with no "default" either, nothing is filtered.
 *
 * Uses java.util (not java.time): minSdk is 24 and core library desugaring is not enabled.
 */
object AdDayFilter {
    const val KEY_ADS_BY_DAY = "ads_by_day"
    const val KEY_INTER_OPEN_INTERVAL_BY_DAY = "inter_open_interval_by_day"
    const val KEY_INTER_BACK_INTERVAL_BY_DAY = "inter_back_interval_by_day"
    const val DEFAULT_DAY_KEY = "default"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Day number since install, 1-based, using device calendar dates. A clock set before install gives 1. */
    fun dayNumber(installMillis: Long, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        val installDay = Math.floorDiv(installMillis + zone.getOffset(installMillis), DAY_MS)
        val today = Math.floorDiv(nowMillis + zone.getOffset(nowMillis), DAY_MS)
        return (today - installDay + 1).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
    }

    /** Allowed ad keys for [day], or null when nothing should be filtered. */
    fun allowedKeys(adsByDay: Map<String, List<String>>, day: Int): Set<String>? {
        val list = adsByDay[day.toString()] ?: adsByDay[DEFAULT_DAY_KEY] ?: return null
        return list.toSet()
    }

    /**
     * Seconds between two inter ads for [day] from an `inter_*_interval_by_day` map: the day's entry, else `default`,
     * else 0 (no gap). Negative values count as 0. An unknown day (< 1) uses `default`.
     */
    fun intervalSeconds(intervalByDay: Map<String, Int>, day: Int): Int {
        val value = (if (day >= 1) intervalByDay[day.toString()] else null)
            ?: intervalByDay[DEFAULT_DAY_KEY]
            ?: 0
        return value.coerceAtLeast(0)
    }

    /** Pushes today's inter gap from the parsed config into the ads library. */
    fun applyInterInterval(context: Context, intervalByDay: Map<String, Int>) {
        val seconds = intervalSeconds(intervalByDay, currentDay(context))
        com.ads.module.ads.NotesAd.getInstance().adConfig.intervalInterstitialAd = seconds
        Timber.d("inter gap=%ds", seconds)
    }

    /** Today's day number, or -1 when the install time is unavailable (the filter is then skipped). */
    fun currentDay(context: Context): Int = try {
        val installMillis = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        dayNumber(installMillis, System.currentTimeMillis())
    } catch (e: Exception) {
        Timber.w(e, "Install time unavailable; skipping day-wise ads")
        -1
    }

    /** Switches off every unit not allowed today. Returns [units] unchanged when no filtering applies. */
    fun apply(
        units: Map<String, AdUnitConfig>,
        adsByDay: Map<String, List<String>>,
        day: Int
    ): Map<String, AdUnitConfig> {
        if (adsByDay.isEmpty() || day < 1) return units
        val allowed = allowedKeys(adsByDay, day) ?: return units
        return units.mapValues { (key, unit) -> if (key in allowed) unit else unit.copy(isEnable = false) }
    }
}
