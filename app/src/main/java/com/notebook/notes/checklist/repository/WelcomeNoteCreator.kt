package com.notebook.notes.checklist.repository

import android.content.Context
import android.util.Log
import com.notebook.notes.checklist.R
import com.notebook.notes.checklist.model.BlockType
import com.notebook.notes.checklist.model.Note
import com.notebook.notes.checklist.model.NoteBlock
import com.notebook.notes.checklist.utils.JsonUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates one Welcome note on a fresh install. The flag is stored as soon as the note is saved, so a
 * note the user deletes is never created again, and updates of an older install never get one.
 */
@Singleton
class WelcomeNoteCreator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noteRepository: NoteRepository,
    private val todoRepository: TodoRepository
) {

    fun createIfNeeded() {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_HANDLED, false)) return
        if (!isFreshInstall()) {
            prefs.edit().putBoolean(KEY_HANDLED, true).apply()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                create(prefs)
            } catch (e: Exception) {
                // Flag stays unset only if the note itself failed, so the next launch retries.
                Log.w(TAG, "Welcome note failed", e)
            }
        }
    }

    private suspend fun create(prefs: android.content.SharedPreferences) {
        val paragraphs = listOf(
            R.string.welcome_note_intro,
            R.string.welcome_note_voice,
            R.string.welcome_note_background,
            R.string.welcome_note_draw,
            R.string.welcome_note_style,
            R.string.welcome_note_reminder,
            R.string.welcome_note_lock,
            R.string.welcome_note_organise,
            R.string.welcome_note_checklist_intro
        ).map { context.getString(it) }

        val blocks = paragraphs.mapIndexed { index, text ->
            NoteBlock(
                type = BlockType.TEXT,
                content = JsonUtils.plainTextToRichJson(text),
                position = index
            )
        }
        val title = JsonUtils.plainTextToRichJson(context.getString(R.string.welcome_note_title))
        val noteId = noteRepository.saveNoteWithBlocks(Note(title = title), blocks)
        prefs.edit().putBoolean(KEY_HANDLED, true).apply()

        try {
            val listId = todoRepository.createList(context.getString(R.string.welcome_note_title), noteId)
            val first = todoRepository.addItem(
                listId,
                JsonUtils.plainTextToRichJson(context.getString(R.string.welcome_note_todo_1)),
                paragraphs.size
            )
            todoRepository.addItem(
                listId,
                JsonUtils.plainTextToRichJson(context.getString(R.string.welcome_note_todo_2)),
                paragraphs.size + 1
            )
            todoRepository.toggleItem(first)
        } catch (e: Exception) {
            Log.w(TAG, "Welcome note checklist failed", e)
        }
    }

    private fun isFreshInstall(): Boolean = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.lastUpdateTime - info.firstInstallTime < FRESH_INSTALL_WINDOW_MS
    } catch (e: Exception) {
        false
    }

    private companion object {
        const val TAG = "WelcomeNote"
        const val PREFS = "welcome_note"
        const val KEY_HANDLED = "handled"
        const val FRESH_INSTALL_WINDOW_MS = 10_000L
    }
}
