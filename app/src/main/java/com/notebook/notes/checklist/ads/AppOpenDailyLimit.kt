package com.notebook.notes.checklist.ads

import android.content.Context
import java.util.Calendar

/**
 * Daily cap for the app open (resume) ad from `app_open_count`, spread over the day.
 * With N ads a day, two ads are at least 24h / N apart (N = 3 -> 8h). Only an allowed open counts, so
 * opens skipped inside the gap do not use up the day's N. The count is stored on the device and resets when
 * the local calendar date changes. `limit == null` means no limit; `0` means never.
 */
object AppOpenDailyLimit {
    private const val PREFS = "app_open_daily_limit"
    private const val KEY_DATE = "date"
    private const val KEY_COUNT = "count"
    private const val KEY_LAST = "last_shown"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    data class State(val date: String?, val count: Int, val lastMillis: Long)

    /** Pure rule. Returns the new state and whether the ad may show on this open. */
    fun evaluate(state: State, today: String, nowMillis: Long, limit: Int?): Pair<State, Boolean> {
        if (limit == null) return state to true
        val base = if (state.date == today) state else State(today, 0, 0L)
        if (limit <= 0 || base.count >= limit) return base to false
        val gap = DAY_MS / limit
        val sinceLast = nowMillis - base.lastMillis
        // A clock set back (sinceLast < 0) does not block; only a recent real ad does.
        if (base.lastMillis > 0 && sinceLast in 0 until gap) return base to false
        return State(today, base.count + 1, nowMillis) to true
    }

    fun today(): String {
        val c = Calendar.getInstance()
        return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Called on every background-to-foreground open; true when the app open ad may show. */
    fun tryConsume(context: Context, limit: Int?): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = State(prefs.getString(KEY_DATE, null), prefs.getInt(KEY_COUNT, 0), prefs.getLong(KEY_LAST, 0L))
        val (next, allow) = evaluate(stored, today(), System.currentTimeMillis(), limit)
        prefs.edit().putString(KEY_DATE, next.date).putInt(KEY_COUNT, next.count).putLong(KEY_LAST, next.lastMillis).apply()
        timber.log.Timber.tag("OpenResume").d(
            "app open: shown today=%d, limit=%s, gap=%ss -> %s",
            next.count, limit, limit?.takeIf { it > 0 }?.let { DAY_MS / it / 1000 }, if (allow) "SHOW" else "SKIP"
        )
        return allow
    }
}
