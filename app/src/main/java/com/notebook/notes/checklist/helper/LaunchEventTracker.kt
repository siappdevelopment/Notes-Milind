package com.notebook.notes.checklist.helper

import android.content.Context
import com.notebook.notes.checklist.Advertisement.ADSUtilitis
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fires Session_N (N-th cold start, N = 1..[MAX_SESSION]) and
 * Day_N (N-th distinct day the app was opened, N = 1..[MAX_DAY]) once each.
 * Call once per cold start.
 */
object LaunchEventTracker {
    private const val PREFS = "launch_event_tracker"
    private const val KEY_SESSIONS = "session_count"
    private const val KEY_DAYS = "active_day_count"
    private const val KEY_LAST_DAY = "last_active_day"
    private const val MAX_SESSION = 10
    private const val MAX_DAY = 7

    fun onColdStart(context: Context) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val sessions = prefs.getInt(KEY_SESSIONS, 0) + 1
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            var days = prefs.getInt(KEY_DAYS, 0)
            val newDay = prefs.getString(KEY_LAST_DAY, null) != today
            if (newDay) days += 1

            prefs.edit()
                .putInt(KEY_SESSIONS, sessions)
                .putInt(KEY_DAYS, days)
                .putString(KEY_LAST_DAY, today)
                .apply()

            if (sessions <= MAX_SESSION) ADSUtilitis.trackScreen(context, "Session_$sessions")
            if (newDay && days <= MAX_DAY) ADSUtilitis.trackScreen(context, "Day_$days")
        } catch (_: Exception) {
            // analytics must never block startup
        }
    }
}
