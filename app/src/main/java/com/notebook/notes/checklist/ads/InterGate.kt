package com.notebook.notes.checklist.ads

import android.content.Context

/** The three inter ad types; each has its own switch, day-wise gap and last-shown timer. */
enum class InterType { CLICK, OPEN, BACK }

object InterGate {
    private const val PREFS = "inter_gate"

    fun isEnabled(type: InterType): Boolean {
        val config = AdRemoteConfig.getInstance()
        return when (type) {
            InterType.CLICK, InterType.OPEN -> config.interOpenEnabled
            InterType.BACK -> config.interBackEnabled
        }
    }

    /** True when the type is switched on and its own gap since its own last impression has passed. */
    fun canShow(context: Context, type: InterType, now: Long = System.currentTimeMillis()): Boolean {
        if (!isEnabled(type)) return false
        val config = AdRemoteConfig.getInstance()
        val intervalByDay = when (type) {
            InterType.CLICK, InterType.OPEN -> config.interOpenIntervalByDay
            InterType.BACK -> config.interBackIntervalByDay
        }
        // Missing map -> 120s, as the requirement says; an explicit map follows AdDayFilter rules.
        val seconds = if (intervalByDay.isEmpty()) DEFAULT_SECONDS
        else AdDayFilter.intervalSeconds(intervalByDay, AdDayFilter.currentDay(context))
        return now - last(context, type) >= seconds * 1000L
    }

    fun markShown(context: Context, type: InterType, now: Long = System.currentTimeMillis()) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(type.name, now).apply()
    }

    private fun last(context: Context, type: InterType): Long =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(type.name, 0L)

    private const val DEFAULT_SECONDS = 120
}
