package com.notebook.notes.checklist.widget

import android.content.Context

/** Remembers which note each placed widget shows. */
internal object NoteWidgetStore {
    private const val PREFS = "note_widgets"
    private const val KEY_PENDING_NOTE = "pending_note"
    private const val KEY_PENDING_TIME = "pending_time"
    private const val PENDING_TTL_MS = 2 * 60 * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun noteIdFor(context: Context, widgetId: Int): Long? =
        prefs(context).getLong("w_$widgetId", -1L).takeIf { it > 0 }

    fun setPending(context: Context, noteId: Long) {
        prefs(context).edit()
            .putLong(KEY_PENDING_NOTE, noteId)
            .putLong(KEY_PENDING_TIME, System.currentTimeMillis())
            .apply()
    }

    /** Binds the note the user just chose "Add to Home" for to this new widget. */
    fun consumePending(context: Context, widgetId: Int): Long? {
        val p = prefs(context)
        val noteId = p.getLong(KEY_PENDING_NOTE, -1L)
        val fresh = System.currentTimeMillis() - p.getLong(KEY_PENDING_TIME, 0L) < PENDING_TTL_MS
        if (noteId <= 0 || !fresh) return null
        p.edit().remove(KEY_PENDING_NOTE).putLong("w_$widgetId", noteId).apply()
        return noteId
    }

    fun remove(context: Context, widgetIds: IntArray) {
        val e = prefs(context).edit()
        widgetIds.forEach { e.remove("w_$it") }
        e.apply()
    }
}
