package com.notebook.notes.checklist.widget

import android.app.PendingIntent
import android.app.TaskStackBuilder
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.Toast
import com.notebook.notes.checklist.R
import com.notebook.notes.checklist.model.BlockType
import com.notebook.notes.checklist.model.Note
import com.notebook.notes.checklist.ui.background.NoteBackgroundApplier
import com.notebook.notes.checklist.ui.background.NoteBackgroundRepository
import com.notebook.notes.checklist.repository.NoteRepository
import com.notebook.notes.checklist.repository.TodoRepository
import com.notebook.notes.checklist.ui.activity.CreateNotesActivity
import com.notebook.notes.checklist.ui.activity.HomeActivity
import com.notebook.notes.checklist.ui.activity.SetPasswordActivity
import com.notebook.notes.checklist.viewmodel.NoteEditViewModel
import com.notebook.notes.checklist.util.NoteColorUtils
import com.notebook.notes.checklist.utils.JsonUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Home-screen widget that shows one note. Pinned from the note's ⋮ menu ("Add to Home"). */
@AndroidEntryPoint
class NoteWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var noteRepository: NoteRepository
    @Inject lateinit var todoRepository: TodoRepository

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id -> render(context, manager, id) }
            } finally {
                result.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        NoteWidgetStore.remove(context, appWidgetIds)
    }

    private suspend fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val noteId = NoteWidgetStore.noteIdFor(context, widgetId)
            ?: NoteWidgetStore.consumePending(context, widgetId)
        val note = noteId?.let { noteRepository.getNoteById(it) }?.takeIf { !it.isDeleted }

        val views = RemoteViews(context.packageName, R.layout.widget_note)
        var bg = Color.WHITE
        val title: String
        val body: String

        when {
            note == null -> {
                title = context.getString(R.string.widget_note_not_found)
                body = ""
            }
            note.isLocked -> {
                bg = noteBackground(context, note)
                title = context.getString(R.string.widget_locked_note)
                body = ""
            }
            else -> {
                bg = noteBackground(context, note)
                title = JsonUtils.blockContentPlainText(note.title)
                    .ifBlank { context.getString(R.string.untitled) }
                body = bodyText(note.id)
            }
        }

        val ink = NoteColorUtils.inkColorFromBackground(bg)
        views.setInt(R.id.widgetBg, "setColorFilter", bg)
        views.setTextViewText(R.id.widgetTitle, title)
        views.setTextColor(R.id.widgetTitle, ink)
        views.setTextViewText(R.id.widgetBody, body)
        views.setTextColor(R.id.widgetBody, ink)
        views.setOnClickPendingIntent(
            R.id.widgetRoot,
            clickPendingIntent(context, widgetId, note)
        )
        manager.updateAppWidget(widgetId, views)
    }

    /** Same colour the note editor uses (the colour is a background key, not a hex). */
    private fun noteBackground(context: Context, note: Note): Int =
        NoteBackgroundApplier.resolveBackgroundColor(note.color, NoteBackgroundRepository(context))

    /** All non-empty text / list / checkbox lines of the note, in order. */
    private suspend fun bodyText(noteId: Long): String {
        val todoLines = todoRepository.getListByNoteId(noteId)
            ?.let { todoRepository.getItemsOnce(it.id) }
            .orEmpty()
            // Item text is rich-text JSON; show plain text and drop items that are empty once converted.
            .map { it to JsonUtils.blockContentPlainText(it.text).trim() }
            .filter { (_, text) -> text.isNotEmpty() }
            .map { (item, text) -> (if (item.isCompleted) "☑ " else "☐ ") + text }
        return (todoLines + blockLines(noteId)).joinToString("\n")
    }

    private suspend fun blockLines(noteId: Long): List<String> =
        noteRepository.getBlocksOnce(noteId)
            .filter {
                it.type == BlockType.TEXT || it.type == BlockType.CHECKBOX ||
                    it.type == BlockType.NUMBER_LIST || it.type == BlockType.BULLET_LIST
            }
            .mapNotNull { block ->
                val raw = block.content
                val text = if (raw.trimStart().let { it.startsWith("[") || it.startsWith("{") }) {
                    JsonUtils.blockContentPlainText(raw)
                } else {
                    raw
                }.trim()
                if (text.isEmpty()) return@mapNotNull null
                when (block.type) {
                    BlockType.CHECKBOX -> (if (block.checked) "☑ " else "☐ ") + text
                    BlockType.BULLET_LIST -> "• $text"
                    else -> text
                }
            }

    /** Opens the note with Home underneath, so Back from the note lands on Home. */
    private fun clickPendingIntent(context: Context, widgetId: Int, note: Note?): PendingIntent {
        val home = Intent(context, HomeActivity::class.java)
        val stack = TaskStackBuilder.create(context).addNextIntent(home)
        when {
            note == null -> Unit
            note.isLocked -> stack.addNextIntent(
                SetPasswordActivity.createVerifyAndOpenNoteIntent(context, note.id)
            )
            else -> stack.addNextIntent(
                Intent(context, CreateNotesActivity::class.java)
                    .putExtra(NoteEditViewModel.EXTRA_NOTE_ID, note.id)
            )
        }
        return stack.getPendingIntent(
            widgetId,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )!!
    }

    companion object {
        /** Asks the launcher to pin a widget for [noteId]. */
        fun requestPin(context: Context, noteId: Long) {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) {
                Toast.makeText(context, R.string.widget_not_supported, Toast.LENGTH_SHORT).show()
                return
            }
            NoteWidgetStore.setPending(context, noteId)
            manager.requestPinAppWidget(
                ComponentName(context, NoteWidgetProvider::class.java), null, null
            )
        }

        /** Re-renders every placed note widget (call after a note changes). */
        fun refreshAll(context: Context) {
            val component = ComponentName(context, NoteWidgetProvider::class.java)
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(component)
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, NoteWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }
    }
}
