package com.dharani.gitstreak

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Listens for ACTION_USER_PRESENT (phone unlocked by user).
 * Automatically syncs the latest commits from GitHub so the home screen widget
 * is always fresh without requiring manual taps.
 */
class ScreenReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val p = Prefs(context)
        if (p.user.isBlank() && p.token.isBlank()) return

        val todayStr = java.time.LocalDate.now().toString()
        val dateChanged = p.lastRenderDate != todayStr
        if (dateChanged) {
            StreakWidget.refresh(context)
        }

        val now = System.currentTimeMillis()
        // Immediately fetch latest commits on unlock (bypass debounce when calendar date changed)
        if (dateChanged || now - p.lastSync >= 10_000L) {
            Scheduler.refreshNow(context)
        }
        // Ensure repeating background alarm and deadline reminders remain armed
        Scheduler.scheduleAlarm(context)
        ReminderManager.scheduleAlarms(context)
    }
}
