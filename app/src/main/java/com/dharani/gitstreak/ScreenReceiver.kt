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

        val now = System.currentTimeMillis()
        // If at least 60 seconds elapsed since the last sync, fetch latest commits!
        if (now - p.lastSync >= 60_000L) {
            Scheduler.refreshNow(context)
        }
    }
}
