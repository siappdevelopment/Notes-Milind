package com.notebook.notes.checklist.ui.activity

import android.app.TaskStackBuilder
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.notebook.notes.checklist.ads.AppConstants
import com.notebook.notes.checklist.repository.NoteRepository
import com.notebook.notes.checklist.viewmodel.NoteEditViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Invisible launcher-shortcut trampoline (no Splash, no ads). Looks up the target note, opens it
 * on top of Home so Back lands on Home, then finishes.
 */
@AndroidEntryPoint
class ShortcutRouterActivity : ComponentActivity() {

    @Inject lateinit var noteRepository: NoteRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent?.getStringExtra(AppConstants.FROM_SHORTCUT)
        if (action == AppConstants.ACTION_OPEN_BOOKMARK) {
            startActivity(
                Intent(this, HomeActivity::class.java)
                    .putExtra(AppConstants.EXTRA_OPEN_BOOKMARK_TAB, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            finish()
            return
        }
        lifecycleScope.launch {
            val note = when (action) {
                AppConstants.ACTION_RECENT_NOTE -> noteRepository.getMostRecentNote()
                AppConstants.ACTION_CHECKLIST -> noteRepository.getMostRecentChecklistNote()
                else -> null
            }
            val target = when {
                note != null && note.isLocked ->
                    SetPasswordActivity.createVerifyAndOpenNoteIntent(this@ShortcutRouterActivity, note.id)
                note != null -> Intent(this@ShortcutRouterActivity, CreateNotesActivity::class.java)
                    .putExtra(NoteEditViewModel.EXTRA_NOTE_ID, note.id)
                else -> Intent(this@ShortcutRouterActivity, CreateNotesActivity::class.java).apply {
                    if (action == AppConstants.ACTION_CHECKLIST) {
                        putExtra(CreateNotesActivity.EXTRA_START_WITH_CHECKLIST, true)
                    }
                }
            }
            if (note != null && note.isLocked) {
                // Rare path: unlock screen needs Home underneath.
                TaskStackBuilder.create(this@ShortcutRouterActivity)
                    .addNextIntent(Intent(this@ShortcutRouterActivity, HomeActivity::class.java))
                    .addNextIntent(target)
                    .startActivities()
            } else {
                // Fast path: open only the note. Home is started when the note closes
                // (see CreateNotesActivity.finish), so Home's heavy onCreate doesn't delay opening.
                startActivity(target.putExtra(AppConstants.FROM_SHORTCUT, action))
            }
            finish()
        }
    }
}
