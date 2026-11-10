package com.dharani.gitstreak

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        // Trigger the urgent notification if the user has not committed yet
        ReminderManager.checkAndRemind(context, isTest = false)

        // Reschedule alarms for upcoming deadlines
        ReminderManager.scheduleAlarms(context)

        // Trigger widget refresh so character alert state & speech bubble update immediately on home screen
        StreakWidget.refresh(context)
    }

    companion object {
        const val ACTION_DEADLINE_REMINDER = "com.dharani.gitstreak.ACTION_DEADLINE_REMINDER"
        const val EXTRA_MINS_LEFT = "extra_mins_left"
    }
}
