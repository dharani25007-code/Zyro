package com.dharani.gitstreak

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import java.util.concurrent.TimeUnit

object Scheduler {
    fun start(c: Context) {
        val wm = WorkManager.getInstance(c)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicReq = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        // KEEP ensures the 15-min background cycle is not repeatedly cancelled/reset
        wm.enqueueUniquePeriodicWork("streak", ExistingPeriodicWorkPolicy.KEEP, periodicReq)

        // Schedule repeating AlarmManager fallback for OEM battery optimization persistence
        scheduleAlarm(c)

        // Schedule high-priority deadline alarms & create notification channel
        ReminderManager.createChannel(c)
        ReminderManager.scheduleAlarms(c)
    }

    fun scheduleAlarm(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(c, StreakWidget::class.java).apply {
            action = StreakWidget.ACTION_AUTO_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            c, 888, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextTrigger = SystemClock.elapsedRealtime() + 8 * 60 * 1000L
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, nextTrigger, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, nextTrigger, pi)
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    /** Triggers an immediate asynchronous background sync from GitHub. */
    fun refreshNow(c: Context, onComplete: ((todayCommits: Int, streak: Int) -> Unit)? = null) {
        Thread {
            val p = Prefs(c)
            if (p.user.isBlank() && p.token.isBlank()) return@Thread
            val res = if (p.token.isNotBlank()) {
                GitHubApi.fetchWithToken(p.token, p.user.ifBlank { null }) ?: GitHubApi.fetchPublic(p.user)
            } else {
                GitHubApi.fetchPublic(p.user)
            }
            if (res != null) {
                p.cache = Streak.encode(res.data, res.counts)
                if (res.totalContributions != null) p.totalContributions = res.totalContributions
                p.lastSync = System.currentTimeMillis()
                StreakWidget.refresh(c)
                ReminderManager.checkAndRemind(c)

                if (onComplete != null) {
                    val st = Streak.compute(p)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        onComplete(st.todayCommits, st.streak)
                    }
                }
            }
        }.start()
    }
}

class RefreshWorker(c: Context, w: WorkerParameters) : Worker(c, w) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val p = Prefs(ctx)
        if (p.user.isBlank() && p.token.isBlank()) return Result.success()

        val res = if (p.token.isNotBlank()) {
            GitHubApi.fetchWithToken(p.token, p.user.ifBlank { null }) ?: GitHubApi.fetchPublic(p.user)
        } else {
            GitHubApi.fetchPublic(p.user)
        }

        if (res != null) {
            p.cache = Streak.encode(res.data, res.counts)
            if (res.username != null && p.user.isBlank()) p.user = res.username
            if (res.totalContributions != null) p.totalContributions = res.totalContributions
            p.lastSync = System.currentTimeMillis()
        }

        StreakWidget.refresh(ctx)
        ReminderManager.checkAndRemind(ctx)
        ReminderManager.scheduleAlarms(ctx)
        return Result.success()
    }
}
