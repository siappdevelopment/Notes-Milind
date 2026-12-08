package com.notebook.notes.checklist.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.notebook.notes.checklist.R
import com.notebook.notes.checklist.ads.AppConstants
import com.notebook.notes.checklist.ui.activity.ShortcutRouterActivity

/**
 * Quick-actions notification (Create / Recent / Checklist / Bookmark), switched by the Remote Config
 * key `quick_notification_enabled` (missing = on). No foreground service: it is re-posted from the
 * delete intent when the user swipes it away, and from the boot receiver after a restart.
 */
object QuickNotification {
    const val KEY_ENABLED = "quick_notification_enabled"
    private const val PREFS = "quick_notification"
    private const val CHANNEL_ID = "quick_actions"
    private const val NOTIFICATION_ID = 7001
    private const val ACTION_DISMISSED = "com.notebook.notes.checklist.QUICK_NOTIFICATION_DISMISSED"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    /** Stores the Remote Config switch and applies it right away. */
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        refresh(context)
    }

    /** Shows the notification when it is on and permitted, removes it when it is off. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        try {
            if (!isEnabled(app)) {
                NotificationManagerCompat.from(app).cancel(NOTIFICATION_ID)
                return
            }
            if (!hasPermission(app)) return
            ensureChannel(app)
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, build(app))
        } catch (e: Exception) {
            android.util.Log.w("QuickNotification", "refresh failed", e)
        }
    }

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.quick_notif_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun build(context: Context) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_add)
        .setCustomContentView(buildViews(context, showText = false))
        .setCustomBigContentView(buildViews(context, showText = true))
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setDeleteIntent(
            PendingIntent.getBroadcast(
                context, 0,
                Intent(context, QuickNotificationReceiver::class.java).setAction(ACTION_DISMISSED),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    /** Collapsed view is icons only; the expanded view also shows the labels. */
    private fun buildViews(context: Context, showText: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_quick_actions)
        if (!showText) {
            listOf(R.id.qnCreateText, R.id.qnRecentText, R.id.qnChecklistText, R.id.qnBookmarkText)
                .forEach { views.setViewVisibility(it, android.view.View.GONE) }
        }
        val tint = ContextCompat.getColor(context, R.color.app_primary_color)
        listOf(R.id.qnCreateIcon, R.id.qnRecentIcon, R.id.qnChecklistIcon, R.id.qnBookmarkIcon)
            .forEach { views.setInt(it, "setColorFilter", tint) }
        views.setOnClickPendingIntent(R.id.qnCreate, routerIntent(context, 1, AppConstants.ACTION_NEW_NOTE))
        views.setOnClickPendingIntent(R.id.qnRecent, routerIntent(context, 2, AppConstants.ACTION_RECENT_NOTE))
        views.setOnClickPendingIntent(R.id.qnChecklist, routerIntent(context, 3, AppConstants.ACTION_CHECKLIST))
        views.setOnClickPendingIntent(R.id.qnBookmark, routerIntent(context, 4, AppConstants.ACTION_OPEN_BOOKMARK))
        return views
    }

    private fun routerIntent(context: Context, requestCode: Int, action: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, ShortcutRouterActivity::class.java)
                .putExtra(AppConstants.FROM_SHORTCUT, action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Re-posts the notification as soon as the user swipes it away (only while the switch is on). */
class QuickNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        QuickNotification.refresh(context)
    }
}
