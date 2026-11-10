package com.dharani.gitstreak

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Scheduler.start(context)
            Scheduler.refreshNow(context)
            ReminderManager.createChannel(context)
            ReminderManager.scheduleAlarms(context)
        }
    }
}

