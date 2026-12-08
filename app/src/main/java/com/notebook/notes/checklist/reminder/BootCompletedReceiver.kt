package com.notebook.notes.checklist.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.notebook.notes.checklist.repository.NoteRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var noteRepository: NoteRepository
    @Inject lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        // Credential-encrypted prefs are unavailable before the first unlock.
        if (action != Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            com.notebook.notes.checklist.notification.QuickNotification.refresh(context)
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                noteRepository.rescheduleAllReminders()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
