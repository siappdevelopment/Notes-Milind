package com.notebook.notes.checklist.helper

import android.content.Context
import com.notebook.notes.checklist.Advertisement.ADSUtilitis

/** Safe wrapper for non-ad analytics events (snake_case names). Never throws. */
object AppEvents {
    fun log(context: Context, name: String) {
        try {
            ADSUtilitis.trackScreen(context, name)
        } catch (_: Throwable) {
            // analytics must never break the app
        }
    }

    /** Firebase event names: letters, digits, underscore. */
    fun languageSelected(context: Context, code: String) {
        val safe = code.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        if (safe.isNotEmpty()) log(context, "language_selected_$safe")
    }
}
